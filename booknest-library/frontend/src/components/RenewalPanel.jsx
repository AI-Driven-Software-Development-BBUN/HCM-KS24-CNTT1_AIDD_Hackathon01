import { useEffect, useState } from "react";
import { fetchRenewals, renewLoan } from "../api/loansApi";
import { money } from "../format";

const EXTRA_DAY_OPTIONS = [1, 2, 3, 4, 5, 6, 7];
const MAX_RENEWALS = 2;

/** Renewal form and history of one loan. Render it with key={loan.id} so each loan starts with a clean state. */
export default function RenewalPanel({ loan, onDone }) {
  const [history, setHistory] = useState(null);
  const [loadError, setLoadError] = useState("");
  const [extraDays, setExtraDays] = useState(1);
  const [submitting, setSubmitting] = useState(false);

  // renewalCount changes when anyone renews this loan, so the history is reloaded too.
  useEffect(() => {
    let active = true;
    fetchRenewals(loan.id)
      .then((data) => {
        if (!active) return;
        setHistory(data.history);
        setLoadError("");
      })
      .catch((err) => active && setLoadError(err.message));
    return () => {
      active = false;
    };
  }, [loan.id, loan.renewalCount]);

  async function handleRenew(event) {
    event.preventDefault();
    setSubmitting(true);
    try {
      const data = await renewLoan(loan.id, extraDays);
      setHistory(data.history);
      const fineText = data.fine > 0 ? `phạt cần thu ${money(data.fine)}` : "không phạt";
      await onDone({ type: "ok", text: `Đã gia hạn phiếu #${loan.id}, hạn mới ${data.loan.dueDate}, ${fineText}` });
    } catch (err) {
      await onDone({ type: "err", text: `Phiếu #${loan.id}: ${err.message}` });
    }
    setSubmitting(false);
  }

  const missingDetails = history ? loan.renewalCount - history.length : 0;

  return (
    <div className="renewal-panel">
      <strong>
        Đã gia hạn {loan.renewalCount}/{MAX_RENEWALS} lần, tổng {loan.renewedDays} ngày
      </strong>

      {loan.status === "BORROWED" && (
        <form className="renewal-form" onSubmit={handleRenew}>
          <label>
            Thêm{" "}
            <select value={extraDays} onChange={(e) => setExtraDays(Number(e.target.value))}>
              {EXTRA_DAY_OPTIONS.map((days) => (
                <option key={days} value={days}>{days}</option>
              ))}
            </select>{" "}
            ngày
          </label>
          <button type="submit" disabled={submitting}>Xác nhận gia hạn</button>
        </form>
      )}

      {loadError && <p>Không tải được lịch sử: {loadError}</p>}
      {!history && !loadError && <p>Đang tải lịch sử...</p>}
      {missingDetails > 0 && <p>{missingDetails} lần gia hạn trước đây không có chi tiết</p>}
      {history?.length === 0 && loan.renewalCount === 0 && <p>Chưa có lần gia hạn nào</p>}
      {history?.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Ngày thực hiện</th><th>Hạn cũ</th><th>Hạn mới</th><th>Số ngày</th><th>Phạt</th>
            </tr>
          </thead>
          <tbody>
            {history.map((renewal) => (
              <tr key={renewal.id}>
                <td>{renewal.renewedDate}</td>
                <td>{renewal.oldDueDate}</td>
                <td>{renewal.newDueDate}</td>
                <td>{renewal.extraDays}</td>
                <td>{money(renewal.fine)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
