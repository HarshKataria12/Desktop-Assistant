
import asyncio

# Keep the last 8 exchanges
# 1 exchange = 1 user message + 1 AI reply
MAX_EXCHANGES = 8

# Temporary memory stored in RAM
conversation_history = []

# Protect conversation order during requests
conversation_lock = asyncio.Lock()


def get_history():
    """
    Return a copy of previous conversation messages.
    """
    return [
        message.copy()
        for message in conversation_history
    ]


def save_exchange(user_message: str, ai_reply: str):
    """
    Save both user and assistant messages.
    """

    conversation_history.append({
        "role": "user",
        "content": user_message
    })

    conversation_history.append({
        "role": "assistant",
        "content": ai_reply
    })

    # Limit memory to the latest 8 exchanges
    max_messages = MAX_EXCHANGES * 2

    if len(conversation_history) > max_messages:
        del conversation_history[:-max_messages]


def clear_history():
    """
    Delete the current conversation history.
    """
    conversation_history.clear()


def get_memory_stats():
    """
    Return information about current memory usage.
    """
    return {
        "total_messages": len(conversation_history),
        "total_exchanges": len(conversation_history) // 2,
        "max_exchanges": MAX_EXCHANGES
    }
