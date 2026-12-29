#!/usr/bin/env bash
# Runs the section 4.2 cases against a backend loaded with a fresh init.sql (needs curl and node).
# Usage: bash evidence/4.2/api-cases.sh success, then quota, then error (later groups rely on earlier ones).
# Loans are printed with the renewal fields only; errors are printed as the raw body.
API=${API:-http://localhost:8080/api}

show() {
  node -e '
    const lines = require("fs").readFileSync(0, "utf8").split("\n");
    const status = lines.pop();
    const body = JSON.parse(lines.join("\n"));
    const brief = ({ id, dueDate, renewalCount, renewedDays, renewalFine }) => ({ id, dueDate, renewalCount, renewedDays, renewalFine });
    if (body.loans) body.loans = body.loans.filter((l) => l.id === Number(process.argv[1])).map(brief);
    if (body.loan) body.loan = brief(body.loan);
    console.log(status, JSON.stringify(body));' "$1"
}
# Each helper takes the expectation first, so it is printed next to the real output.
renew() { echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2/renew\" -H 'Content-Type: application/json' -d '$3'"; curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "$3" "$API/loans/$2/renew" | show; }
history() { echo; echo "# $1"; echo "\$ curl \"\$API/loans/$2/renewals\""; curl -s -w '\n%{http_code}' "$API/loans/$2/renewals" | show; }
loan() { echo; echo "# $1"; echo "\$ curl \"\$API/loans\"   (chỉ in phiếu $2)"; curl -s -w '\n%{http_code}' "$API/loans" | show "$2"; }

success_cases() {
  history 'Phiếu 5 chưa gia hạn: lịch sử rỗng' 5
  renew 'Phiếu 5 chưa quá hạn, thêm 3 ngày: hạn 12-24 -> 12-27, phạt 0' 5 '{"extraDays":3}'
  renew 'Phiếu 5 lần 2, thêm 7 ngày, tổng đúng 10: hạn mới 2027-01-03, phạt 0' 5 '{"extraDays":7}'
  renew 'Phiếu 20 đúng ngày hạn trả, thêm 1 ngày: hạn mới 12-23, phạt 0' 20 '{"extraDays":1}'
  renew 'Phiếu 6 quá hạn 3 ngày, thêm 7 ngày: hạn mới 12-29, phạt 3 x 5.000 = 15.000' 6 '{"extraDays":7}'
  history 'Lịch sử phiếu 5: 2 dòng, lần cũ trước' 5
}

quota_cases() {
  renew 'Thành viên 3 đã dùng 7 ngày ở phiếu 9; phiếu 10 thêm 4 ngày (tổng 11): 409' 10 '{"extraDays":4}'
  renew 'Phiếu 10 thêm 3 ngày (tổng đúng 10): được, hạn 12-26 -> 12-29' 10 '{"extraDays":3}'
}

error_cases() {
  renew 'Phiếu 5 gia hạn lần 3: 409' 5 '{"extraDays":1}'
  renew 'Phiếu 7 quá hạn 7 ngày: 409' 7 '{"extraDays":3}'
  renew 'Phiếu 8 quá hạn 22 ngày: 409' 8 '{"extraDays":3}'
  renew 'Phiếu 1 RESERVED: 409' 1 '{"extraDays":3}'
  renew 'Phiếu 13 RETURNED: 409' 13 '{"extraDays":3}'
  renew 'Phiếu 12 CANCELLED: 409' 12 '{"extraDays":3}'
  renew 'Phiếu không tồn tại: 404' 999 '{"extraDays":3}'
  renew 'extraDays bằng 0: 400' 11 '{"extraDays":0}'
  renew 'extraDays bằng 8: 400' 11 '{"extraDays":8}'
  renew 'extraDays là 2.5: 400' 11 '{"extraDays":2.5}'
  renew 'extraDays là chuỗi "3": 400' 11 '{"extraDays":"3"}'
  renew 'extraDays là chuỗi "abc": 400' 11 '{"extraDays":"abc"}'
  renew 'Thiếu extraDays: 400' 11 '{}'
  loan 'Phiếu 11 không đổi sau các ca 400' 11
  history 'Lịch sử của phiếu không tồn tại: 404' 999
}

case "$1" in
  success) success_cases ;;
  quota) quota_cases ;;
  error) error_cases ;;
  *) echo "Usage: $0 success|quota|error" >&2; exit 1 ;;
esac
