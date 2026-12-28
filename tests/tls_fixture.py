from http.server import HTTPServer, BaseHTTPRequestHandler
import json, ssl, sys
class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args): pass
    retries=0
    def send(self, data, status=200, headers=None):
        b=json.dumps(data).encode()
        self.send_response(status);self.send_header("Content-Type","application/json");self.send_header("Content-Length",str(len(b)))
        for k,v in (headers or {}).items():self.send_header(k,v)
        self.end_headers();self.wfile.write(b)
    def authorized(self):
        if self.headers.get("Authorization") != "Bearer fixture-only": self.send({},401);return False
        return True
    def do_GET(self):
        if not self.authorized():return
        if self.path=="/v1/models":self.send({"data":[{"id":"fixture-model","supported_parameters":["reasoning_effort"]},{"id":"text-embedding-3-large"}]})
        else:self.send({},404)
    def do_POST(self):
        if not self.authorized():return
        body=json.loads(self.rfile.read(int(self.headers["Content-Length"])))
        if self.path=="/v1/chat/completions" and body.get("model")=="fixture-model" and body.get("messages",[])[1]["content"]=="prompt":self.send({"choices":[{"message":{"content":"{\"action\":\"done\"}"}}]})
        elif self.path=="/v1/chat/completions" and body.get("model")=="fixture-model" and body.get("messages",[])[1]["content"]=="Return OK.":self.send({"choices":[{"message":{"content":"OK"}}]})
        elif body.get("model")=="retry-fixture":
            Handler.retries+=1
            if Handler.retries==1:self.send({"error":{"message":"Slow down"}},429,{"Retry-After":"3"})
            elif Handler.retries==2:self.send({"error":{"message":"Busy"}},503)
            else:self.send({"choices":[{"message":{"content":json.dumps({"action":"done","message":"conectado"})}}]})
        elif body.get("model")=="no-retry-fixture":self.send({"error":{"message":"Too big"}},429,{"X-Should-Retry":"false"})
        elif body.get("model")=="memory-fixture":
            prompt=body["messages"][1]["content"]
            message="Ana" if "Qual é meu nome?" in prompt and "Meu nome é Ana" in prompt else "Olá, Ana."
            self.send({"choices":[{"message":{"content":json.dumps({"action":"done","message":message})}}]})
        elif body.get("model")=="missing-model":self.send({"error":{"message":"Unknown model"}},404)
        else:self.send({},400)
http=HTTPServer(("127.0.0.1",9443),Handler)
ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
ctx.load_cert_chain(sys.argv[1],sys.argv[2]);http.socket=ctx.wrap_socket(http.socket,server_side=True);http.serve_forever()
