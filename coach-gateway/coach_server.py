"""Personal-preview STRONGHI gateway. Run behind a TLS reverse proxy; no client API keys."""
from __future__ import annotations
import hmac
import json
import os
import re
import threading
import time
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

MAX_BODY = 65536
MAX_SLOTS = 100
ID = re.compile(r"[a-z][a-z0-9_]{0,39}\Z")
KEY = re.compile(r"d[0-5]i(?:[0-9]|1[0-8])\Z")
GROUPS = {"Peito", "Pernas", "Costas", "Posteriores", "Core", "Ombros", "Braços", "Cardio", "Equilíbrio", "Mobilidade"}
LOCK = threading.Lock()
WINDOW: list[float] = []

def validate(payload: dict) -> dict:
    if type(payload) is not dict or set(payload) != {"version","goal","level","priority","recovery","slots"}:
        raise ValueError("invalid request")
    for name, maximum in {"version":1,"goal":3,"level":2,"priority":4,"recovery":2}.items():
        if type(payload[name]) is not int or not 0 <= payload[name] <= maximum:
            raise ValueError("invalid field")
    if payload["version"] != 1:
        raise ValueError("invalid version")
    slots = payload["slots"]
    if type(slots) is not list or not 1 <= len(slots) <= MAX_SLOTS:
        raise ValueError("invalid slots")
    keys = set()
    for slot in slots:
        if type(slot) is not dict or set(slot) != {"key","day","group","current","options"}:
            raise ValueError("invalid slot")
        key, day, group = slot["key"], slot["day"], slot["group"]
        if type(key) is not str or not KEY.fullmatch(key) or key in keys or type(day) is not int or day not in range(6) or int(key[1]) != day:
            raise ValueError("invalid slot key")
        if type(group) is not str or group not in GROUPS:
            raise ValueError("invalid group")
        keys.add(key)
        opts = slot["options"]
        if type(opts) is not list or not 1 <= len(opts) <= 12:
            raise ValueError("invalid options")
        seen = set()
        for opt in opts:
            if type(opt) is not dict or set(opt) != {"id","familiar"} or type(opt["id"]) is not str or not ID.fullmatch(opt["id"]) or opt["id"] in seen or type(opt["familiar"]) is not int or opt["familiar"] not in range(5):
                raise ValueError("invalid option")
            seen.add(opt["id"])
        if type(slot["current"]) is not str or slot["current"] not in seen:
            raise ValueError("invalid original")
    return payload

def output_schema(payload: dict) -> dict:
    props={s["key"]:{"type":"string","enum":[o["id"] for o in s["options"]]} for s in payload["slots"]}
    return {"type":"object","properties":{"choices":{"type":"object","properties":props,"required":list(props),"additionalProperties":False}},"required":["choices"],"additionalProperties":False}

def verify(payload: dict, result: dict) -> dict:
    if type(result) is not dict or set(result) != {"choices"} or type(result["choices"]) is not dict:
        raise ValueError("invalid result")
    choices=result["choices"]
    if set(choices) != {s["key"] for s in payload["slots"]}:
        raise ValueError("invalid slots")
    per_day={}
    for s in payload["slots"]:
        chosen=choices[s["key"]]
        if type(chosen) is not str or chosen not in {o["id"] for o in s["options"]}:
            raise ValueError("invalid option")
        used=per_day.setdefault(s["day"],set())
        if chosen in used: raise ValueError("duplicate exercise")
        used.add(chosen)
    return result

def refine(payload: dict) -> dict:
    model=os.environ["OPENAI_MODEL"]
    body={
        "model":model, "store":False,
        "instructions":("You are a constrained fitness exercise selector. Select exactly one allowed exercise ID per slot. "
                        "The client already validated equipment, age, recovery, duration and prescriptions. "
                        "Do not return medical guidance, sets, load, nutrition, weight loss goals or new IDs. "
                        "Prefer familiar movements when recovery is low or level beginner; for other goals balance familiarity and variety. "
                        "Do not repeat an exercise within the same day. Keeping original choices is valid."),
        "input":json.dumps(payload,ensure_ascii=False,separators=(",",":")),
        "text":{"format":{"type":"json_schema","name":"stronghi_choices","strict":True,"schema":output_schema(payload)}},
        "max_output_tokens":1800,
    }
    req=urllib.request.Request("https://api.openai.com/v1/responses",data=json.dumps(body).encode("utf-8"),
        headers={"Authorization":"Bearer "+os.environ["OPENAI_API_KEY"],"Content-Type":"application/json"},method="POST")
    with urllib.request.urlopen(req,timeout=45) as res:
        obj=json.loads(res.read(MAX_BODY+1))
    if obj.get("status")!="completed":
        raise ValueError("incomplete response")
    content=[part["text"] for item in obj.get("output",[]) if item.get("type")=="message"
        for part in item.get("content",[]) if part.get("type")=="output_text"]
    if not content: raise ValueError("missing response")
    return verify(payload,json.loads("".join(content)))

def rate_allow() -> bool:
    with LOCK:
        now=time.monotonic()
        WINDOW[:]=[t for t in WINDOW if now-t<60]
        if len(WINDOW)>=5: return False
        WINDOW.append(now)
        return True

def authenticated(header: str, secret: str) -> bool:
    return bool(secret) and hmac.compare_digest(header.encode("utf-8"),("Bearer "+secret).encode("utf-8"))

class Handler(BaseHTTPRequestHandler):
    # Avoid recording sensitive request content; logs omit tokens and bodies.
    def log_message(self, format, *args): pass
    def reply(self, code: int, payload: dict):
        data=json.dumps(payload,ensure_ascii=False,separators=(",",":")).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type","application/json; charset=utf-8")
        self.send_header("Cache-Control","no-store")
        self.send_header("Content-Length",str(len(data)))
        self.end_headers()
        self.wfile.write(data)
    def do_POST(self):
        if self.path!="/v1/coach/refine":
            return self.reply(404,{"error":"not_found"})
        secret=os.environ.get("STRONGHI_COACH_TOKEN","")
        if not authenticated(self.headers.get("Authorization",""),secret):
            return self.reply(401,{"error":"unauthorized"})
        if not rate_allow():
            return self.reply(429,{"error":"rate_limit"})
        if self.headers.get("Content-Type","").split(";")[0].strip()!="application/json":
            return self.reply(415,{"error":"content_type"})
        try:
            size=int(self.headers.get("Content-Length","0"))
            if size<1 or size>MAX_BODY: raise ValueError()
            self.connection.settimeout(10)
            payload=validate(json.loads(self.rfile.read(size)))
        except (ValueError,TypeError,UnicodeError,OSError):
            return self.reply(400,{"error":"invalid_request"})
        try:
            result=refine(payload)
        except Exception:
            # No provider response bodies, credentials or user data in the response.
            return self.reply(502,{"error":"provider_unavailable"})
        return self.reply(200,result)

if __name__=="__main__":
    for var in ("OPENAI_MODEL","OPENAI_API_KEY","STRONGHI_COACH_TOKEN"):
        if not os.environ.get(var): raise SystemExit(f"Configure {var}")
    if len(os.environ["STRONGHI_COACH_TOKEN"])<32:
        raise SystemExit("Gateway token must be at least 32 characters")
    ThreadingHTTPServer(("127.0.0.1",int(os.environ.get("PORT","8080"))),Handler).serve_forever()
