
package com.zliperai;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

import com.fasterxml.jackson.databind.ObjectMapper;



import java.util.Collections;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

public class BackendClient {

    // Local Python FastAPI endpoint
    private static final String BASE_URL = "http://127.0.0.1:8000";
    private static final String CHAT_URL = BASE_URL + "/chat";
    private static final String CONVERSATIONS_URL = BASE_URL + "/conversations";
    

    private final HttpClient client =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private final ObjectMapper mapper =
        new ObjectMapper();

    private <T> T wrapException(Throwable error) {
        Throwable cause = unwrap(error);

        if (cause instanceof BackendException be) {
            throw new CompletionException(be);
        }

        if (cause instanceof HttpTimeoutException) {
            throw new CompletionException(
                new BackendException(
                    "Request timed out. Please try again.",
                    cause
                )
            );
        }

        if (cause instanceof ConnectException) {
            throw new CompletionException(
                new BackendException(
                    "Python backend is offline. Start FastAPI.",
                    cause
                )
            );
        }

        throw new CompletionException(
            new BackendException(
                "Cannot communicate with the backend.",
                cause
            )
        );
    }

    // JSON models
public record ChatRequest(
    String message,
    @JsonProperty("conversation_id") String conversationId
) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatResponse(
    String reply,
    String status,
    @JsonProperty("conversation_id") String conversationId
) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record SavedMessage(
    String role,
    String content,
    @JsonProperty("created_at") String createdAt
) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record HistoryResponse(
    String status,
    @JsonProperty("conversation_id") String conversationId,
    List<SavedMessage> messages
) {}

public record CreateConversationRequest(String title) {}

@JsonIgnoreProperties(ignoreUnknown = true)
public record CreateConversationResponse(
    String status,
    @JsonProperty("conversation_id") String conversationId,
    String title
) {}

    // Custom error with a safe message for JavaFX
    public static class BackendException
            extends RuntimeException {

        public BackendException(String message) {
            super(message);
        }

        public BackendException(
                String message,
                Throwable cause
        ) {
            super(message, cause);
        }
    }

    // Send a message without blocking JavaFX
    public CompletableFuture<ChatResponse> sendMessage(
            String message,
            String conversationId
    ) {

        // 1. Validate input
        if (message == null || message.isBlank()) {
            return CompletableFuture.failedFuture(
                new BackendException(
                    "Please enter a message."
                )
            );
        }

        if (message.length() > 1000) {
            return CompletableFuture.failedFuture(
                new BackendException(
                    "Message must be 1000 characters or less."
                )
            );
        }

        // 2. Convert Java data to JSON
        final String json;

        try {
            json = mapper.writeValueAsString(
                new ChatRequest(message, conversationId)
            );
        } catch (IOException e) {
            return CompletableFuture.failedFuture(
                new BackendException(
                    "Could not prepare your message.",
                    e
                )
            );
        }

        // 3. Build HTTP request
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(CHAT_URL))
            .version(HttpClient.Version.HTTP_1_1)
            .timeout(Duration.ofSeconds(15))
            .header(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            .header("Accept", "application/json")
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    json,
                    StandardCharsets.UTF_8
                )
            )
            .build();

        // 4. Send request asynchronously
        return client.sendAsync(
            request,
            HttpResponse.BodyHandlers.ofString(
                StandardCharsets.UTF_8
            )
        )

        // 5. Process HTTP response
        .thenApply(response -> {

            int code = response.statusCode();

            if (code != 200) {
                throw new BackendException(
                    httpErrorMessage(code)
                );
            }

            // 6. Read and validate JSON response
            try {
                ChatResponse result = mapper.readValue(
                    response.body(),
                    ChatResponse.class
                );

                if (result == null ||
                    result.reply() == null ||
                    result.reply().isBlank()) {

                    throw new BackendException(
                        "Backend returned an empty reply."
                    );
                }

                if (!"success".equals(result.status())) {
                    throw new BackendException(
                        "Backend could not complete the request."
                    );
                }

                return result;

            } catch (IOException e) {
                throw new BackendException(
                    "Backend returned an invalid response.",
                    e
                );
            }
        })

        // 7. Convert connection errors to friendly messages
        .exceptionally(error -> {

            Throwable cause = unwrap(error);

            if (cause instanceof BackendException be) {
                throw new CompletionException(be);
            }

            if (cause instanceof HttpTimeoutException) {
                throw new CompletionException(
                    new BackendException(
                        "Request timed out. Please try again.",
                        cause
                    )
                );
            }

            if (cause instanceof ConnectException) {
                throw new CompletionException(
                    new BackendException(
                        "Python backend is offline. Start FastAPI.",
                        cause
                    )
                );
            }

            throw new CompletionException(
                new BackendException(
                    "Cannot communicate with the backend.",
                    cause
                )
            );
        });
    }

    
    // Load saved messages for a conversation from SQLite
    public CompletableFuture<List<SavedMessage>> loadHistory(String conversationId) {
        String url = CONVERSATIONS_URL + "/" + conversationId + "/messages?limit=50";

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .version(HttpClient.Version.HTTP_1_1)
            .timeout(Duration.ofSeconds(5))
            .header("Accept", "application/json")
            .GET()
            .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            .thenApply(response -> {
                if (response.statusCode() != 200) {
                    throw new BackendException(httpErrorMessage(response.statusCode()));
                }
                try {
                    HistoryResponse result = mapper.readValue(
                        response.body(),
                        HistoryResponse.class
                    );
return result.messages() != null
    ? result.messages()
    : Collections.<SavedMessage>emptyList();
                } catch (IOException e) {
                    throw new BackendException("Failed to parse saved history.", e);
                }
            })
            .exceptionally(this::wrapException);
    }

    // Create a brand-new conversation session in SQLite
    public CompletableFuture<String> createNewConversation(String title) {
        final String json;
        try {
            json = mapper.writeValueAsString(new CreateConversationRequest(title));
        } catch (IOException e) {
            return CompletableFuture.failedFuture(
                new BackendException("Could not create conversation.", e)
            );
        }

        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(CONVERSATIONS_URL))
            .version(HttpClient.Version.HTTP_1_1)
            .timeout(Duration.ofSeconds(5))
            .header("Content-Type", "application/json; charset=utf-8")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
            .build();

        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
            .thenApply(response -> {
                if (response.statusCode() != 200) {
                    throw new BackendException(httpErrorMessage(response.statusCode()));
                }
                try {
                    CreateConversationResponse result = mapper.readValue(
                        response.body(),
                        CreateConversationResponse.class
                    );
                    return result.conversationId();
                } catch (IOException e) {
                    throw new BackendException("Invalid conversation response.", e);
                }
            })
            .exceptionally(this::wrapException);
    }
    // Translate HTTP codes into messages
    private static String httpErrorMessage(int code) {

        return switch (code) {

            case 400 -> "Invalid chat request.";

            case 422 ->
                "Message failed backend validation.";

            case 500 ->
                "The backend encountered an internal error.";

            case 503 ->
                "The backend is temporarily unavailable.";

            default ->
                "Backend returned HTTP " + code + ".";
        };
    }

    // Find the original error
    private static Throwable unwrap(Throwable error) {

        while (error instanceof CompletionException
                && error.getCause() != null) {
            error = error.getCause();
        }

        return error;
    }
}
