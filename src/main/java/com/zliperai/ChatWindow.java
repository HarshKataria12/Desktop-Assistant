package com.zliperai;

import java.util.List;
import java.util.concurrent.CompletionException;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

public class ChatWindow {

    // ======================================
    // 1. WINDOW COMPONENTS
    // ======================================

    private final Stage stage;
    private final Stage owner;

    private final VBox panel;
    private final VBox messages;

    private final TextField input;
    private final ScrollPane scroll;

    // Header status
    private final Label statusLabel;

    // Send & New Chat buttons
    private final Button sendButton;
    private final Button newChatButton;

    // Loading animation container
    private HBox loadingIndicator;

    // ======================================
    // 2. BACKEND CONNECTION
    // ======================================

    private final BackendClient backendClient =
        new BackendClient();

    private String currentConversationId = "default-session";

    private boolean sendingMessage = false;

    // ======================================
    // 3. WINDOW ANIMATION
    // ======================================

    private boolean animating = false;

    private double dragOffsetX;
    private double dragOffsetY;

    // ======================================
    // 4. CONSTRUCTOR
    // ======================================

    public ChatWindow(Stage owner) {

        this.owner = owner;

        stage = new Stage();

        stage.initOwner(owner);
        stage.initStyle(StageStyle.TRANSPARENT);

        stage.setTitle("Zlipper AI Chat");
        stage.setResizable(false);

        // ==================================
        // HEADER
        // ==================================

        Label title = new Label("Zlipper AI");

        title.setStyle(
            "-fx-text-fill: white;" +
            "-fx-font-size: 19px;" +
            "-fx-font-weight: bold;"
        );

        statusLabel = new Label(
            "Local backend • Not checked"
        );

        statusLabel.setStyle(
            "-fx-text-fill: #a99bcf;" +
            "-fx-font-size: 11px;"
        );

        VBox titleGroup = new VBox(
            4,
            title,
            statusLabel
        );

        Region spacer = new Region();

        HBox.setHgrow(
            spacer,
            Priority.ALWAYS
        );

        // New chat session button
        newChatButton = new Button("+ New");

        newChatButton.setStyle(
            "-fx-background-color: #2c2846;" +
            "-fx-text-fill: #d8ceff;" +
            "-fx-background-radius: 12;" +
            "-fx-font-size: 12px;" +
            "-fx-font-weight: bold;" +
            "-fx-padding: 7 12;" +
            "-fx-cursor: hand;"
        );

        newChatButton.setOnAction(
            event -> startNewChat()
        );

        // Close button
        Button closeButton = new Button("×");

        closeButton.setStyle(
            "-fx-background-color: #242536;" +
            "-fx-text-fill: #c9ccdc;" +
            "-fx-background-radius: 12;" +
            "-fx-font-size: 22px;" +
            "-fx-cursor: hand;"
        );

        closeButton.setOnAction(
            event -> hideAnimated()
        );

        HBox header = new HBox(
            8,
            titleGroup,
            spacer,
            newChatButton,
            closeButton
        );

        header.setAlignment(
            Pos.CENTER_LEFT
        );

        // ==================================
        // DRAG CHAT WINDOW
        // ==================================

        titleGroup.setOnMousePressed(event -> {

            dragOffsetX =
                event.getScreenX() - stage.getX();

            dragOffsetY =
                event.getScreenY() - stage.getY();
        });

        titleGroup.setOnMouseDragged(event -> {

            stage.setX(
                event.getScreenX() - dragOffsetX
            );

            stage.setY(
                event.getScreenY() - dragOffsetY
            );
        });

        // ==================================
        // CONVERSATION AREA
        // ==================================

        messages = new VBox(14);

        messages.setPadding(
            new Insets(8)
        );

        scroll = new ScrollPane(messages);

        scroll.setFitToWidth(true);

        scroll.setHbarPolicy(
            ScrollPane.ScrollBarPolicy.NEVER
        );

        scroll.setStyle(
            "-fx-background: #141622;" +
            "-fx-background-color: transparent;" +
            "-fx-border-color: transparent;"
        );

        VBox.setVgrow(
            scroll,
            Priority.ALWAYS
        );

        // Automatically scroll down
        messages.heightProperty().addListener(
            (observable, oldHeight, newHeight) -> {
                scroll.setVvalue(1.0);
            }
        );

        // ==================================
        // MESSAGE INPUT
        // ==================================

        input = new TextField();

        input.setPromptText(
            "Ask Zlipper AI anything..."
        );

        input.setStyle(
            "-fx-background-color: transparent;" +
            "-fx-text-fill: white;" +
            "-fx-prompt-text-fill: #858ba3;" +
            "-fx-font-size: 13px;"
        );

        // ==================================
        // SEND BUTTON
        // ==================================

        sendButton = new Button("Send");

        sendButton.setStyle(
            "-fx-background-color: linear-gradient(" +
            "to bottom right, #9563ff, #6454f0);" +
            "-fx-text-fill: white;" +
            "-fx-font-weight: bold;" +
            "-fx-background-radius: 12;" +
            "-fx-padding: 10 16;" +
            "-fx-cursor: hand;"
        );

        HBox inputRow = new HBox(
            8,
            input,
            sendButton
        );

        inputRow.setAlignment(
            Pos.CENTER
        );

        inputRow.setPadding(
            new Insets(8)
        );

        inputRow.setStyle(
            "-fx-background-color: #0c0e17;" +
            "-fx-background-radius: 18;" +
            "-fx-border-color: #34364b;" +
            "-fx-border-radius: 18;"
        );

        HBox.setHgrow(
            input,
            Priority.ALWAYS
        );

        // ==================================
        // FOOTER
        // ==================================

        Button quitButton = new Button(
            "Quit app"
        );

        quitButton.setStyle(
            "-fx-background-color: transparent;" +
            "-fx-text-fill: #989eb6;" +
            "-fx-cursor: hand;"
        );

        quitButton.setOnAction(
            event -> Platform.exit()
        );

        Label footer = new Label(
            "Local desktop • FastAPI"
        );

        footer.setStyle(
            "-fx-text-fill: #858ba3;" +
            "-fx-font-size: 11px;"
        );

        Region footerSpacer = new Region();

        HBox.setHgrow(
            footerSpacer,
            Priority.ALWAYS
        );

        HBox footerRow = new HBox(
            footer,
            footerSpacer,
            quitButton
        );

        footerRow.setAlignment(
            Pos.CENTER_LEFT
        );

        // ==================================
        // MAIN PANEL
        // ==================================

        panel = new VBox(
            16,
            header,
            scroll,
            inputRow,
            footerRow
        );

        panel.setPadding(
            new Insets(20)
        );

        panel.setStyle(
            "-fx-background-color: linear-gradient(" +
            "to bottom right, #252039, #141622, #10121c);" +
            "-fx-background-radius: 26;" +
            "-fx-border-color: #45405e;" +
            "-fx-border-radius: 26;" +
            "-fx-border-width: 1;" +
            "-fx-font-family: 'System';"
        );

        // Transparent shell
        StackPane shell = new StackPane(panel);

        shell.setPadding(
            new Insets(16)
        );

        shell.setStyle(
            "-fx-background-color: transparent;"
        );

        Scene scene = new Scene(
            shell,
            430,
            570
        );

        scene.setFill(
            Color.TRANSPARENT
        );

        stage.setScene(scene);

        // ==================================
        // BUTTON EVENTS
        // ==================================

        sendButton.setOnAction(
            event -> sendMessage()
        );

        input.setOnAction(
            event -> sendMessage()
        );

        stage.setOnCloseRequest(event -> {
            event.consume();
            hideAnimated();
        });

        // Restore saved messages from SQLite on startup
        restoreConversation();
    }

