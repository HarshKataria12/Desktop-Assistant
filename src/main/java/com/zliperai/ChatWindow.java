package com.zliperai;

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

    private final Stage stage;
    private final Stage owner;
    private final VBox panel;
    private final VBox messages;
    private final TextField input;
    private final ScrollPane scroll;

    private boolean animating;
    private double dragOffsetX;
    private double dragOffsetY;

    public ChatWindow(Stage owner) {
        this.owner = owner;

        stage = new Stage();
        stage.initOwner(owner);
        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setTitle("ZliperAI Chat");
        stage.setResizable(false);

        // Header
        Label title = new Label("ZliperAI");
        title.setStyle(
            "-fx-text-fill: white;" +
            "-fx-font-size: 19px;" +
            "-fx-font-weight: bold;"
        );

        Label status = new Label("Desktop ready • AI not connected");
        status.setStyle(
            "-fx-text-fill: #a99bcf;" +
            "-fx-font-size: 11px;"
        );

        VBox titleGroup = new VBox(4, title, status);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button closeButton = new Button("×");
        closeButton.setStyle(
            "-fx-background-color: #242536;" +
            "-fx-text-fill: #c9ccdc;" +
            "-fx-background-radius: 12;" +
            "-fx-font-size: 22px;" +
            "-fx-cursor: hand;"
        );
        closeButton.setOnAction(event -> hideAnimated());

        HBox header = new HBox(12, titleGroup, spacer, closeButton);
        header.setAlignment(Pos.CENTER_LEFT);

        // Drag the chat window using its title area.
        titleGroup.setOnMousePressed(event -> {
            dragOffsetX = event.getScreenX() - stage.getX();
            dragOffsetY = event.getScreenY() - stage.getY();
        });

        titleGroup.setOnMouseDragged(event -> {
            stage.setX(event.getScreenX() - dragOffsetX);
            stage.setY(event.getScreenY() - dragOffsetY);
        });

        // Conversation
        messages = new VBox(14);
        messages.setPadding(new Insets(8));

        scroll = new ScrollPane(messages);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle(
            "-fx-background: #141622;" +
            "-fx-background-color: transparent;" +
            "-fx-border-color: transparent;"
        );
        VBox.setVgrow(scroll, Priority.ALWAYS);

        messages.heightProperty().addListener(
            (observable, oldHeight, newHeight) -> scroll.setVvalue(1)
        );

        // Message input
        input = new TextField();
        input.setPromptText("Ask ZliperAI anything...");
        input.setStyle(
            "-fx-background-color: transparent;" +
            "-fx-text-fill: white;" +
            "-fx-prompt-text-fill: #858ba3;" +
            "-fx-font-size: 13px;"
        );

        Button sendButton = new Button("Send");
        sendButton.setStyle(
            "-fx-background-color: linear-gradient(" +
            "to bottom right, #9563ff, #6454f0);" +
            "-fx-text-fill: white;" +
            "-fx-font-weight: bold;" +
            "-fx-background-radius: 12;" +
            "-fx-padding: 10 16;" +
            "-fx-cursor: hand;"
        );

        HBox inputRow = new HBox(8, input, sendButton);
        inputRow.setAlignment(Pos.CENTER);
        inputRow.setPadding(new Insets(8));
        inputRow.setStyle(
            "-fx-background-color: #0c0e17;" +
            "-fx-background-radius: 18;" +
            "-fx-border-color: #34364b;" +
            "-fx-border-radius: 18;"
        );
        HBox.setHgrow(input, Priority.ALWAYS);

        Button quitButton = new Button("Quit app");
        quitButton.setStyle(
            "-fx-background-color: transparent;" +
            "-fx-text-fill: #989eb6;" +
            "-fx-cursor: hand;"
        );
        quitButton.setOnAction(event -> Platform.exit());

        Label footer = new Label("Local desktop • Preview");
        footer.setStyle("-fx-text-fill: #858ba3; -fx-font-size: 11px;");

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);

        HBox footerRow = new HBox(footer, footerSpacer, quitButton);
        footerRow.setAlignment(Pos.CENTER_LEFT);

        // Rounded gradient panel
        panel = new VBox(16, header, scroll, inputRow, footerRow);
        panel.setPadding(new Insets(20));
        panel.setStyle(
            "-fx-background-color: linear-gradient(" +
            "to bottom right, #252039, #141622, #10121c);" +
            "-fx-background-radius: 26;" +
            "-fx-border-color: #45405e;" +
            "-fx-border-radius: 26;" +
            "-fx-border-width: 1;" +
            "-fx-font-family: 'System';"
        );

        // Transparent space allows room for the animation.
        StackPane shell = new StackPane(panel);
        shell.setPadding(new Insets(16));
        shell.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(shell, 430, 570);
        scene.setFill(Color.TRANSPARENT);
        stage.setScene(scene);

        sendButton.setOnAction(event -> sendMessage());
        input.setOnAction(event -> sendMessage());

        stage.setOnCloseRequest(event -> {
            event.consume();
            hideAnimated();
        });

        addMessage("Hello! What would you like to work on?", false);
    }

    private void sendMessage() {
        String message = input.getText().trim();

        if (message.isEmpty()) {
            return;
        }

        addMessage(message, true);
        input.clear();

        addMessage("AI connection coming next.", false);
        input.requestFocus();
    }

    private void addMessage(String text, boolean user) {
        Label bubble = new Label(text);
        bubble.setWrapText(true);
        bubble.setMaxWidth(290);
        bubble.setPadding(new Insets(12, 15, 12, 15));

        String background = user
            ? "linear-gradient(to bottom right, #9660ff, #6951ee)"
            : "#252939";

        bubble.setStyle(
            "-fx-background-color: " + background + ";" +
            "-fx-background-radius: 17;" +
            "-fx-text-fill: #f3f2fa;" +
            "-fx-font-size: 13px;"
        );

        HBox row = new HBox(bubble);
        row.setAlignment(user ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        messages.getChildren().add(row);
    }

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

    private void hideAnimated() {
        if (!stage.isShowing() || animating) {
            return;
        }

        animate(false);
    }

    private void animate(boolean opening) {
        animating = true;

        Duration duration = Duration.millis(200);

        FadeTransition fade = new FadeTransition(duration, panel);
        fade.setToValue(opening ? 1 : 0);

        TranslateTransition slide =
            new TranslateTransition(duration, panel);
        slide.setToY(opening ? 0 : 12);

        ScaleTransition scale = new ScaleTransition(duration, panel);
        scale.setToX(opening ? 1 : 0.96);
        scale.setToY(opening ? 1 : 0.96);

        fade.setInterpolator(Interpolator.EASE_BOTH);
        slide.setInterpolator(Interpolator.EASE_BOTH);
        scale.setInterpolator(Interpolator.EASE_BOTH);

        ParallelTransition animation =
            new ParallelTransition(fade, slide, scale);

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

    private void positionNearCharacter() {
        var screens = Screen.getScreensForRectangle(
            owner.getX(), owner.getY(),
            owner.getWidth(), owner.getHeight()
        );

        Screen screen = screens.isEmpty()
            ? Screen.getPrimary()
            : screens.get(0);

        Rectangle2D bounds = screen.getVisualBounds();

        double width = 430;
        double height = 570;

        double x = owner.getX() - width - 8;
        double y = owner.getY() + owner.getHeight() - height;

        if (x < bounds.getMinX()) {
            x = owner.getX() + owner.getWidth() + 8;
        }

        x = Math.max(bounds.getMinX(),
            Math.min(x, bounds.getMaxX() - width));

        y = Math.max(bounds.getMinY(),
            Math.min(y, bounds.getMaxY() - height));

        stage.setX(x);
        stage.setY(y);
    }
}