"""Generate private local settings. Never put FRP credentials or server keys in the APK."""
from pathlib import Path
import base64
import datetime as dt
import ipaddress
import os
import secrets
import tomllib

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from cryptography.x509.oid import NameOID

root = Path(os.environ["LOCALAPPDATA"]) / "TempCoach"
root.mkdir(exist_ok=True)
original = Path("C:/frp/frpc.toml").read_text(encoding="utf-8-sig")
config = tomllib.loads(original)
address = ipaddress.ip_address(config["serverAddr"])
port = 17443
assert config["auth"]["method"] == "token" and config["auth"]["token"]
# Read the FRP token from the original client file only at startup.
(root / "coach.toml").write_text(f'''serverAddr = "{address}"
serverPort = {int(config["serverPort"])}
auth.method = "token"
auth.token = "{{{{ .Envs.COACH_FRP_TOKEN }}}}"
transport.tls.enable = true
loginFailExit = false

[[proxies]]
name = "temp-coach-https"
type = "tcp"
localIP = "127.0.0.1"
localPort = {port}
remotePort = {port}
''', encoding="utf-8")

key_path = root / "server.key"
cert_path = root / "server.pem"
if not key_path.exists() and not cert_path.exists():
    key = ec.generate_private_key(ec.SECP256R1())
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, str(address))])
    now = dt.datetime.now(dt.timezone.utc)
    cert = (x509.CertificateBuilder().subject_name(name).issuer_name(name)
            .public_key(key.public_key()).serial_number(x509.random_serial_number())
            .not_valid_before(now - dt.timedelta(days=1)).not_valid_after(now + dt.timedelta(days=365))
            .add_extension(x509.SubjectAlternativeName([x509.IPAddress(address)]), critical=False)
            .add_extension(x509.BasicConstraints(ca=False, path_length=None), critical=True)
            .add_extension(x509.ExtendedKeyUsage([x509.oid.ExtendedKeyUsageOID.SERVER_AUTH]), critical=False)
            .sign(key, hashes.SHA256()))
    key_path.write_bytes(key.private_bytes(serialization.Encoding.PEM,
                         serialization.PrivateFormat.PKCS8, serialization.NoEncryption()))
    cert_path.write_bytes(cert.public_bytes(serialization.Encoding.PEM))

cert = x509.load_pem_x509_certificate(cert_path.read_bytes())
if address not in cert.extensions.get_extension_for_class(x509.SubjectAlternativeName).value.get_values_for_type(x509.IPAddress):
    raise ValueError("Certificate was generated for another address")
access = root / "phone-code.txt"
if not access.exists():
    alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    access.write_text("-".join("".join(secrets.choice(alphabet) for _ in range(5))
                               for _ in range(4)), encoding="ascii")

props = Path(__file__).resolve().parents[1] / "local.properties"
old = props.read_text(encoding="utf-8-sig") if props.exists() else ""
lines = [line for line in old.splitlines() if not line.startswith(("AI_URL=", "AI_CERT="))]
lines.extend([f"AI_URL=https://{address}:{port}/v1/",
              "AI_CERT=" + base64.b64encode(cert.public_bytes(serialization.Encoding.DER)).decode()])
props.write_text("\n".join(lines)+"\n", encoding="utf-8")
print("Remote address:", lines[-2], "Certificate expires:", cert.not_valid_after_utc.date())

