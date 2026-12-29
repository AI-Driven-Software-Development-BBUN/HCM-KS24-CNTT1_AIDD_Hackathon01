import { Fragment, useEffect, useRef, useState } from "react";
import { createLoan, fetchBooks, fetchHealth, fetchLoans, fetchMembers, pickUpLoan, renewLoan, returnLoan } from "./api/loansApi";
import RenewalPanel from "./components/RenewalPanel";
import ReturnPanel from "./components/ReturnPanel";
import ReturnReport from "./components/ReturnReport";
import { money } from "./format";

/** null means "not chosen yet": the form then uses the first member, the first book and the system date. */
const EMPTY_FORM = { memberId: null, bookId: null, borrowDate: null };

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  BORROWED: "Đang mượn",
  RETURNED: "Đã trả",
  CANCELLED: "Đã huỷ",
};

const CLOSED_PANEL = { loanId: null, button: null };

/** The returned loan may no longer be in the filtered table, so the message carries every amount. */
function describeReturn(loan) {
  const parts = [loan.lateFine > 0 ? `phạt trễ ${money(loan.lateFine)}` : "không phạt trễ"];
  if (loan.damageFee > 0) parts.push(`phí hỏng ${money(loan.damageFee)}`);
  if (loan.pointsChange === 0) parts.push("điểm không đổi");
  else parts.push(`điểm ${loan.pointsChange > 0 ? "+" : "−"}${Math.abs(loan.pointsChange)}`);
  return `Đã trả sách phiếu #${loan.id}: ${parts.join(", ")}`;
}

