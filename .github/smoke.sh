#!/usr/bin/env bash
# Checks a running SplitEase (GlassFish + MySQL, sample data loaded) through its REST API.
# WARNING: it adds and deletes rows. Use it only on a throw-away database.
set -euo pipefail
BASE="${1:-http://localhost:8080/SplitEase}"
API="$BASE/api"
OUT="$(mktemp)"

# call METHOD PATH EXPECTED_STATUS [JSON]   -> body in $OUT
call() {
  local args=(-s -o "$OUT" -w '%{http_code}' -X "$1" -H 'Content-Type: application/json')
  [ $# -ge 4 ] && args+=(--data-binary "$4")
  local got; got="$(curl "${args[@]}" "$API$2")"
  echo "$1 /SplitEase/api$2 -> $got"
  [ "$got" = "$3" ] || { echo "expected $3, body:"; cat "$OUT"; exit 1; }
}
# want JQ_EXPRESSION : must be true for the last body
want() { jq -e "$1" "$OUT" > /dev/null || { echo "failed check: $1"; cat "$OUT"; exit 1; }; echo "  ok: $1"; }

echo "== pages and headers"
curl -sf "$BASE/" | grep -q 'ng-app="splitEase"'
for f in js/app.js js/replay.js js/theme.js js/lib/qrcode.js views/group.html views/replay.html views/upi-edit.html; do curl -sf -o /dev/null "$BASE/$f"; done
curl -sfI "$BASE/" | grep -i '^content-security-policy'

echo "== reading"
call GET /stats 200;               want '.groups == 3 and .expenses == 12'
call GET /groups/1/balances 200;   want '.simplifiedCount == 4 and (.balances | map(.net) | add | fabs) < 0.001'
                                   want '.provenMinimum and .method == "greedy" and .greedyCount == 4'
PAIRS="$(jq .pairwiseCount "$OUT")"
call GET /groups/1/settle-trace 200; want "(.before | length) == $PAIRS and (.steps | length) == 4"
call GET /groups/1/export 200;     grep -q 'SETTLE UP' "$OUT"

echo "== errors keep the right status and leak nothing"
call GET  /groups/999 404;         want '.error == "Group 999 not found"'
call GET  /nowhere 404;            want '.status == 404'
call PUT  /stats 405;              want '.status == 405'
call POST /groups/1/expenses 400 '{not json'
call POST /groups/1/expenses 400 '{"description":"x","amount":10,"paidBy":1,"splitType":"EQUAL","participants":[null]}'
call POST /groups/1/settlements 400 '{"fromUser":3,"toUser":2,"amount":0.001}'

echo "== a 0% participant pays nothing"
call POST /groups/1/expenses 200 '{"description":"smoke","amount":1.01,"paidBy":1,"splitType":"PERCENT","category":"Food","expenseDate":"2026-10-05","participants":[{"userId":3,"value":0},{"userId":1,"value":50},{"userId":2,"value":50}]}'
want '[.shares[] | select(.userId == 3) | .amount] == [0]'
ID="$(jq .id "$OUT")"

echo "== editing a bill"
net() { call GET "/groups/1/balances" 200; NET="$(jq ".balances[] | select(.userId == $1) | .net" "$OUT")"; }
net 3; BEFORE="$NET"
call PUT "/expenses/$ID" 400 '{"description":"smoke","amount":300,"paidBy":1,"splitType":"EXACT","participants":[{"userId":3,"value":299}]}'
net 3; [ "$NET" = "$BEFORE" ] || { echo "a rejected edit changed a balance"; exit 1; }
call PUT "/expenses/$ID" 200 '{"description":"smoke edited","amount":300,"paidBy":1,"splitType":"EXACT","category":"Travel","expenseDate":"2026-10-04","participants":[{"userId":3,"value":300}]}'
want '.description == "smoke edited" and (.shares | length) == 1 and .groupId == 1'
net 3; jq -en "($BEFORE - ($NET) - 300 | fabs) < 0.001" > /dev/null || { echo "edit did not change the balance by 300"; exit 1; }
call GET /groups/1/members/3/statement 200; want "((last | .balance) - ($NET) | fabs) < 0.001"
call GET /groups/1/members/7/statement 404
call PUT /expenses/99999 404 '{"description":"x","amount":1,"paidBy":1,"splitType":"EQUAL","participants":[{"userId":1}]}'
call DELETE "/expenses/$ID" 204
call DELETE "/expenses/$ID" 404

echo "== UPI hand-off (a link only: nothing is opened or paid)"
call PUT /users/2/upi 400 '{"upiId":"not an id"}'
call PUT /users/2/upi 200 '{"upiId":"aditi.demo@example"}'; want '.upiId == "aditi.demo@example"'
call GET /groups/1/balances 200
want '[.payments[] | select(.toUser == 2) | .upiLink | startswith("upi://pay?pa=aditi.demo@example&pn=Aditi%20Kulkarni&am=")] | length > 0 and all'
want '[.payments[] | select(.toUser == 3 or .toUser == 4 or .toUser == 5) | has("upiLink")] | any | not'
echo "Smoke test passed"
