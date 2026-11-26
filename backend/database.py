
import sqlite3
from pathlib import Path
import uuid
from contextlib import contextmanager

# ----------------------------------------
# Database configuration
# ----------------------------------------

# Find the backend directory automatically
BASE_DIR = Path(__file__).resolve().parent

# Store the database in backend/data/
DATA_DIR = BASE_DIR / "data"

# SQLite database file
DB_PATH = DATA_DIR / "zlipper_memory.db"


# ----------------------------------------
# Initialize database
# ----------------------------------------

def initialize_database():
    """
    Create the local SQLite database
    and required tables if missing.
    """

    # Create the data folder if necessary
    DATA_DIR.mkdir(
        parents=True,
        exist_ok=True
    )

    # Connect to the SQLite database
    # The file is created automatically
    # if it does not already exist.
    connection = sqlite3.connect(
        DB_PATH,
        timeout=5.0
    )

    try:
        # Enable foreign key relationships
        connection.execute(
            "PRAGMA foreign_keys = ON"
        )

        # Improve support for concurrent
        # readers and writers
        connection.execute(
            "PRAGMA journal_mode = WAL"
        )

        # Create conversations table
        connection.execute("""
            CREATE TABLE IF NOT EXISTS conversations (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL DEFAULT 'New Chat',
                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
        """)

        # Create messages table
        connection.execute("""
            CREATE TABLE IF NOT EXISTS messages (
                id INTEGER PRIMARY KEY,
                conversation_id TEXT NOT NULL,
                role TEXT NOT NULL
                    CHECK(role IN ('user', 'assistant')),
                content TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,

                FOREIGN KEY (conversation_id)
                REFERENCES conversations(id)
                ON DELETE CASCADE
            )
        """)

        # Speed up conversation message lookups
        connection.execute("""
            CREATE INDEX IF NOT EXISTS
            idx_messages_conversation
            ON messages (conversation_id, id)
        """)

        # Save changes
        connection.commit()

        print("SQLite database initialized successfully!")
        print(f"Database location: {DB_PATH}")

    finally:
        # Always close the connection
        connection.close()


# ----------------------------------------
# Run database initialization
# ----------------------------------------
@contextmanager
def get_connection():
    """Provide a transactional SQLite connection with foreign keys enabled."""
    conn = sqlite3.connect(DB_PATH, timeout=5.0)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    try:
        yield conn
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def create_conversation(title: str = "New Chat", conversation_id: str | None = None) -> str:
    """Create a new conversation row and return its ID."""
    conv_id = conversation_id or str(uuid.uuid4())
    with get_connection() as conn:
        conn.execute(
            """
            INSERT OR IGNORE INTO conversations (id, title)
            VALUES (?, ?)
            """,
            (conv_id, title),
        )
    return conv_id


def save_message(conversation_id: str, role: str, content: str) -> int:
    """Save a message and update the parent conversation's timestamp."""
    with get_connection() as conn:
        # Ensure the conversation exists so foreign key constraint never fails
        conn.execute(
            """
            INSERT OR IGNORE INTO conversations (id, title)
            VALUES (?, ?)
            """,
            (conversation_id, content[:40].strip() or "New Chat"),
        )
        cursor = conn.execute(
            """
            INSERT INTO messages (conversation_id, role, content)
            VALUES (?, ?, ?)
            """,
            (conversation_id, role, content),
        )
        conn.execute(
            """
            UPDATE conversations
            SET updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """,
            (conversation_id,),
        )
        return cursor.lastrowid


def get_conversation_history(conversation_id: str, limit: int = 16) -> list[dict]:
    """Fetch the latest messages for a conversation in chronological order."""
    with get_connection() as conn:
        rows = conn.execute(
            """
            SELECT role, content, created_at
            FROM (
                SELECT id, role, content, created_at
                FROM messages
                WHERE conversation_id = ?
                ORDER BY id DESC
                LIMIT ?
            )
            ORDER BY id ASC
            """,
            (conversation_id, limit),
        ).fetchall()
    return [dict(row) for row in rows]


def list_conversations() -> list[dict]:
    """Return all saved conversations ordered by most recently updated."""
    with get_connection() as conn:
        rows = conn.execute(
            """
            SELECT id, title, created_at, updated_at
            FROM conversations
            ORDER BY updated_at DESC
            """
        ).fetchall()
    return [dict(row) for row in rows]

def delete_conversation(conversation_id: str) -> None:
    """Delete a conversation and all its messages (via ON DELETE CASCADE)."""
    with get_connection() as conn:
        conn.execute(
            "DELETE FROM conversations WHERE id = ?",
            (conversation_id,),
        )


def clear_all_conversations() -> None:
    """Delete all conversations and messages from the database."""
    with get_connection() as conn:
        conn.execute("DELETE FROM conversations")
if __name__ == "__main__":
    initialize_database()
