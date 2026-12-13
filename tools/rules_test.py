"""Checks the live Firestore rules with throw-away guest accounts; everything it creates is deleted again.
Also the quickest way to see whether the app's data format is accepted: run  python tools/rules_test.py"""
import json, random, string, sys, time, urllib.error, urllib.request

KEY, PROJECT = "AIzaSyAtuW6K8iCikPCu5MdIXffAipF1Ji0yfyQ", "kadrokur-de607"
DB = f"projects/{PROJECT}/databases/(default)/documents"
URL = "https://firestore.googleapis.com/v1/"

def call(method, url, body=None, token=None):
    r = urllib.request.Request(url, json.dumps(body).encode() if body is not None else None, {"Content-Type": "application/json", **({"Authorization": "Bearer " + token} if token else {})}, method=method)
    try:
        with urllib.request.urlopen(r, timeout=30) as x: return x.status, json.loads(x.read() or b"{}")
    except urllib.error.HTTPError as e: return e.code, json.loads(e.read() or b"{}")

def val(v):
    if v is None: return {"nullValue": None}
    if isinstance(v, bool): return {"booleanValue": v}
    if isinstance(v, int): return {"integerValue": str(v)}
    if isinstance(v, float): return {"doubleValue": v}
    if isinstance(v, str): return {"stringValue": v}
    if isinstance(v, list): return {"arrayValue": {"values": [val(x) for x in v]}}
    return {"mapValue": {"fields": {k: val(x) for k, x in v.items()}}}

class User:
    def __init__(self):
        s, d = call("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:signUp?key={KEY}", {"returnSecureToken": True})
        if s != 200: sys.exit(f"guest sign-in failed: {d}")
        self.id, self.t = d["localId"], d["idToken"]
    def commit(self, *w): return call("POST", f"{URL}{DB}:commit", {"writes": list(w)}, self.t)[0]
    def get(self, path): return call("GET", f"{URL}{DB}/{path}", None, self.t)[0]
    def mine(self, col):
        q = {"structuredQuery": {"from": [{"collectionId": col}], "where": {"fieldFilter": {"field": {"fieldPath": "memberIds"}, "op": "ARRAY_CONTAINS", "value": val(self.id)}}}}
        return call("POST", f"{URL}{DB}:runQuery", q, self.t)
    def query_all(self, col): return call("POST", f"{URL}{DB}:runQuery", {"structuredQuery": {"from": [{"collectionId": col}]}}, self.t)[0]
    def gone(self): call("POST", f"https://identitytoolkit.googleapis.com/v1/accounts:delete?key={KEY}", {"idToken": self.t})

def put(path, data): return {"update": {"name": f"{DB}/{path}", "fields": {k: val(v) for k, v in data.items()}}}
def upd(path, **data): return {**put(path, data), "updateMask": {"fieldPaths": list(data)}, "currentDocument": {"exists": True}}
def rm(path): return {"delete": f"{DB}/{path}"}
def union(path, uid, op="appendMissingElements"): return {"transform": {"document": f"{DB}/{path}", "fieldTransforms": [{"fieldPath": "memberIds", op: {"values": [val(uid)]}}]}}

def now(): return int(time.time() * 1000)
def person(name, uid, **k):
    return {"name": name, "uid": uid, "status": "in", "source": "app", "approved": True, "pos": "MID", "pos2": None, "foot": "R", "age": 0, "number": 0,
            "skills": {"speed": 5}, "stats": {}, "respondedAt": now(), "regular": False, **k}
def match(u, **k):
    s = {"proposals": "all", "voting": True, "payTracking": True, "payVisible": "all", "webApproval": False, "ratings": True, "deadlineHours": 0, "subs": 2, "nameA": "", "nameB": "", "colorA": 4293212469, "colorB": 4280191205}
    s.update(k.pop("settings", {}))
    return {"title": "test", "organizerId": u.id, "organizerName": "Org", "adminIds": [u.id], "memberIds": [u.id], "proposerIds": [], "groupId": None, "venue": "x", "mapsUrl": "", "startAt": now() + 7200000,
            "durationMin": 60, "sizeA": 7, "sizeB": 7, "price": 100, "monthlyFee": False, "currency": "₺", "note": "", "status": "open", "settings": s, "lineup": {}, "result": None, "createdAt": now(), **k}

bad = 0
def check(name, status, ok):
    global bad
    good = (status == 200) == ok
    if not good: bad += 1
    print(("  ok   " if good else "  FAIL ") + name + ("" if good else f"  (HTTP {status}, expected {'allowed' if ok else 'refused'})"))

