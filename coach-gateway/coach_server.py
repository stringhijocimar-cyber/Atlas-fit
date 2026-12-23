"""STRONGHI personal-preview gateway. Deploy behind managed HTTPS; no client API keys."""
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
MAX_PROVIDER_BODY = 262144
MAX_OUTPUT_TOKENS = 1800
MAX_PER_MINUTE = 5
DEFAULT_DAILY_LIMIT = 20
ID = re.compile(r"[a-z][a-z0-9_]{0,39}\Z")
KEY = re.compile(r"d[0-5]i(?:[0-9]|1[0-8])\Z")
GROUPS = {"Peito", "Pernas", "Costas", "Posteriores", "Core", "Ombros", "Braços", "Cardio", "Equilíbrio", "Mobilidade"}
LOCK = threading.Lock()
WINDOW: list[float] = []
IN_FLIGHT = threading.BoundedSemaphore(2)

def daily_limit() -> int:
    value=int(os.environ.get("STRONGHI_DAILY_LIMIT", str(DEFAULT_DAILY_LIMIT)))
    if not 1 <= value <= 100: raise ValueError("invalid daily limit")
    return value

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

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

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
        "max_output_tokens":MAX_OUTPUT_TOKENS,
    }
    req=urllib.request.Request("https://api.openai.com/v1/responses",data=json.dumps(body).encode("utf-8"),
        headers={"Authorization":"Bearer "+os.environ["OPENAI_API_KEY"],"Content-Type":"application/json"},method="POST")
    with urllib.request.build_opener(NoRedirect()).open(req,timeout=45) as res:
        raw=res.read(MAX_PROVIDER_BODY+1)
        if len(raw)>MAX_PROVIDER_BODY: raise ValueError("response too large")
        obj=json.loads(raw)
    if obj.get("status")!="completed":
        raise ValueError("incomplete response")
    content=[part["text"] for item in obj.get("output",[]) if item.get("type")=="message"
        for part in item.get("content",[]) if part.get("type")=="output_text"]
    if not content: raise ValueError("missing response")
    return verify(payload,json.loads("".join(content)))

def rate_allow() -> bool:
    with LOCK:
        now=time.monotonic()
        WINDOW[:]=[t for t in WINDOW if now-t<86400]
        if len(WINDOW)>=daily_limit() or sum(now-t<60 for t in WINDOW)>=MAX_PER_MINUTE: return False
        WINDOW.append(now)
        return True

def authenticated(header: str, secret: str) -> bool:
    return bool(secret) and len(header)<=520 and hmac.compare_digest(header.encode("utf-8"),("Bearer "+secret).encode("utf-8"))

class Handler(BaseHTTPRequestHandler):
    def setup(self):
        self.request.settimeout(10)
        super().setup()
    # Avoid recording sensitive request content; logs omit tokens and bodies.
    def log_message(self, format, *args): pass
    def reply(self, code: int, payload: dict):
        data=json.dumps(payload,ensure_ascii=False,separators=(",",":")).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type","application/json; charset=utf-8")
        self.send_header("Cache-Control","no-store")
        self.send_header("X-Content-Type-Options","nosniff")
        self.send_header("Content-Length",str(len(data)))
        self.end_headers()
        self.wfile.write(data)
    def do_GET(self):
        if self.path == "/healthz":
            # Process liveness only: does not call the paid model or expose its credentials.
            return self.reply(200,{"status":"ok","service":"stronghi-coach","protocol":1})
        return self.reply(404,{"error":"not_found"})

    def do_POST(self):
        if self.path!="/v1/coach/refine":
            return self.reply(404,{"error":"not_found"})
        secret=os.environ.get("STRONGHI_COACH_TOKEN","")
        if not authenticated(self.headers.get("Authorization",""),secret):
            return self.reply(401,{"error":"unauthorized"})
        if self.headers.get("Content-Type","").split(";")[0].strip()!="application/json":
            return self.reply(415,{"error":"content_type"})
        try:
            if self.headers.get("Transfer-Encoding") or len(self.headers.get_all("Content-Length") or [])!=1: raise ValueError()
            size=int(self.headers.get("Content-Length","0"))
            if size<1 or size>MAX_BODY: raise ValueError()
            self.connection.settimeout(10)
            data=self.rfile.read(size)
            if len(data)!=size: raise ValueError()
            payload=validate(json.loads(data))
        except (ValueError,TypeError,UnicodeError,OSError):
            return self.reply(400,{"error":"invalid_request"})
        if not IN_FLIGHT.acquire(blocking=False):
            return self.reply(429,{"error":"busy"})
        try:
            if not rate_allow():
                return self.reply(429,{"error":"rate_limit"})
            try:
                result=refine(payload)
            except Exception:
                # No provider response bodies, credentials or user data in the response.
                return self.reply(502,{"error":"provider_unavailable"})
            return self.reply(200,result)
        finally:
            IN_FLIGHT.release()

if __name__=="__main__":
    for var in ("OPENAI_MODEL","OPENAI_API_KEY","STRONGHI_COACH_TOKEN"):
        if not os.environ.get(var): raise SystemExit(f"Configure {var}")
    secret=os.environ["STRONGHI_COACH_TOKEN"]
    if not 32 <= len(secret) <= 512 or not secret.isascii() or any(c.isspace() for c in secret):
        raise SystemExit("Gateway token must be 32–512 non-whitespace ASCII characters")
    daily_limit()
    # Hosted service explicitly binds 0.0.0.0 behind platform TLS. Local default remains loopback.
    host=os.environ.get("STRONGHI_BIND_HOST","127.0.0.1")
    if host not in {"127.0.0.1","0.0.0.0"}: raise SystemExit("Invalid bind host")
    ThreadingHTTPServer((host,int(os.environ.get("PORT","8080"))),Handler).serve_forever()
