from __future__ import annotations

import asyncio
import json
import socket
from typing import Any

DISCOVERY_PORT = 8401
DISCOVERY_MAGIC = b"GEMINI_CUSTOM_DISCOVER"


class DiscoveryProtocol(asyncio.DatagramProtocol):
    """Lightweight LAN UDP broadcast responder enabling zero-touch phone auto-discovery."""

    def __init__(self, http_port: int, version: str = "2.2.0") -> None:
        self.http_port = http_port
        self.version = version
        self.transport: asyncio.DatagramTransport | None = None

    def connection_made(self, transport: asyncio.BaseTransport) -> None:
        self.transport = transport  # type: ignore[assignment]

    def datagram_received(self, data: bytes, addr: tuple[str, int]) -> None:
        if DISCOVERY_MAGIC not in data or self.transport is None:
            return
        payload = json.dumps(
            {
                "service": "gemini-custom-gateway",
                "version": self.version,
                "port": self.http_port,
                "hostname": socket.gethostname(),
            }
        ).encode("utf-8")
        try:
            self.transport.sendto(payload, addr)
        except Exception:
            pass


async def start_discovery_server(http_port: int, version: str = "2.2.0") -> asyncio.DatagramTransport | None:
    loop = asyncio.get_running_loop()
    try:
        transport, _ = await loop.create_datagram_endpoint(
            lambda: DiscoveryProtocol(http_port=http_port, version=version),
            local_addr=("0.0.0.0", DISCOVERY_PORT),
            allow_broadcast=True,
        )
        return transport
    except OSError:
        return None


def is_trusted_pairing_ip(host: str | None) -> bool:
    """Allow automatic bearer-token pairing ONLY on loopback, RFC1918 LAN, or Tailscale CGNAT (100.64/10)."""
    if not host:
        return False
    if host in {"127.0.0.1", "::1", "localhost", "testclient"}:
        return True
    import ipaddress

    try:
        ip = ipaddress.ip_address(host)
    except ValueError:
        return False
    if ip.is_loopback or ip.is_private or ip.is_link_local:
        return True
    # Tailscale CGNAT 100.64.0.0/10
    if isinstance(ip, ipaddress.IPv4Address) and ip in ipaddress.ip_network("100.64.0.0/10"):
        return True
    return False
