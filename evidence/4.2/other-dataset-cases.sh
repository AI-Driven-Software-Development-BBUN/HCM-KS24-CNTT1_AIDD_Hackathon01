#!/usr/bin/env bash
# Runs renewals against other-dataset.sql with BOOKNEST_TODAY=2027-03-01 (needs curl and node).
API=${API:-http://localhost:8081/api}

renew() {
  echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2/renew\" -H 'Content-Type: application/json' -d '{\"extraDays\":$3}'"
  curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "{\"extraDays\":$3}" "$API/loans/$2/renew" | node -e '
    const [json, status] = require("fs").readFileSync(0, "utf8").split("\n");
    const { error, loan, fine } = JSON.parse(json);
    console.log(status, JSON.stringify(error ? { error } : { id: loan.id, dueDate: loan.dueDate, renewedDays: loan.renewedDays, fine }));'
}

renew 'Quá hạn 4 ngày, mức 2.500: phạt 3 x 2.500 + 1 x 5.000 = 12.500; hạn mới 03-04' 910 3
renew 'Quá hạn 5 ngày, mức 2.500: phạt 3 x 2.500 + 2 x 5.000 = 17.500; hạn mới 03-02' 911 1
renew 'Quá hạn 5 ngày, mức 6.000: 42.000 vượt giá sách 40.000 nên phạt 40.000' 912 3
renew 'Quá hạn 6 ngày: 409' 913 1
renew 'Thành viên 1201 đã dùng 3 ngày (phiếu 912); phiếu 914 đã trả có 7 ngày không tính: thêm 7 được' 915 7
renew 'Thành viên 1201 đã dùng đủ 10 ngày: 409' 915 1
