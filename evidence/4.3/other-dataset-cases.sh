#!/usr/bin/env bash
# Runs returns and a report against other-dataset.sql with BOOKNEST_TODAY=2027-03-01 (needs curl and node).
API=${API:-http://localhost:8081/api}

give_back() {
  echo; echo "# $1"; echo "\$ curl -X POST \"\$API/loans/$2/return\" -H 'Content-Type: application/json' -d '{\"condition\":\"$3\"}'"
  curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "{\"condition\":\"$3\"}" "$API/loans/$2/return" | node -e '
    const [json, status] = require("fs").readFileSync(0, "utf8").split("\n");
    const { error, loan } = JSON.parse(json);
    console.log(status, JSON.stringify(error ? { error } : { id: loan.id, returnedDate: loan.returnedDate, lateFine: loan.lateFine, damageFee: loan.damageFee, pointsChange: loan.pointsChange, memberPoints: loan.member.points }));'
}

give_back 'Trễ 1 ngày, mức 2.500: phạt 2.500, điểm không đổi (3)' 920 GOOD
give_back 'Trễ 4 ngày, mức 2.500: phạt 3 x 2.500 + 1 x 5.000 = 12.500; chỉ có 3 điểm nên trừ 3' 921 GOOD
give_back 'Trễ 6 ngày, mức 6.000: 54.000 vượt giá 40.000 nên phạt 40.000; phí hỏng 8.000; -10 điểm' 922 MINOR_DAMAGE
give_back 'Đúng ngày hạn, hỏng nhẹ: phạt 0, phí hỏng 20% x 99.999 làm tròn xuống 19.999, điểm không đổi' 923 MINOR_DAMAGE

echo; echo '# Tháng 2, tính cả ngày 02-01 và 02-28, bỏ phiếu trả 01-31: 2 phiếu, 1 trễ, 2.500 + 2.500 + 17.500 = 22.500'
echo '$ curl "$API/reports/members?from=2027-02-01&to=2027-02-28"'
curl -s -w '\n%{http_code}' "$API/reports/members?from=2027-02-01&to=2027-02-28" | { read -r body; read -r status; echo "$status $body"; }
