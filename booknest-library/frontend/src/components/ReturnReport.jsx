import { useEffect, useRef, useState } from "react";
import { fetchMemberReport } from "../api/loansApi";
import { money } from "../format";

/** Returned loans per member in a date range. Render it only once the system date is known. */
export default function ReturnReport({ today, version }) {
  const [range, setRange] = useState({ from: `${today.slice(0, 8)}01`, to: today });
  const [report, setReport] = useState(null);
  const [error, setError] = useState("");
  const latestRequest = useRef(0);
  // The range last asked for, which differs from the inputs once they are edited again.
  const requestedRange = useRef(null);

  async function loadReport(requested) {
    const requestId = ++latestRequest.current;
    requestedRange.current = requested;
    try {
      const data = await fetchMemberReport(requested.from, requested.to);
      if (requestId !== latestRequest.current) return;
      setReport({ ...requested, members: data.members });
      setError("");
    } catch (err) {
      if (requestId !== latestRequest.current) return;
      setReport(null);
      setError(err.message);
    }
  }

  // version changes after each returned loan, which may belong to the range on screen.
  useEffect(() => {
    if (requestedRange.current) loadReport(requestedRange.current);
  }, [version]);

  function handleSubmit(event) {
    event.preventDefault();
    loadReport(range);
  }

  return (
    <div className="card return-report">
      <h3>Báo cáo trả sách</h3>
      <form className="panel-form" onSubmit={handleSubmit}>
        <label>
          Từ ngày <input type="date" value={range.from} onChange={(e) => setRange({ ...range, from: e.target.value })} />
        </label>
        <label>
          Đến ngày <input type="date" value={range.to} onChange={(e) => setRange({ ...range, to: e.target.value })} />
        </label>
        <button type="submit">Xem báo cáo</button>
      </form>

      {error && <p className="report-error" role="alert">Không xem được báo cáo: {error}</p>}
      {report && <p>Sách trả từ {report.from} đến {report.to}</p>}
      {report?.members.length === 0 && <p>Không có phiếu trả trong khoảng này</p>}
      {report?.members.length > 0 && (
        <table>
          <thead>
            <tr>
              <th>Mã</th><th>Thành viên</th><th>Số phiếu đã trả</th><th>Số phiếu trả trễ</th><th>Tổng phạt</th>
            </tr>
          </thead>
          <tbody>
            {report.members.map((row) => (
              <tr key={row.memberId}>
                <td>{row.memberId}</td>
                <td>{row.memberName}</td>
                <td>{row.returnedCount}</td>
                <td>{row.lateCount}</td>
                <td>{money(row.totalFine)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  );
}
