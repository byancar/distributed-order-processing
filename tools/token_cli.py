"""Initialize the local signing key or issue a short-lived HTTP bearer token.

The filename must not shadow a Python standard-library module (such as token):
the tools directory is first on sys.path when this file runs.
"""
import argparse
import base64
import hashlib
import hmac
import json
import os
from pathlib import Path
import secrets
import tempfile
import time

ISSUER = "https://distributed-order-processing.local"
AUDIENCE = "distributed-order-processing"


def initialize(key_file: Path, shared: bool = False) -> None:
    key_file.parent.mkdir(parents=True, exist_ok=True)
    if key_file.exists():
        read_key(key_file)
        return
    # Link a complete random key into place without replacing an existing key.
    with tempfile.NamedTemporaryFile(dir=key_file.parent, delete=False) as temporary:
        candidate = Path(temporary.name)
        temporary.write(secrets.token_hex(32).encode("ascii"))
    try:
        if shared:
            candidate.chmod(0o444)
        try:
            os.link(candidate, key_file)
        except FileExistsError:
            pass
    finally:
        candidate.unlink()
    read_key(key_file)


def read_key(key_file: Path) -> bytes:
    key = key_file.read_text(encoding="utf8").strip().encode("utf8")
    if len(key) < 32:
        raise ValueError("JWT signing key must contain at least 32 bytes")
    return key


def encode_json(value: dict) -> bytes:
    return base64.urlsafe_b64encode(json.dumps(value, separators=(",", ":")).encode("utf8")).rstrip(b"=")


def issue(key: bytes, subject: str, lifetime: int) -> str:
    if not subject.strip() or lifetime <= 0:
        raise ValueError("JWT subject and positive lifetime are required")
    now = int(time.time())
    header = encode_json({"alg": "HS256", "typ": "JWT"})
    claims = encode_json({"iss": ISSUER, "sub": subject, "aud": [AUDIENCE], "iat": now, "exp": now + lifetime})
    message = header + b"." + claims
    signature = base64.urlsafe_b64encode(hmac.new(key, message, hashlib.sha256).digest()).rstrip(b"=")
    return (message + b"." + signature).decode("ascii")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["init", "issue"])
    parser.add_argument("--key-file", type=Path, default=Path(os.environ.get("JWT_SECRET_FILE", "/run/auth/jwt-secret")))
    parser.add_argument("--shared", action="store_true", help="Allow read-only use by containers with other UIDs")
    args = parser.parse_args()
    if args.action == "init":
        initialize(args.key_file, args.shared)
    else:
        print(issue(read_key(args.key_file), os.environ.get("TOKEN_SUBJECT", "developer"),
                    int(os.environ.get("TOKEN_TTL_SECONDS", "3600"))))
