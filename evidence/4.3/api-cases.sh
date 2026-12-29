#!/usr/bin/env bash
# Runs the section 4.3 cases against a backend loaded with a fresh init.sql (needs curl and node).
# Usage: bash evidence/4.3/api-cases.sh report, then success, then error (later groups rely on earlier ones).
# Loans are printed with the return fields only; reports and errors are printed as the raw body.
API=${API:-http://localhost:8080/api}

show() {
  node -e '
    const lines = require("fs").readFileSync(0, "utf8").split("\n");
    const status = lines.pop();
    const body = JSON.parse(lines.join("\n"));
    const brief = ({ id, status, returnedDate, returnCondition, renewalFine, lateFine, damageFee, pointsChange, member }) =>
      ({ id, status, returnedDate, returnCondition, renewalFine, lateFine, damageFee, pointsChange, memberPoints: member.points });
    if (body.loans) body.loans = body.loans.filter((l) => l.id === Number(process.argv[1])).map(brief);
    if (body.loan) body.loan = brief(body.loan);
    console.log(status, JSON.stringify(body));' "$1"
}
# Each helper takes the expectation first, so it is printed next to the real output.
post() { echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2\" -H 'Content-Type: application/json' -d '$3'"; curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "$3" "$API/loans/$2" | show; }
post_empty() { echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2\""; curl -s -w '\n%{http_code}' -X POST "$API/loans/$2" | show; }
report() { echo; echo "# $1"; echo "\$ curl \"\$API/reports/members$2\""; curl -s -w '\n%{http_code}' "$API/reports/members$2" | show; }
loan() { echo; echo "# $1"; echo "\$ curl \"\$API/loans\"   (chỉ in phiếu $2)"; curl -s -w '\n%{http_code}' "$API/loans" | show "$2"; }

report_cases() {
  report 'Ví dụ trong đề: thành viên 3 có 1 phiếu trả, 1 phiếu trễ, tổng 56.000' '?from=2026-12-01&to=2026-12-21'
  report 'Khoảng 1 ngày, tính cả hai đầu: chỉ có phiếu 13 trả ngày 11-30' '?from=2026-11-30&to=2026-11-30'
  report 'Khoảng không có phiếu trả: danh sách rỗng' '?from=2025-01-01&to=2025-01-31'
}

success_cases() {
  post 'Phiếu 7 trễ 7 ngày: phạt 3 x 3.000 + 4 x 6.000 = 33.000; thành viên chỉ có 8 điểm nên trừ 8, còn 0' 7/return '{"condition":"GOOD"}'
  post 'Phiếu 20 trả đúng ngày hạn: phạt 0, +10 điểm' 20/return '{"condition":"GOOD"}'
  post_empty 'Phiếu 10 không gửi body: mặc định GOOD, trước hạn, +10 điểm (5 -> 15)' 10/return
  post 'Phiếu 6 trễ 3 ngày: phạt 3 x 5.000 = 15.000, điểm không đổi' 6/return '{"condition":"GOOD"}'
  post 'Phiếu 8 trễ 22 ngày: 123.000 vượt giá sách 79.000 nên phạt 79.000, -10 điểm' 8/return '{"condition":"GOOD"}'
  post 'Phiếu 5 đúng hạn nhưng hỏng nhẹ: phí hỏng 20% x 86.000 = 17.200, không được +10' 5/return '{"condition":"MINOR_DAMAGE"}'
  report 'Báo cáo hôm nay gồm các phiếu vừa trả; phí hỏng của phiếu 5 không nằm trong tổng phạt' '?from=2026-12-22&to=2026-12-22'
}

error_cases() {
  post 'Trả lại phiếu 7 đã trả: 409' 7/return '{"condition":"GOOD"}'
  post 'Gia hạn phiếu 7 đã trả: 409' 7/renew '{"extraDays":1}'
  post_empty 'Nhận sách phiếu 7 đã trả: 409' 7/pickup
  post 'Trả phiếu 1 chưa nhận sách (RESERVED): 409' 1/return '{"condition":"GOOD"}'
  post 'Trả phiếu 12 đã huỷ: 409' 12/return '{"condition":"GOOD"}'
  post 'Trả phiếu 13 đã trả từ trước: 409' 13/return '{"condition":"GOOD"}'
  post 'Phiếu không tồn tại: 404' 999/return '{"condition":"GOOD"}'
  post 'Mã phiếu không phải số: 400' abc/return '{"condition":"GOOD"}'
  post 'condition là LOST: 400' 9/return '{"condition":"LOST"}'
  post 'condition viết thường: 400' 9/return '{"condition":"good"}'
  post 'condition rỗng: 400' 9/return '{"condition":""}'
  post 'condition là số: 400' 9/return '{"condition":1}'
  loan 'Phiếu 9 không đổi sau các ca 400' 9
  report 'Báo cáo thiếu from: 400' '?to=2026-12-21'
  report 'Báo cáo thiếu to: 400' '?from=2026-12-01'
  report 'Sai định dạng ngày: 400' '?from=01/12/2026&to=2026-12-21'
  report 'Ngày không có thật: 400' '?from=2026-02-30&to=2026-12-21'
  report 'from sau to: 400' '?from=2026-12-22&to=2026-12-21'
}

case "$1" in
  report) report_cases ;;
  success) success_cases ;;
  error) error_cases ;;
  *) echo "Usage: $0 report|success|error" >&2; exit 1 ;;
esac
