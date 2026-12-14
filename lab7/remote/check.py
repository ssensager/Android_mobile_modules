"""Check the real external endpoint without displaying credentials or workout data."""
from pathlib import Path
import http.client
import json
import os
import ssl
import tomllib

root = Path(os.environ["LOCALAPPDATA"]) / "TempCoach"
config = tomllib.loads((root / "coach.toml").read_text())
address = config["serverAddr"]
port = config["proxies"][0]["remotePort"]
tls = ssl.create_default_context(cafile=str(root / "server.pem"))


def request(key):
    client = http.client.HTTPSConnection(address, port, context=tls, timeout=15)
    try:
        body = {"messages": [{"role": "user", "content": "Reply only OK"}]}
        client.request("POST", "/v1/chat/completions", json.dumps(body),
                       {"Content-Type": "application/json", "Authorization": "Bearer " + key})
        response = client.getresponse()
        return response.status, response.read()
    finally:
        client.close()


try:
    if request("invalid")[0] != 401:
        raise SystemExit("Expected 401 for a wrong access code. Check gateway configuration.")
    status, content = request((root / "phone-code.txt").read_text().strip().replace("-", ""))
    if status != 200 or not json.loads(content)["choices"][0]["message"]["content"].strip():
        raise SystemExit(f"Model unavailable: HTTP {status}")
    print(f"OK: https://{address}:{port} -> FRP -> llama.cpp")
except TimeoutError:
    raise SystemExit("Timeout. Check frps, frpc and TCP 17443 on the VPS.")

