"""Prints new random values for QIBLIO_SECRET_KEY and QIBLIO_DATA_KEY.

Works before the server is configured (it does not load the app or read .env):

    docker compose run --rm server python -m qiblio_server.keys
    # or, without Docker:  python3 -m qiblio_server.keys
"""
from __future__ import annotations

import secrets

from cryptography.fernet import Fernet


def generate() -> dict[str, str]:
    return {
        "QIBLIO_SECRET_KEY": secrets.token_urlsafe(48),
        "QIBLIO_DATA_KEY": Fernet.generate_key().decode(),
    }


def main() -> None:
    for name, value in generate().items():
        print(f"{name}={value}")


if __name__ == "__main__":
    main()