    // ======================================
    // RESTORE & NEW CONVERSATION SESSION
    // ======================================

    private void restoreConversation() {
        backendClient.loadHistory(currentConversationId)
            .whenComplete((savedMessages, error) -> {
                Platform.runLater(() -> {
                    messages.getChildren().clear();

                    if (error != null) {
                        statusLabel.setText("Backend offline");
                        addMessage("Hello! Start FastAPI to load saved chats.", false);
                        return;
                    }

                    statusLabel.setText("Local backend • Memory synced");

                    if (savedMessages == null || savedMessages.isEmpty()) {
                        addMessage("Hello! What would you like to work on?", false);
                    } else {
                        for (BackendClient.SavedMessage msg : savedMessages) {
                            boolean isUser = "user".equalsIgnoreCase(msg.role());
                            addMessage(msg.content(), isUser);
                        }
                    }
                });
            });
    }

    private void startNewChat() {
        if (sendingMessage) {
            return;
        }

        statusLabel.setText("Starting new chat...");
        backendClient.createNewConversation("New Chat")
            .whenComplete((newId, error) -> {
                Platform.runLater(() -> {
                    if (error != null) {
                        statusLabel.setText("Could not create new chat");
                        return;
                    }

                    currentConversationId = newId;
                    messages.getChildren().clear();
                    statusLabel.setText("New session active");
                    addMessage("New chat started! How can I help?", false);
                    input.requestFocus();
                });
            });
    }

