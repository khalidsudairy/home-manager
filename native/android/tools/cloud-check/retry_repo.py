# Local read-through cache for Maven repos that retries transient 404s/5xx from the egress proxy.
import os, sys, time, ssl, urllib.request, urllib.error, threading
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler

UPSTREAMS = {"central": "https://repo1.maven.org/maven2/", "plugins": "https://plugins.gradle.org/m2/"}
CACHE = sys.argv[2]
ctx = ssl.create_default_context(cafile="/root/.ccr/ca-bundle.crt")
opener = urllib.request.build_opener(urllib.request.ProxyHandler(), urllib.request.HTTPSHandler(context=ctx))

def fetch(url, attempts=14):
    last = 404
    for i in range(attempts):
        try:
            with opener.open(urllib.request.Request(url, headers={"User-Agent": "gradle-cache"}), timeout=60) as r:
                return 200, r.read()
        except urllib.error.HTTPError as e:
            last = e.code
            if e.code not in (403, 404, 429, 500, 502, 503, 504):
                return e.code, b""
        except Exception:
            last = 502
        time.sleep(0.6)
    return last, b""

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def handle_req(self, body):
        parts = self.path.lstrip("/").split("/", 1)
        if len(parts) < 2 or parts[0] not in UPSTREAMS:
            self.send_response(404); self.end_headers(); return
        local = os.path.join(CACHE, parts[0], parts[1].split("?")[0])
        if os.path.isfile(local):
            data = open(local, "rb").read(); code = 200
        else:
            code, data = fetch(UPSTREAMS[parts[0]] + parts[1])
            if code == 200:
                os.makedirs(os.path.dirname(local), exist_ok=True)
                open(local, "wb").write(data)
        self.send_response(code)
        self.send_header("Content-Length", str(len(data) if code == 200 else 0))
        self.end_headers()
        if body and code == 200: self.wfile.write(data)
    def do_GET(self): self.handle_req(True)
    def do_HEAD(self): self.handle_req(False)

ThreadingHTTPServer(("127.0.0.1", int(sys.argv[1])), H).serve_forever()
