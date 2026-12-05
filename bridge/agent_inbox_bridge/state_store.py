import os
import json
import sqlite3
import secrets
import time
from datetime import datetime, timezone
from pathlib import Path
import jwt
from .models import ThreadStatePatch

def default_state_db_path() -> str:
    env_path = os.environ.get("AGENT_INBOX_STATE_DB")
    if env_path:
        return os.path.expanduser(env_path)
    legacy_path = Path(__file__).resolve().parent.parent / "bridge_state.db"
    if legacy_path.exists():
        return str(legacy_path)
    return str(Path.home() / ".local" / "share" / "agent-inbox" / "bridge_state.db")

class StateStore:
    def __init__(self, db_path: str = None):
        if db_path is None:
            db_path = default_state_db_path()
        self.db_path = db_path
        os.makedirs(os.path.dirname(db_path), exist_ok=True)
        with sqlite3.connect(self.db_path) as conn:
            conn.execute('''
                CREATE TABLE IF NOT EXISTS config (
                    key TEXT PRIMARY KEY,
                    value TEXT NOT NULL
                )
            ''')
            conn.execute('''
                CREATE TABLE IF NOT EXISTS pair_tokens (
                    token TEXT PRIMARY KEY,
                    expires_at REAL NOT NULL,
                    used INTEGER NOT NULL DEFAULT 0
                )
            ''')
            conn.execute('''
                CREATE TABLE IF NOT EXISTS thread_states (
                    thread_id TEXT PRIMARY KEY,
                    unread INTEGER,
                    starred INTEGER,
                    archived INTEGER,
                    labels_json TEXT,
                    updated_at REAL
                )
            ''')
            # Ensure jwt_secret exists
            cursor = conn.execute("SELECT value FROM config WHERE key = 'jwt_secret'")
            if not cursor.fetchone():
                secret = secrets.token_urlsafe(48)
                conn.execute("INSERT INTO config (key, value) VALUES ('jwt_secret', ?)", (secret,))

    def create_pair_token(self) -> tuple[str, str]:
        token = secrets.token_urlsafe(32)
        expires_ts = time.time() + 300
        expires_iso = datetime.fromtimestamp(expires_ts, tz=timezone.utc).isoformat()
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "INSERT INTO pair_tokens (token, expires_at) VALUES (?, ?)",
                (token, expires_ts)
            )
        return (token, expires_iso)

    def consume_pair_token(self, token: str) -> bool:
        with sqlite3.connect(self.db_path) as conn:
            cursor = conn.execute(
                "UPDATE pair_tokens SET used=1 WHERE token=? AND used=0 AND expires_at > ?",
                (token, time.time())
            )
            return cursor.rowcount == 1

    def generate_jwt(self, sub: str = "mobile", device_name: str = "Android") -> tuple[str, str]:
        secret = self._get_config_value("jwt_secret")
        exp = int(time.time()) + 365 * 24 * 3600
        payload = {
            "sub": sub,
            "device": device_name,
            "exp": exp
        }
        token = jwt.encode(payload, secret, algorithm="HS256")
        expires_at = datetime.fromtimestamp(exp, tz=timezone.utc).isoformat()
        return (token, expires_at)

    def validate_jwt(self, token: str) -> dict:
        secret = self._get_config_value("jwt_secret")
        try:
            return jwt.decode(token, secret, algorithms=["HS256"])
        except Exception:
            return None

    def _get_config_value(self, key: str) -> str:
        with sqlite3.connect(self.db_path) as conn:
            cursor = conn.execute("SELECT value FROM config WHERE key = ?", (key,))
            result = cursor.fetchone()
            return result[0] if result else None

    def get_thread_state(self, thread_id: str) -> dict:
        with sqlite3.connect(self.db_path) as conn:
            cursor = conn.execute(
                "SELECT unread, starred, archived, labels_json, updated_at FROM thread_states WHERE thread_id = ?",
                (thread_id,)
            )
            row = cursor.fetchone()
            if row:
                unread, starred, archived, labels_json, updated_at = row
                return {
                    "unread": bool(unread) if unread is not None else None,
                    "starred": bool(starred) if starred is not None else None,
                    "archived": bool(archived) if archived is not None else None,
                    "labels": json.loads(labels_json) if labels_json else None,
                    "updated_at": updated_at
                }
            return None

    def get_all_thread_states(self) -> dict[str, dict]:
        with sqlite3.connect(self.db_path) as conn:
            cursor = conn.execute(
                "SELECT thread_id, unread, starred, archived, labels_json, updated_at FROM thread_states"
            )
            result = {}
            for row in cursor.fetchall():
                thread_id, unread, starred, archived, labels_json, updated_at = row
                result[thread_id] = {
                    "unread": bool(unread) if unread is not None else None,
                    "starred": bool(starred) if starred is not None else None,
                    "archived": bool(archived) if archived is not None else None,
                    "labels": json.loads(labels_json) if labels_json else None,
                    "updated_at": updated_at
                }
            return result

    def update_thread_state(self, thread_id: str, patch: ThreadStatePatch) -> dict:
        with sqlite3.connect(self.db_path) as conn:
            cursor = conn.execute(
                "SELECT unread, starred, archived, labels_json, updated_at FROM thread_states WHERE thread_id = ?",
                (thread_id,)
            )
            row = cursor.fetchone()
            existing = {}
            if row:
                unread, starred, archived, labels_json, updated_at = row
                existing = {
                    "unread": bool(unread) if unread is not None else None,
                    "starred": bool(starred) if starred is not None else None,
                    "archived": bool(archived) if archived is not None else None,
                    "labels": json.loads(labels_json) if labels_json else None,
                    "updated_at": updated_at
                }

            # Merge patch values
            new_unread = patch.unread if patch.unread is not None else existing.get("unread")
            new_starred = patch.starred if patch.starred is not None else existing.get("starred")
            new_archived = patch.archived if patch.archived is not None else existing.get("archived")
            new_labels = patch.labels if patch.labels is not None else existing.get("labels")
            new_updated_at = time.time()

            conn.execute(
                """
                INSERT OR REPLACE INTO thread_states 
                (thread_id, unread, starred, archived, labels_json, updated_at) 
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (thread_id, new_unread, new_starred, new_archived, json.dumps(new_labels), new_updated_at)
            )
            return {
                "unread": new_unread,
                "starred": new_starred,
                "archived": new_archived,
                "labels": new_labels,
                "updated_at": new_updated_at
            }

    def get_preferences(self) -> dict | None:
        raw = self._get_config_value("user_preferences_json")
        if not raw:
            return None
        try:
            data = json.loads(raw)
            return data if isinstance(data, dict) else None
        except Exception:
            return None

    def save_preferences(self, prefs: dict) -> dict:
        payload = dict(prefs)
        payload["updated_at"] = time.time()
        encoded = json.dumps(payload, ensure_ascii=False)
        with sqlite3.connect(self.db_path) as conn:
            conn.execute(
                "INSERT OR REPLACE INTO config (key, value) VALUES ('user_preferences_json', ?)",
                (encoded,),
            )
        return payload