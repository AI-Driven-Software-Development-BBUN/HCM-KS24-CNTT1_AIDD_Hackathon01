import { useState } from "react";

/** Confirmation step for returning one loan: a return cannot be undone. */
export default function ReturnPanel({ loan, submitting, onReturn }) {
  const [condition, setCondition] = useState("GOOD");

  function handleSubmit(event) {
    event.preventDefault();
    onReturn(loan, condition);
  }

  return (
    <form className="loan-panel panel-form" onSubmit={handleSubmit}>
      <label>
        Tình trạng sách{" "}
        <select value={condition} onChange={(e) => setCondition(e.target.value)}>
          <option value="GOOD">Bình thường</option>
          <option value="MINOR_DAMAGE">Hỏng nhẹ</option>
        </select>
      </label>
      <button type="submit" disabled={submitting}>Xác nhận trả sách</button>
    </form>
  );
}
