package com.zliperai;

import java.net.URL;

import javafx.animation.Interpolator;
import javafx.animation.ScaleTransition;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;

public class App extends Application {

    private double dragOffsetX;
    private double dragOffsetY;

    @Override
    public void init() {
        System.out.println("Initializing ZliperAI");
    }

    @Override
    public void start(Stage stage) {
        System.out.println("Opening desktop window");

        // Load the character.
        URL imageUrl = App.class.getResource(
            "/com/zliperai/images/character.png"
        );

        if (imageUrl == null) {
            throw new IllegalStateException(
                "Character image not found. Expected: " +
                "/com/zliperai/images/character.png"
            );
        }

        Image characterImage = new Image(imageUrl.toExternalForm());

        ImageView characterView = new ImageView(characterImage);
        characterView.setFitWidth(180);
        characterView.setPreserveRatio(true);
        characterView.setSmooth(true);

        // Transparent layout around the character.
        StackPane root = new StackPane(characterView);
        root.setPadding(new Insets(8));
        root.setStyle("-fx-background-color: transparent;");

        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);

        stage.initStyle(StageStyle.TRANSPARENT);
        stage.setScene(scene);
        stage.setTitle("ZliperAI");
        stage.setResizable(false);

        // Create the chat window once.
        ChatWindow chatWindow = new ChatWindow(stage);

        // Gentle click animation.
        ScaleTransition bounce = new ScaleTransition(
            Duration.millis(140), characterView
        );

        bounce.setFromX(1);
        bounce.setFromY(1);
        bounce.setToX(0.95);
        bounce.setToY(0.95);
        bounce.setAutoReverse(true);
        bounce.setCycleCount(2);
        bounce.setInterpolator(Interpolator.EASE_BOTH);

        bounce.setOnFinished(event -> {
            characterView.setScaleX(1);
            characterView.setScaleY(1);
        });

        // Remember the pointer's offset when grabbed.
        characterView.setOnMousePressed(event -> {
            dragOffsetX = event.getScreenX() - stage.getX();
            dragOffsetY = event.getScreenY() - stage.getY();
        });

        // Move the character window.
        characterView.setOnMouseDragged(event -> {
            stage.setX(event.getScreenX() - dragOffsetX);
            stage.setY(event.getScreenY() - dragOffsetY);
        });

        // Clicking toggles chat; dragging does not.
        characterView.setOnMouseClicked(event -> {
            if (event.isStillSincePress()) {
                bounce.stop();
                bounce.playFromStart();

                chatWindow.toggle();
            }
        });

        stage.show();
    }

    @Override
    public void stop() {
        System.out.println("Closing ZliperAI");
    }

    public static void main(String[] args) {
        launch(args);
    }
}