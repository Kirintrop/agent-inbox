"""Backward-compatible shim for agent_inbox_bridge.main (used by uvicorn main:app)."""

from agent_inbox_bridge.main import *  # noqa: F401
from agent_inbox_bridge.main import app  # noqa: F401
