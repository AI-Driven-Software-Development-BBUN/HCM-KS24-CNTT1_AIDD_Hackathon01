#!/usr/bin/env bash
# Runs the section 4.1 cases against a backend loaded with a fresh init.sql (needs curl and node).
# Usage: bash evidence/4.1/api-cases.sh success   then   bash evidence/4.1/api-cases.sh error
# Run "success" first: one error case picks up loan 1 a second time.
# Lists are printed as "status count ids" to stay readable; errors are printed as the raw body.
API=${API:-http://localhost:8080/api}

show() {
  node -e '
    const lines = require("fs").readFileSync(0, "utf8").split("\n");
    const status = lines.pop();
    const body = JSON.parse(lines.join("\n"));
    const brief = ({ id, status, borrowDate, dueDate }) => ({ id, status, borrowDate, dueDate });
    if (body.loans) console.log(status, `count=${body.loans.length} ids=${JSON.stringify(body.loans.map((l) => l.id))}`);
    else console.log(status, JSON.stringify(body.loan ? brief(body.loan) : body));'
}
# Each helper takes the expectation first, so it is printed next to the real output.
list() { echo; echo "# $1"; echo "\$ curl \"\$API/loans$2\""; curl -s -w '\n%{http_code}' "$API/loans$2" | show; }
pickup() { echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2/pickup\""; curl -s -w '\n%{http_code}' -X POST "$API/loans/$2/pickup" | show; }
create() { echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans\" -H 'Content-Type: application/json' -d '$2'"; curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "$2" "$API/loans" | show; }

success_cases() {
  list 'Không lọc: đủ 20 phiếu' ''
  list 'Tìm harry (chữ thường): thấy phiếu 1 và 6' '?keyword=harry'
  list 'Tìm HARRY (chữ hoa): giống harry' '?keyword=HARRY'
  list 'Tìm " Clean Code" (dấu cách ở đầu): thấy phiếu 2' '?keyword=%20Clean%20Code'
  list 'Từ khoá chỉ có khoảng trắng: coi như không tìm' '?keyword=%20%20'
  list 'Lọc thành viên 1' '?memberId=1'
  list 'Thành viên 1 + trạng thái RESERVED' '?memberId=1&status=RESERVED'
  list 'Thành viên 1 + trạng thái RESERVED + tên sách harry' '?memberId=1&status=RESERVED&keyword=harry'
  list 'Thành viên có thật nhưng không có phiếu khớp: danh sách rỗng' '?memberId=3&status=CANCELLED'
  pickup 'Nhận phiếu 1, hẹn 12-22 (ngày giữ đầu tiên): BORROWED, hạn trả vẫn 2027-01-05' 1
  pickup 'Nhận phiếu 4, hẹn 12-20 (ngày giữ cuối cùng): BORROWED, hạn trả vẫn 2027-01-03' 4
  create 'Chức năng cũ: tạo phiếu đặt giữ, 201' '{"memberId":2,"bookId":1,"borrowDate":"2026-12-24"}'
}

error_cases() {
  list 'memberId là chữ: 400' '?memberId=abc'
  list 'memberId bằng 0: 400' '?memberId=0'
  list 'memberId âm: 400' '?memberId=-1'
  list 'memberId là số thập phân: 400' '?memberId=1.5'
  list 'Thành viên không tồn tại: 404' '?memberId=99'
  list 'memberId vượt kiểu long: 404, không phải 500' '?memberId=99999999999999999999'
  list 'Chức năng cũ: status sai, 400' '?status=WRONG'
  pickup 'Nhận phiếu 2, hẹn 12-24, chưa tới ngày: 409' 2
  pickup 'Nhận phiếu 3, hẹn 12-18, hết hạn giữ: 409' 3
  pickup 'Nhận phiếu 5 đang BORROWED: 409' 5
  pickup 'Nhận phiếu 13 đã RETURNED: 409' 13
  pickup 'Nhận phiếu 12 đã CANCELLED: 409' 12
  pickup 'Nhận lại phiếu 1 vừa nhận: 409' 1
  pickup 'Phiếu không tồn tại: 404' 999
  pickup 'Mã phiếu không phải số: 400' abc
  list 'Phiếu 2 và 3 bị từ chối ở trên vẫn là RESERVED' '?status=RESERVED'
  create 'Chức năng cũ: thành viên đã giữ đủ 3 phiếu, 409' '{"memberId":1,"bookId":1,"borrowDate":"2026-12-24"}'
}

case "$1" in
  success) success_cases ;;
  error) error_cases ;;
  *) echo "Usage: $0 success|error" >&2; exit 1 ;;
esac
