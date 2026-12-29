#!/usr/bin/env bash
# Sends overlapping returns to a backend loaded with a fresh init.sql (needs curl and node).
API=${API:-http://localhost:8080/api}

give_back() { curl -s -o /dev/null -w 'return %{http_code}\n' -X POST "$API/loans/$1/return"; }
renew() { curl -s -o /dev/null -w 'renew %{http_code}\n' -H 'Content-Type: application/json' -d "{\"extraDays\":$2}" "$API/loans/$1/renew"; }
loan() {
  curl -s "$API/loans" | node -e '
    const loan = JSON.parse(require("fs").readFileSync(0, "utf8")).loans.find((l) => l.id === Number(process.argv[1]));
    const { id, status, lateFine, pointsChange, member } = loan;
    console.log(JSON.stringify({ id, status, lateFine, pointsChange, memberPoints: member.points }));' "$1"
}

echo "# 10 yêu cầu trả phiếu 5 cùng lúc: 1 lần 200, 9 lần 409, thành viên 1 từ 40 lên 50 điểm"
for _ in $(seq 10); do give_back 5 & done | sort | uniq -c
loan 5

echo "# Trả cùng lúc phiếu 9 và 10 của thành viên 3 (5 điểm): cả hai 200, lên 25 điểm"
{ give_back 9 & give_back 10 & wait; } | sort | uniq -c
loan 9; loan 10

echo "# Trả và gia hạn cùng lúc phiếu 11: trả luôn 200, gia hạn 200 hoặc 409, cuối cùng là RETURNED"
{ give_back 11 & renew 11 1 & wait; } | sort | uniq -c
loan 11
