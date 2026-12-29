#!/usr/bin/env bash
# Runs the section 4.1 cases against a backend loaded with a fresh init.sql (needs curl and node).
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
list() { echo "\$ curl \"$API/loans$1\""; curl -s -w '\n%{http_code}' "$API/loans$1" | show; }
pickup() { echo "\$ curl -X POST \"$API/loans/$1/pickup\""; curl -s -w '\n%{http_code}' -X POST "$API/loans/$1/pickup" | show; }
create() { echo "\$ curl -X POST \"$API/loans\" -d '$1'"; curl -s -w '\n%{http_code}' -H 'Content-Type: application/json' -d "$1" "$API/loans" | show; }

echo "# Search by title"
for query in '' '?keyword=harry' '?keyword=HARRY' '?keyword=%20Clean%20Code' '?keyword=%20%20'; do list "$query"; done
echo; echo "# Filter by member"
for query in '?memberId=1' '?memberId=1&status=RESERVED' '?memberId=1&status=RESERVED&keyword=harry' '?memberId=3&status=CANCELLED' \
  '?memberId=abc' '?memberId=0' '?memberId=-1' '?memberId=1.5' '?memberId=99' '?memberId=99999999999999999999'; do list "$query"; done
echo; echo "# Pick up"
for id in 1 4 2 3 5 13 12 1 999 abc; do pickup "$id"; done
echo; echo "# Existing features still work"
list '?status=WRONG'
create '{"memberId":2,"bookId":1,"borrowDate":"2026-12-24"}'
create '{"memberId":1,"bookId":1,"borrowDate":"2026-12-24"}'
