"""Run one private HTTPS gateway and an independent frpc client."""
import os
from pathlib import Path
import subprocess
import time
import tomllib
import urllib.request
import ssl
import socket
import json

root = Path(os.environ["LOCALAPPDATA"]) / "TempCoach"
frp = Path("C:/frp")
cfg = tomllib.loads((frp/"frpc.toml").read_text(encoding="utf-8-sig"))
tunnel = tomllib.loads((root/"coach.toml").read_text())
if (cfg["serverAddr"], cfg["serverPort"]) != (tunnel["serverAddr"], tunnel["serverPort"]):
    raise SystemExit("VPS changed. Check coach.toml before restarting.")
env = dict(os.environ, COACH_FRP_TOKEN=cfg["auth"]["token"])
args = ["-c", str(root/"coach.toml")]
subprocess.run([str(frp/"frpc.exe"), "verify", *args], env=env, check=True)
ctx = ssl.create_default_context(cafile=str(root/"server.pem"))
children = []
try:
    with socket.socket() as test:
        if test.connect_ex(("127.0.0.1", 8080)) != 0:
            model = Path.home() / "Desktop/Qwen4-5080/models/qwen2.5-1.5b-instruct-fp16.gguf"
            children.append(subprocess.Popen(["llama-server", "-m", str(model), "--alias", "local",
                "--ctx-size", "8192", "--host", "127.0.0.1", "--port", "8080",
                "-ngl", "0", "-t", "6", "--parallel", "1"]))
    for attempt in range(60):
        try:
            with urllib.request.urlopen("http://127.0.0.1:8080/v1/models", timeout=3) as reply:
                if "local" not in [item["id"] for item in json.load(reply)["data"]]:
                    raise SystemExit("Expected the local coach model on port 8080")
            break
        except OSError:
            if children and children[0].poll() is not None:
                raise SystemExit("llama-server stopped")
            time.sleep(1)
    else:
        raise SystemExit("Model not ready")
    print("Private phone code:", root/"phone-code.txt", flush=True)
    with socket.socket() as test:
        if test.connect_ex(("127.0.0.1", 17443)) == 0:
            raise SystemExit("Port 17443 is already in use. Run python remote/check.py to verify.")
    gateway = subprocess.Popen(["node", str(Path(__file__).with_name("gateway.mjs"))])
    children.append(gateway)
    for i in range(40):
        time.sleep(0.25)
        if gateway.poll() is not None:
            raise SystemExit("Gateway stopped. Check local port 17443")
        try:
            with socket.create_connection(("127.0.0.1",17443),timeout=2) as raw:
                with ctx.wrap_socket(raw, server_hostname=cfg["serverAddr"]):
                    break
        except ConnectionRefusedError:
            continue
    else:
        raise SystemExit("Gateway unavailable")
    client = subprocess.Popen([str(frp/"frpc.exe"), *args], env=env)
    children.append(client)
    print("Coach tunnel running. Press Ctrl+C to stop.", flush=True)
    while all(p.poll() is None for p in children):
        time.sleep(1)
except KeyboardInterrupt:
    pass
finally:
    for child in reversed(children):
        if child.poll() is None:
            child.terminate()
            child.wait(timeout=5)

