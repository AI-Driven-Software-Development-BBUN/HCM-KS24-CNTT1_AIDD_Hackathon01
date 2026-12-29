#!/usr/bin/env bash
# Sends overlapping renewals to a backend loaded with a fresh init.sql (needs curl and node).
API=${API:-http://localhost:8080/api}

renew() { curl -s -o /dev/null -w '%{http_code}\n' -H 'Content-Type: application/json' -d "{\"extraDays\":$2}" "$API/loans/$1/renew"; }
loan() {
  curl -s "$API/loans" | node -e '
    const loan = JSON.parse(require("fs").readFileSync(0, "utf8")).loans.find((l) => l.id === Number(process.argv[1]));
    const { id, dueDate, renewalCount, renewedDays, renewalFine } = loan;
    console.log(JSON.stringify({ id, dueDate, renewalCount, renewedDays, renewalFine }));' "$1"
}
history_size() { curl -s "$API/loans/$1/renewals" | node -e 'console.log("history rows:", JSON.parse(require("fs").readFileSync(0, "utf8")).history.length)'; }

echo "# 10 yêu cầu cùng lúc trên phiếu 6 (trễ 3 ngày), mỗi yêu cầu 1 ngày: 2 lần 200, 8 lần 409, phạt 15.000 một lần"
for _ in $(seq 10); do renew 6 1 & done | sort | uniq -c
loan 6; history_size 6

echo "# Phiếu 11 và 20 của thành viên 5, mỗi phiếu 6 ngày, gửi cùng lúc: chỉ 1 phiếu được gia hạn"
{ renew 11 6 & renew 20 6 & wait; } | sort | uniq -c
loan 11; loan 20
