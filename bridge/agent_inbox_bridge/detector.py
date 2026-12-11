"""Auto-detection of installed AI coding agents (agy, hermes, opencode)."""

import os
import shutil
from typing import Dict, List, Optional, Set

SUPPORTED_AGENTS = ("agy", "hermes", "opencode")


def _resolve_cli(env_var: str, default_cmd: str) -> Optional[str]:
    override = os.environ.get(env_var)
    if override is not None:
        override = override.strip()
        if not override:
            return None
        expanded = os.path.expanduser(override)
        if os.path.isfile(expanded) and os.access(expanded, os.X_OK):
            return expanded
        return shutil.which(expanded)
    return shutil.which(default_cmd)


def parse_enabled_agents_override() -> Optional[Set[str]]:
    raw = os.environ.get("AGENT_INBOX_AGENTS", "").strip()
    if not raw:
        return None
    selected = {part.strip().lower() for part in raw.split(",") if part.strip()}
    return {a for a in selected if a in SUPPORTED_AGENTS}


def detect_agent(agent: str) -> Dict[str, object]:
    if agent == "agy":
        cli_path = _resolve_cli("AGY_BIN", "agy")
        db_path = os.path.expanduser(
            os.environ.get("AGY_SUMMARIES_DB", "~/.gemini/antigravity-cli/conversation_summaries.db")
        )
    elif agent == "hermes":
        cli_path = _resolve_cli("HERMES_BIN", "hermes")
        db_path = os.path.expanduser(os.environ.get("HERMES_STATE_DB", "~/.hermes/state.db"))
    elif agent == "opencode":
        cli_path = _resolve_cli("OPENCODE_BIN", "opencode")
        db_path = os.path.expanduser(
            os.environ.get("OPENCODE_DB", "~/.local/share/opencode/opencode.db")
        )
    else:
        raise ValueError(f"Unsupported agent: {agent}")

    db_exists = os.path.isfile(db_path)
    available = bool(cli_path or db_exists)
    override = parse_enabled_agents_override()
    enabled = (agent in override) if override is not None else available
    return {
        "name": agent,
        "available": available,
        "enabled": enabled,
        "cli_path": cli_path,
        "db_path": db_path,
        "db_exists": db_exists,
    }


def detect_agents() -> Dict[str, Dict[str, object]]:
    return {agent: detect_agent(agent) for agent in SUPPORTED_AGENTS}


def get_enabled_agents() -> List[str]:
    detected = detect_agents()
    return [agent for agent in SUPPORTED_AGENTS if detected[agent]["enabled"]]