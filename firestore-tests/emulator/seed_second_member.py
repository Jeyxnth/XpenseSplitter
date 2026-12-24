"""
Local Firebase emulator only. Adds a second test person (Bob) to a group and one dinner he paid
for, so Settle up and payment confirmation can be tried with two accounts before invites exist.

    python seed_second_member.py <groupId> <firstMemberUid>

Test accounts (emulator only, never real): Asha signs up in the app as asha@example.test with
password testpass-asha-1; this script creates bob@example.test with password testpass-bob-1.
"""
import json, sys, urllib.request
G, ASHA = sys.argv[1], sys.argv[2]
def req(url, body=None, method="POST", owner=False):
    h = {"Content-Type": "application/json"}
    if owner: h["Authorization"] = "Bearer owner"
    r = urllib.request.Request(url, data=json.dumps(body).encode() if body is not None else None, headers=h, method=method)
    return json.load(urllib.request.urlopen(r))
a = req("http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake",
        {"email": "bob@example.test", "password": "testpass-bob-1", "displayName": "Bob", "returnSecureToken": True})
bob = a["localId"]
B = "http://127.0.0.1:8080/v1/projects/xpensesplitter/databases/(default)/documents"
s = lambda v: {"stringValue": v}
i = lambda v: {"integerValue": str(v)}
req(f"{B}/users/{bob}", {"fields": {"name": s("Bob"), "email": s("bob@example.test"), "upiId": s("bob.test@okaxis")}}, "PATCH", True)
g = req(f"{B}/groups/{G}", method="GET", owner=True)["fields"]
g["memberIds"]["arrayValue"]["values"].append(s(bob))
g["members"]["mapValue"]["fields"][bob] = {"mapValue": {"fields": {"name": s("Bob"), "upiId": s("bob.test@okaxis"), "photoUrl": {"nullValue": None}, "avatar": s("LEAF")}}}
req(f"{B}/groups/{G}?updateMask.fieldPaths=memberIds&updateMask.fieldPaths=members", {"fields": g}, "PATCH", True)
now = "2026-12-24T08:00:00Z"
req(f"{B}/groups/{G}/expenses/e-dinner", {"fields": {
    "title": s("Dinner at Gunpowder"), "amountPaise": i(200000),
    "paidBy": {"mapValue": {"fields": {bob: i(200000)}}},
    "shares": {"mapValue": {"fields": {bob: i(100000), ASHA: i(100000)}}},
    "splitType": s("EQUAL"), "category": s("food"), "note": {"nullValue": None},
    "date": {"timestampValue": now}, "updatedAt": {"timestampValue": now},
    "createdBy": s(bob), "createdAt": {"timestampValue": now}}}, "PATCH", True)
print("bob", bob)