def main():
    org, ali, eve = User(), User(), User()
    rnd = lambda: "T" + "".join(random.choices(string.ascii_uppercase, k=5))
    c, g, w, b = rnd(), rnd(), rnd(), rnd(); M, G = f"matches/{c}", f"groups/{g}"
    try:
        check("organizer creates a match with players", org.commit(put(M, match(org)), put(f"{M}/players/{org.id}", person("Org", org.id)), put(f"{M}/players/man1", person("Veli", None, source="manual"))), True)
        check("creating a match for someone else", eve.commit(put(f"matches/{rnd()}", match(org))), False)
        check("stranger opens the match by code", ali.get(M), True)
        check("nobody can list all matches", eve.query_all("matches"), False)
        check("player answers from the app", ali.commit(put(f"{M}/players/{ali.id}", person("Ali", ali.id))), True)
        check("player becomes a member", ali.commit(union(M, ali.id)), True)
        s, d = ali.mine("matches"); check("player lists own matches", s if len([x for x in d if "document" in x]) == 1 else 0, True)
        check("member adds another person as member", ali.commit(union(M, eve.id)), False)
        check("player changes the answer", ali.commit(upd(f"{M}/players/{ali.id}", status="maybe", changedAt=now())), True)
        check("player returns to the list", ali.commit(upd(f"{M}/players/{ali.id}", status="in", respondedAt=now())), True)
        check("jumping the queue with an old time", ali.commit(upd(f"{M}/players/{ali.id}", respondedAt=1)), False)
        check("changing somebody else's answer", eve.commit(upd(f"{M}/players/{ali.id}", status="out")), False)
        check("removing somebody else", eve.commit(rm(f"{M}/players/{ali.id}")), False)
        check("player changes the match", ali.commit(upd(M, venue="elsewhere")), False)
        check("player makes himself organizer", ali.commit(upd(M, adminIds=[org.id, ali.id])), False)
        check("adding a second entry", ali.commit(put(f"{M}/players/fake", person("Fake", None))), False)
        check("web visitor takes over a listed name", eve.commit(upd(f"{M}/players/man1", uid=eve.id, source="web", status="out", changedAt=now())), True)
        check("taking over a name that is taken", ali.commit(upd(f"{M}/players/man1", uid=ali.id)), False)
        check("player reports a payment", ali.commit(put(f"{M}/payments/{ali.id}", {"status": "pending", "method": "cash", "updatedAt": now()})), True)
        check("player confirms the own payment", ali.commit(put(f"{M}/payments/{ali.id}", {"status": "paid", "method": "cash", "updatedAt": now()})), False)
        check("payment for somebody else", eve.commit(put(f"{M}/payments/{ali.id}", {"status": "none", "method": "", "updatedAt": now()})), False)
        check("organizer confirms the payment", org.commit(put(f"{M}/payments/{ali.id}", {"status": "paid", "method": "cash", "updatedAt": now()})), True)
        check("player takes back a confirmed payment", ali.commit(put(f"{M}/payments/{ali.id}", {"status": "none", "method": "", "updatedAt": now()})), False)
        check("everybody sees the payments", ali.get(f"{M}/payments"), True)
        check("organizer hides the payments", org.commit(upd(M, settings=match(org, settings={"payVisible": "admins"})["settings"])), True)
        check("hidden payments stay hidden", eve.get(f"{M}/payments"), False)
        check("own payment stays visible", ali.get(f"{M}/payments/{ali.id}"), True)
        check("player proposes a line-up", ali.commit(put(f"{M}/proposals/{ali.id}", {"name": "Ali", "lineup": {"a": [ali.id], "b": ["man1"]}})), True)
        check("proposal of a non-member", eve.commit(put(f"{M}/proposals/{eve.id}", {"name": "Eve", "lineup": {}})), False)
        check("vote", eve.commit(put(f"{M}/votes/{eve.id}", {"p": ali.id})), True)
        check("second vote under another id", eve.commit(put(f"{M}/votes/{ali.id}", {"p": ali.id})), False)
        check("organizer sets the line-up", org.commit(upd(M, lineup={"a": [ali.id], "b": ["man1"], "balance": 90, "spots": {ali.id: [.5, .5]}})), True)
        check("rating before the end", ali.commit(put(f"{M}/ratings/{ali.id}", {"scores": {"man1": 7}, "mvp": None})), False)
        check("organizer saves the result", org.commit(upd(M, status="finished", result={"scoreA": 3, "scoreB": 2, "goals": {ali.id: 3}})), True)
        check("rating after the end", ali.commit(put(f"{M}/ratings/{ali.id}", {"scores": {"man1": 7}, "mvp": "man1"})), True)
        check("others read a rating", eve.get(f"{M}/ratings/{ali.id}"), False)
        check("organizer reads the ratings", org.get(f"{M}/ratings"), True)
        check("answer after the end", ali.commit(upd(f"{M}/players/{ali.id}", status="out")), False)
        # blocking and reports
        check("organizer blocks a visitor", org.commit(put(f"matches/{b}", match(org)), upd(f"matches/{b}", blockedIds=[eve.id])), True)
        check("blocked visitor answers", eve.commit(put(f"matches/{b}/players/{eve.id}", person("Eve", eve.id))), False)
        check("blocked visitor becomes a member", eve.commit(union(f"matches/{b}", eve.id)), False)
        check("another player still answers", ali.commit(put(f"matches/{b}/players/{ali.id}", person("Ali", ali.id))), True)
        check("player blocks somebody", ali.commit(upd(f"matches/{b}", blockedIds=[org.id])), False)
        check("report with extra data", eve.commit(put(f"reports/{b}", {"code": b, "reason": "user", "text": "", "by": eve.id})), False)
        check("reports cannot be read", eve.get(f"reports/{b}"), False)
        # approval and deadline
        check("match with web approval", org.commit(put(f"matches/{w}", match(org, settings={"webApproval": True, "deadlineHours": 1}))), True)
        check("web answer pretending to be approved", eve.commit(put(f"matches/{w}/players/{eve.id}", person("Eve", eve.id, source="web"))), False)
        check("web answer waits for approval", eve.commit(put(f"matches/{w}/players/{eve.id}", person("Eve", eve.id, source="web", approved=False))), True)
        check("visitor approves himself", eve.commit(upd(f"matches/{w}/players/{eve.id}", approved=True)), False)
        check("organizer approves", org.commit(upd(f"matches/{w}/players/{eve.id}", approved=True)), True)
        check("organizer moves the match into the deadline", org.commit(upd(f"matches/{w}", startAt=now() + 600000)), True)
        check("answer after the deadline", eve.commit(upd(f"matches/{w}/players/{eve.id}", status="out")), False)
        # teams
        grp = {"name": "Team", "ownerId": org.id, "ownerName": "Org", "adminIds": [org.id], "memberIds": [org.id], "weekly": True, "weekday": 4, "minuteOfDay": 1260, "endDate": 0, "venue": "x", "mapsUrl": "",
               "durationMin": 60, "sizeA": 7, "sizeB": 7, "price": 100, "monthlyFee": False, "currency": "₺", "note": "", "settings": {}, "nextMatch": c, "nextMatchAt": now()}
        check("create a team", org.commit(put(G, grp), put(f"{G}/players/{org.id}", person("Org", org.id, regular=True)), put(f"{G}/players/m2", person("Can", None, regular=True))), True)
        check("join the team by taking over a name", ali.commit(upd(f"{G}/players/m2", uid=ali.id), union(G, ali.id)), True)
        check("making oneself a regular", eve.commit(put(f"{G}/players/{eve.id}", person("Eve", eve.id, regular=True))), False)
        check("joining the team", eve.commit(put(f"{G}/players/{eve.id}", person("Eve", eve.id)), union(G, eve.id)), True)
        check("member edits the team", ali.commit(upd(G, venue="y")), False)
        check("member leaves the team", ali.commit(rm(f"{G}/players/m2"), union(G, ali.id, "removeAllFromArray")), True)
        check("own profile", ali.commit(put(f"users/{ali.id}", {"name": "Ali"})), True)
        check("profile of others", eve.get(f"users/{ali.id}"), False)
        check("delete the match of others", ali.commit(rm(M)), False)
    finally:
        for p in (f"{M}/players/{org.id}", f"{M}/players/{ali.id}", f"{M}/players/man1", f"{M}/payments/{ali.id}", f"{M}/proposals/{ali.id}", f"{M}/votes/{eve.id}", f"{M}/ratings/{ali.id}", f"matches/{w}/players/{eve.id}", f"matches/{b}/players/{ali.id}",
                  f"{G}/players/{org.id}", f"{G}/players/{eve.id}", f"{G}/players/m2"): org.commit(rm(p))
        check("organizer deletes everything", org.commit(rm(M), rm(f"matches/{w}"), rm(f"matches/{b}"), rm(G)), True); ali.commit(rm(f"users/{ali.id}"))
        for u in (org, ali, eve): u.gone()
    print("all good" if not bad else f"{bad} problem(s)"); sys.exit(bool(bad))

if __name__ == "__main__": main()