    // ======================================
    // 5. SEND MESSAGE TO PYTHON
    // ======================================

    private void sendMessage() {

        // 1. Read user input
        String message = input.getText().trim();

        // 2. Reject empty or ongoing requests
        if (message.isEmpty() || sendingMessage) {
            return;
        }

        // 3. Show user message
        addMessage(message, true);
        input.clear();

        // 4. Enter loading state
        sendingMessage = true;

        sendButton.setDisable(true);
        sendButton.setText("Wait...");

        statusLabel.setText("Processing message...");

        showLoadingIndicator();

        // 5. Send message to Python
        backendClient.sendMessage(message, currentConversationId)
            .whenComplete((response, error) -> {

                // 6. Update on JavaFX application thread
                Platform.runLater(() -> {

                    // 7. Always restore UI state
                    sendingMessage = false;

                    hideLoadingIndicator();

                    sendButton.setDisable(false);
                    sendButton.setText("Send");

                    // 8. Process failure or success
                    if (error != null) {

                        Throwable cause = error;

                        while (
                            cause instanceof CompletionException
                            && cause.getCause() != null
                        ) {
                            cause = cause.getCause();
                        }

                        String messageForUser =
                            "Something went wrong. Please try again.";

                        if (cause instanceof BackendClient.BackendException) {

                            messageForUser = cause.getMessage();
                        }

                        statusLabel.setText("Backend error");

                        addMessage(
                            messageForUser,
                            false
                        );

                        System.err.println(
                            "Backend error: " + error
                        );

                    } else {

                        currentConversationId = response.conversationId();
                        statusLabel.setText(
                            "Local backend connected"
                        );

                        addMessage(response.reply(), false);
                    }

                    input.requestFocus();
                });
            });
    }

    // ======================================
    // 6. SHOW LOADING INDICATOR
    // ======================================

    private void showLoadingIndicator() {

        // Prevent duplicate indicators
        if (loadingIndicator != null) {
            return;
        }

        // Animated spinner
        ProgressIndicator spinner =
            new ProgressIndicator();

        spinner.setPrefSize(20, 20);
        spinner.setMinSize(20, 20);
        spinner.setMaxSize(20, 20);

        // Loading message
        Label loadingText = new Label(
            "Zlipper is thinking..."
        );

        loadingText.setStyle(
            "-fx-text-fill: #b7a9e5;" +
            "-fx-font-size: 12px;"
        );

        // Arrange spinner + text
        loadingIndicator = new HBox(
            10,
            spinner,
            loadingText
        );

        loadingIndicator.setAlignment(
            Pos.CENTER_LEFT
        );

        loadingIndicator.setPadding(
            new Insets(6, 10, 6, 10)
        );

        messages.getChildren().add(
            loadingIndicator
        );

        scroll.setVvalue(1);
    }

    // ======================================
    // 7. HIDE LOADING INDICATOR
    // ======================================

    private void hideLoadingIndicator() {

        if (loadingIndicator != null) {

            messages.getChildren().remove(
                loadingIndicator
            );

            loadingIndicator = null;
        }
    }

