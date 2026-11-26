import asyncio
import logging
import httpx

# ----------------------------------------
# Configuration
# ----------------------------------------

OLLAMA_BASE_URL = "http://127.0.0.1:11434"
OLLAMA_CHAT_URL = f"{OLLAMA_BASE_URL}/api/chat"

MODEL_NAME = "qwen2.5:3b"

REQUEST_TIMEOUT = 120.0
MAX_RETRIES = 1


SYSTEM_PROMPT = (
    "You are Zlipper AI, a helpful offline "
    "desktop assistant running locally on macOS. "
    "Use previous messages to understand context. "
    "Answer clearly, accurately, and concisely. "
    "Do not claim to access files or control the "
    "computer unless those tools are available."
)


# ----------------------------------------
# Logging
# ----------------------------------------

logger = logging.getLogger(__name__)


# ----------------------------------------
# Custom AI errors
# ----------------------------------------

class AIServiceError(Exception):

    def __init__(
        self,
        message: str,
        status_code: int = 502
    ):
        super().__init__(message)
        self.status_code = status_code


# ----------------------------------------
# Check Ollama availability
# ----------------------------------------

async def check_ai_status() -> dict:
    """
    Check if Ollama is running and if the
    selected AI model is installed.
    """

    try:
        async with httpx.AsyncClient(
            timeout=5.0
        ) as client:

            response = await client.get(
                f"{OLLAMA_BASE_URL}/api/tags"
            )

            response.raise_for_status()

        data = response.json()
        models = data.get("models", [])

        if not isinstance(models, list):
            raise ValueError("Invalid model list")

        installed_models = [
            model["name"]
            for model in models
            if isinstance(model, dict)
            and isinstance(model.get("name"), str)
        ]

        model_available = MODEL_NAME in installed_models

        return {
            "status": (
                "ready" if model_available
                else "model_missing"
            ),
            "ollama_connected": True,
            "model": MODEL_NAME,
            "model_available": model_available
        }

    except (
        httpx.RequestError,
        httpx.HTTPStatusError,
        ValueError
    ) as error:

        logger.warning(
            "AI status check failed: %s",
            error
        )

        return {
            "status": "offline",
            "ollama_connected": False,
            "model": MODEL_NAME,
            "model_available": False
        }


# ----------------------------------------
# Generate AI response
# ----------------------------------------

async def generate_reply(
    message: str,
    history: list[dict[str, str]]
) -> str:

    messages = [
        {
            "role": "system",
            "content": SYSTEM_PROMPT
        }
    ]

    messages.extend(history)

    messages.append({
        "role": "user",
        "content": message
    })

    payload = {
        "model": MODEL_NAME,
        "messages": messages,
        "stream": False,
        "options": {
            "num_ctx": 2048,
            "num_predict": 256
        }
    }

    # One initial attempt + one retry for
    # a failed connection.
    for attempt in range(MAX_RETRIES + 1):

        try:
            async with httpx.AsyncClient(
                timeout=REQUEST_TIMEOUT
            ) as client:

                response = await client.post(
                    OLLAMA_CHAT_URL,
                    json=payload
                )

                response.raise_for_status()

            result = response.json()

            reply = result["message"]["content"]

            if not isinstance(reply, str):
                raise ValueError("Invalid reply type")

            if not reply.strip():
                raise ValueError("Empty AI response")

            return reply.strip()

        except httpx.ConnectError as error:

            logger.warning(
                "Ollama connection failed, attempt %s: %s",
                attempt + 1,
                error
            )

            if attempt < MAX_RETRIES:
                await asyncio.sleep(1)
                continue

            raise AIServiceError(
                "Cannot connect to Ollama. "
                "Please make sure Ollama is running.",
                status_code=503
            ) from error

        except httpx.TimeoutException as error:

            logger.warning(
                "AI request timed out: %s",
                error
            )

            raise AIServiceError(
                "The AI model took too long to respond. "
                "Please try again.",
                status_code=504
            ) from error

        except httpx.HTTPStatusError as error:

            status = error.response.status_code

            logger.error(
                "Ollama HTTP %s: %s",
                status,
                error.response.text[:500]
            )

            if status == 404:
                raise AIServiceError(
                    "The selected AI model was not found. "
                    "Check your installed Ollama models.",
                    status_code=503
                ) from error

            raise AIServiceError(
                "Ollama could not process the request "
                f"(HTTP {status}).",
                status_code=502
            ) from error

        except (
            httpx.RequestError,
            KeyError,
            TypeError,
            ValueError
        ) as error:

            logger.exception(
                "AI request or response error"
            )

            raise AIServiceError(
                "Unable to get a valid AI response.",
                status_code=502
            ) from error

    raise AIServiceError(
        "AI request failed.",
        status_code=503
    )
