#!/usr/bin/env bash
# Forces two returns of member 3 to overlap: another session holds the member row until both requests wait for it.
# Needs a fresh init.sql, curl and the mysql client.
# Usage: MYSQL_PWD=<password> bash evidence/4.3/same-member-returns.sh   (extra mysql options go in MYSQL_OPTS)
API=${API:-http://localhost:8080/api}

sql() { mysql -u root $MYSQL_OPTS -N booknest_db -e "$1"; }

echo "# Phiếu 9 và 10 của thành viên 3 (5 điểm), trả đúng hạn cùng lúc: mỗi phiếu +10, phải còn 25 điểm"
echo "points before: $(sql 'SELECT points FROM members WHERE id = 3')"
sql 'START TRANSACTION; SELECT points FROM members WHERE id = 3 FOR UPDATE; SELECT SLEEP(3); COMMIT' > /dev/null &
sleep 1
for id in 9 10; do curl -s -o /dev/null -w "return $id: %{http_code}\n" -X POST "$API/loans/$id/return" & done | sort
wait
echo "points after: $(sql 'SELECT points FROM members WHERE id = 3')"