    // ======================================
    // 8. DISPLAY MESSAGE BUBBLES
    // ======================================

    private void addMessage(
        String text,
        boolean user
    ) {

        Label bubble = new Label(text);

        bubble.setWrapText(true);
        bubble.setMaxWidth(290);

        bubble.setPadding(
            new Insets(12, 15, 12, 15)
        );

        String background = user
            ? "linear-gradient(to bottom right, " +
              "#9660ff, #6951ee)"
            : "#252939";

        bubble.setStyle(
            "-fx-background-color: " + background + ";" +
            "-fx-background-radius: 17;" +
            "-fx-text-fill: #f3f2fa;" +
            "-fx-font-size: 13px;"
        );

        HBox row = new HBox(bubble);

        row.setAlignment(
            user
                ? Pos.CENTER_RIGHT
                : Pos.CENTER_LEFT
        );

        messages.getChildren().add(row);

        scroll.setVvalue(1);
    }

    // ======================================
    // 9. TOGGLE CHAT WINDOW
    // ======================================

    public void toggle() {

        if (animating) {
            return;
        }

        if (stage.isShowing()) {
            hideAnimated();
        } else {
            showAnimated();
        }
    }

    // ======================================
    // 10. SHOW CHAT ANIMATION
    // ======================================

    private void showAnimated() {

        positionNearCharacter();

        panel.setOpacity(0);
        panel.setTranslateY(12);
        panel.setScaleX(0.96);
        panel.setScaleY(0.96);

        stage.show();
        stage.toFront();

        animate(true);
    }

    // ======================================
    // 11. HIDE CHAT ANIMATION
    // ======================================

    private void hideAnimated() {

        if (!stage.isShowing() || animating) {
            return;
        }

        animate(false);
    }

    // ======================================
    // 12. WINDOW ANIMATIONS
    // ======================================

    private void animate(boolean opening) {

        animating = true;

        Duration duration =
            Duration.millis(200);

        FadeTransition fade =
            new FadeTransition(
                duration,
                panel
            );

        fade.setToValue(
            opening ? 1 : 0
        );

        TranslateTransition slide =
            new TranslateTransition(
                duration,
                panel
            );

        slide.setToY(
            opening ? 0 : 12
        );

        ScaleTransition scale =
            new ScaleTransition(
                duration,
                panel
            );

        scale.setToX(
            opening ? 1 : 0.96
        );

        scale.setToY(
            opening ? 1 : 0.96
        );

        fade.setInterpolator(
            Interpolator.EASE_BOTH
        );

        slide.setInterpolator(
            Interpolator.EASE_BOTH
        );

        scale.setInterpolator(
            Interpolator.EASE_BOTH
        );

        ParallelTransition animation =
            new ParallelTransition(
                fade,
                slide,
                scale
            );

        animation.setOnFinished(event -> {

            animating = false;

            if (opening) {
                input.requestFocus();
            } else {
                stage.hide();
            }
        });

        animation.play();
    }

    // ======================================
    // 13. POSITION CHAT WINDOW
    // ======================================

    private void positionNearCharacter() {

        var screens =
            Screen.getScreensForRectangle(
                owner.getX(),
                owner.getY(),
                owner.getWidth(),
                owner.getHeight()
            );

        Screen screen = screens.isEmpty()
            ? Screen.getPrimary()
            : screens.get(0);

        Rectangle2D bounds =
            screen.getVisualBounds();

        double width = 430;
        double height = 570;

        double x =
            owner.getX() - width - 8;

        double y =
            owner.getY()
            + owner.getHeight()
- height;

        if (x < bounds.getMinX()) {

            x = owner.getX()
                + owner.getWidth()
                + 8;
        }

        x = Math.max(
            bounds.getMinX(),
            Math.min(
                x,
                bounds.getMaxX() - width
            )
        );

        y = Math.max(
            bounds.getMinY(),
            Math.min(
                y,
                bounds.getMaxY() - height
            )
        );

        stage.setX(x);
        stage.setY(y);
    }
}