export default function App() {
  const [today, setToday] = useState(null);
  const [books, setBooks] = useState([]);
  const [members, setMembers] = useState([]);
  const [loans, setLoans] = useState([]);
  const [form, setForm] = useState(EMPTY_FORM);
  const [filters, setFilters] = useState({ status: "", keyword: "", memberId: "" });
  const [banner, setBanner] = useState(null);
  const [pickingUpId, setPickingUpId] = useState(null);
  const [openPanel, setOpenPanel] = useState(CLOSED_PANEL);
  const [submittingId, setSubmittingId] = useState(null);
  const [returnVersion, setReturnVersion] = useState(0);
  const latestRefresh = useRef(0);
  const latestFilters = useRef(filters);

  async function refreshList() {
    // Fast typing sends overlapping requests; only the newest one may update the screen.
    const refreshId = ++latestRefresh.current;
    try {
      const [healthData, loansData, membersData] = await Promise.all([
        fetchHealth(),
        fetchLoans(latestFilters.current),
        fetchMembers(),
      ]);
      if (refreshId !== latestRefresh.current) return;
      setToday(healthData.today);
      setLoans(loansData.loans);
      setMembers(membersData.members);
    } catch (err) {
      if (refreshId !== latestRefresh.current) return;
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchBooks()
      .then((data) => setBooks(data.books))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  const newLoan = {
    memberId: form.memberId ?? members[0]?.id ?? "",
    bookId: form.bookId ?? books[0]?.id ?? "",
    borrowDate: form.borrowDate ?? today ?? "",
  };

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createLoan({ ...newLoan, memberId: Number(newLoan.memberId), bookId: Number(newLoan.bookId) });
      setBanner({ type: "ok", text: `Đã tạo phiếu mượn #${data.loan.id}, hạn trả ${data.loan.dueDate}` });
      setForm(EMPTY_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePickUp(loan) {
    setPickingUpId(loan.id);
    try {
      await pickUpLoan(loan.id);
      setBanner({ type: "ok", text: `Đã nhận sách phiếu #${loan.id}: ${loan.book?.title}` });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
    await refreshList();
    setPickingUpId(null);
  }

  /** Pressing another button switches the panel; only pressing the same button again closes it. */
  function togglePanel(loanId, button) {
    // The sticky banner would otherwise keep showing the previous loan's message over this one.
    setBanner(null);
    setOpenPanel((current) =>
      current.loanId === loanId && current.button === button ? CLOSED_PANEL : { loanId, button }
    );
  }

  // Kept here, not in the panel, so closing and reopening the panel cannot send a second request.
  async function handleRenew(loan, extraDays) {
    setSubmittingId(loan.id);
    try {
      const data = await renewLoan(loan.id, extraDays);
      const fineText = data.fine > 0 ? `phạt cần thu ${money(data.fine)}` : "không phạt";
      setBanner({ type: "ok", text: `Đã gia hạn phiếu #${loan.id}, hạn mới ${data.loan.dueDate}, ${fineText}` });
    } catch (err) {
      setBanner({ type: "err", text: `Phiếu #${loan.id}: ${err.message}` });
    }
    await refreshList();
    setSubmittingId(null);
  }

  async function handleReturn(loan, condition) {
    setSubmittingId(loan.id);
    try {
      const data = await returnLoan(loan.id, condition);
      setBanner({ type: "ok", text: describeReturn(data.loan) });
      setReturnVersion((version) => version + 1);
      // The user may have opened another loan's panel while waiting; leave that one alone.
      setOpenPanel((current) => (current.loanId === loan.id ? CLOSED_PANEL : current));
    } catch (err) {
      setBanner({ type: "err", text: `Phiếu #${loan.id}: ${err.message}` });
    }
    await refreshList();
    setSubmittingId(null);
  }

  function changeFilter(field, value) {
    const next = { ...latestFilters.current, [field]: value };
    latestFilters.current = next;
    setFilters(next);
    refreshList();
  }

  return (
    <div>
      <h1>BookNest</h1>
      <div className="meta">Quản lý mượn sách thư viện · Ngày hệ thống: {today ?? "..."}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo phiếu mượn (đặt giữ sách)</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={newLoan.memberId} onChange={(e) => setForm({ ...form, memberId: e.target.value })}>
            {members.map((member) => (
              <option key={member.id} value={member.id}>
                {member.fullName} ({member.points} điểm)
              </option>
            ))}
          </select>
          <select value={newLoan.bookId} onChange={(e) => setForm({ ...form, bookId: e.target.value })}>
            {books.map((book) => (
              <option key={book.id} value={book.id}>
                {book.title}
              </option>
            ))}
          </select>
          <label>
            Ngày hẹn lấy <input type="date" value={newLoan.borrowDate} onChange={(e) => setForm({ ...form, borrowDate: e.target.value })} />
          </label>
          <button type="submit" disabled={!newLoan.memberId || !newLoan.bookId}>Tạo phiếu</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.memberId} onChange={(e) => changeFilter("memberId", e.target.value)}>
            <option value="">Tất cả thành viên</option>
            {members.map((member) => (
              <option key={member.id} value={member.id}>{member.fullName}</option>
            ))}
          </select>
          <input
            placeholder="Tìm theo tên sách"
            value={filters.keyword}
            onChange={(e) => changeFilter("keyword", e.target.value)}
          />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Sách</th><th>Thành viên</th><th>Ngày mượn</th><th>Hạn trả</th><th>Phạt</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {loans.map((loan) => (
              <Fragment key={loan.id}>
                <tr>
                  <td>{loan.id}</td>
                  <td>{loan.book?.title}</td>
                  <td>{loan.member?.fullName}</td>
                  <td className="nowrap">{loan.borrowDate}</td>
                  <td className="nowrap">{loan.dueDate}</td>
                  <td className="nowrap">
                    {money(loan.renewalFine + loan.lateFine)}
                    {loan.damageFee > 0 && <div className="damage-fee">+ {money(loan.damageFee)} phí hỏng</div>}
                  </td>
                  <td>{STATUS_LABELS[loan.status] || loan.status}</td>
                  <td className="nowrap">
                    {loan.status === "RESERVED" && (
                      <button type="button" disabled={pickingUpId !== null} onClick={() => handlePickUp(loan)}>
                        Nhận sách
                      </button>
                    )}
                    {loan.status === "BORROWED" && (
                      <>
                        <button type="button" onClick={() => togglePanel(loan.id, "renew")}>Gia hạn</button>{" "}
                        <button type="button" onClick={() => togglePanel(loan.id, "return")}>Trả sách</button>
                      </>
                    )}{" "}
                    <button type="button" className="secondary" onClick={() => togglePanel(loan.id, "history")}>
                      Lịch sử
                    </button>
                  </td>
                </tr>
                {openPanel.loanId === loan.id && openPanel.button !== "return" && (
                  <tr>
                    <td colSpan={8}>
                      <RenewalPanel key={loan.id} loan={loan} submitting={submittingId !== null} onRenew={handleRenew} />
                    </td>
                  </tr>
                )}
                {openPanel.loanId === loan.id && openPanel.button === "return" && loan.status === "BORROWED" && (
                  <tr>
                    <td colSpan={8}>
                      <ReturnPanel loan={loan} submitting={submittingId !== null} onReturn={handleReturn} />
                    </td>
                  </tr>
                )}
              </Fragment>
            ))}
          </tbody>
        </table>
      </div>

      {today && <ReturnReport today={today} version={returnVersion} />}
    </div>
  );
}
