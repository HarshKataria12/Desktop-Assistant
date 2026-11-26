import asyncio
from contextlib import asynccontextmanager
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

from ai_service import (
    generate_reply,
    check_ai_status,
    AIServiceError
)

from database import (
    initialize_database,
    create_conversation,
    save_message,
    get_conversation_history,
    list_conversations,
    delete_conversation,
    clear_all_conversations
)

DEFAULT_CONVERSATION_ID = "default-session"
conversation_lock = asyncio.Lock()


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Ensure SQLite tables exist whenever the server starts
    initialize_database()
    yield


app = FastAPI(
    title="Zlipper AI Backend",
    description="Local AI backend with SQLite persistent memory",
    version="0.6.0",
    lifespan=lifespan
)


# ----------------------------------------
# Pydantic Models
# ----------------------------------------

class ChatRequest(BaseModel):
    message: str = Field(..., min_length=1, max_length=1000)
    conversation_id: str | None = None


class ChatResponse(BaseModel):
    reply: str
    status: str
    conversation_id: str


class CreateConversationRequest(BaseModel):
    title: str = Field(default="New Chat", max_length=100)


# ----------------------------------------
# Health & Status Endpoints
# ----------------------------------------

@app.get("/")
def root():
    return {"message": "Hello, FastAPI!"}


@app.get("/health")
async def health_check():
    return {
        "status": "healthy",
        "service": "Zlipper AI Backend",
        "version": "0.6.0"
    }


@app.get("/ai/status")
async def ai_status():
    return await check_ai_status()


# ----------------------------------------
# Chat Endpoint (Persistent SQLite Memory)
# ----------------------------------------

@app.post("/chat", response_model=ChatResponse)
async def chat(request: ChatRequest):
    conv_id = request.conversation_id or DEFAULT_CONVERSATION_ID

    async with conversation_lock:
        # Load last 16 messages from SQLite and strip created_at for Ollama
        raw_history = get_conversation_history(conv_id, limit=16)
        history = [
            {"role": msg["role"], "content": msg["content"]}
            for msg in raw_history
        ]

        try:
            reply = await generate_reply(
                message=request.message,
                history=history
            )

            # Save both user prompt and AI reply permanently to SQLite
            save_message(conv_id, "user", request.message)
            save_message(conv_id, "assistant", reply)

            return ChatResponse(
                reply=reply,
                status="success",
                conversation_id=conv_id
            )

        except AIServiceError as error:
            raise HTTPException(
                status_code=error.status_code,
                detail=str(error)
            ) from error


# ----------------------------------------
# Conversation Session Endpoints (Tasks 3 & 4)
# ----------------------------------------

@app.get("/conversations")
async def get_all_conversations():
    return {
        "status": "success",
        "conversations": list_conversations()
    }


@app.post("/conversations")
async def start_new_conversation(request: CreateConversationRequest):
    conv_id = create_conversation(title=request.title)
    return {
        "status": "success",
        "conversation_id": conv_id,
        "title": request.title
    }


@app.get("/conversations/{conversation_id}/messages")
async def get_messages_for_conversation(conversation_id: str, limit: int = 50):
    messages = get_conversation_history(conversation_id, limit=limit)
    return {
        "status": "success",
        "conversation_id": conversation_id,
        "messages": messages
    }


@app.delete("/conversations/{conversation_id}")
async def remove_conversation(conversation_id: str):
    delete_conversation(conversation_id)
    return {
        "status": "success",
        "message": f"Conversation {conversation_id} deleted."
    }


# ----------------------------------------
# Backward-Compatible Memory Endpoints
# ----------------------------------------

@app.get("/memory")
async def memory_status(conversation_id: str = DEFAULT_CONVERSATION_ID):
    history = get_conversation_history(conversation_id, limit=100)
    return {
        "status": "success",
        "conversation_id": conversation_id,
        "total_messages": len(history),
        "total_exchanges": len(history) // 2
    }


@app.post("/memory/clear")
async def reset_memory(conversation_id: str | None = None):
    async with conversation_lock:
        if conversation_id:
            delete_conversation(conversation_id)
        else:
            clear_all_conversations()

        return {
            "status": "success",
            "message": "Conversation memory cleared."
        }