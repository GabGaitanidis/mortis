package mortis.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import mortis.Mortis;
import mortis.ai.ActivityMemory;
import mortis.ai.ActivityRecord;
import mortis.ai.AIManager;
import mortis.ai.Memory;
import mortis.core.CommandRouter;
import com.fasterxml.jackson.databind.ObjectMapper;
import mortis.speech.GuiSpeechOutput;
import mortis.speech.SpeechOutput;

import java.util.List;

public class TextModeWindow extends Application {

    private static AIManager manager;
    private static CommandRouter router;
    private static ObjectMapper mapper;
    private static List<ActivityRecord> memoryData;
    private static Memory memory;
    private static SpeechOutput speechOutput;

    private static final String BG_PAGE = "#141414";
    private static final String BG_CARD = "#1c1c1c";
    private static final String BG_INNER = "#232323";
    private static final String BORDER = "#333333";
    private static final String TEXT_PRIMARY = "#f2f2f2";
    private static final String TEXT_SECONDARY = "#9a9a9a";
    private static final String TEXT_MUTED = "#6b6b6b";
    private static final String ACCENT = "#5b9bd5";

    public static void launchWindow(AIManager m, CommandRouter r, ObjectMapper map,
                                     List<ActivityRecord> data, Memory mem, SpeechOutput output) {
        manager = m;
        router = r;
        mapper = map;
        memoryData = data;
        memory = mem;
        speechOutput = output;
        Application.launch(TextModeWindow.class);
    }

    @Override
    public void start(Stage stage) {
        ActivityMemory sessionMemory = new ActivityMemory();

        Label statusDot = new Label("\u25CF");
        statusDot.setTextFill(Color.web("#4caf50"));
        statusDot.setFont(Font.font(10));

        Label statusText = new Label("Ready");
        statusText.setTextFill(Color.web(TEXT_MUTED));
        statusText.setFont(Font.font("System", 13));

        HBox statusRow = new HBox(6, statusDot, statusText);
        statusRow.setAlignment(Pos.CENTER);

        Label title = new Label("Mortis");
        title.setTextFill(Color.web(TEXT_PRIMARY));
        title.setFont(Font.font("System", FontWeight.MEDIUM, 20));

        Circle micCircle = new Circle(BORDER);

        VBox center = new VBox(14, micCircle.node(), title, statusRow);
        center.setAlignment(Pos.CENTER);
        center.setPadding(new Insets(40, 20, 32, 20));
        center.setStyle("-fx-background-color: " + BG_CARD + "; -fx-background-radius: 12;");

        Label responseLabel = new Label("Response");
        responseLabel.setTextFill(Color.web(TEXT_SECONDARY));
        responseLabel.setFont(Font.font("System", 13));

        Label responseText = new Label("Type a command to get started.");
        responseText.setTextFill(Color.web(TEXT_PRIMARY));
        responseText.setFont(Font.font("System", 14));
        responseText.setWrapText(true);
        if (speechOutput instanceof GuiSpeechOutput guiSpeechOutput) {
            guiSpeechOutput.setMessageHandler(message -> Platform.runLater(() -> responseText.setText(message)));
        }

        VBox responseCard = new VBox(6, responseLabel, responseText);
        responseCard.setPadding(new Insets(14));
        responseCard.setStyle("-fx-background-color: " + BG_INNER + "; -fx-background-radius: 12; "
                + "-fx-border-color: " + BORDER + "; -fx-border-radius: 12; -fx-border-width: 0.5;");
        responseCard.setMaxWidth(360);

        TextField input = new TextField();
        input.setPromptText("Type a command for Mortis...");
        input.setPrefHeight(38);
        input.setStyle(fieldStyle(false));
        input.focusedProperty().addListener((o, was, isNow) -> input.setStyle(fieldStyle(isNow)));

        Button send = new Button("Send");
        send.setPrefHeight(38);
        send.setTextFill(Color.web(TEXT_PRIMARY));
        send.setStyle("-fx-background-color: " + BG_INNER + "; -fx-background-radius: 8; "
                + "-fx-border-color: " + BORDER + "; -fx-border-radius: 8; -fx-border-width: 0.5;");

        HBox inputRow = new HBox(8, input, send);
        HBox.setHgrow(input, Priority.ALWAYS);
        inputRow.setMaxWidth(360);

        Runnable submit = () -> {
            String text = input.getText().trim();
            if (text.isBlank()) return;
            input.clear();
            responseText.setText("Thinking...");
            statusText.setText("Processing");
            statusDot.setTextFill(Color.web("#e0a030"));

            new Thread(() -> {
                try {
                    String result = Mortis.processTextInput(text, manager, router, mapper, sessionMemory, memoryData, memory);
                    Platform.runLater(() -> {
                        responseText.setText(result != null ? result : "No response.");
                        statusText.setText("Ready");
                        statusDot.setTextFill(Color.web("#4caf50"));
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        responseText.setText("Error: " + ex.getMessage());
                        statusText.setText("Ready");
                        statusDot.setTextFill(Color.web("#4caf50"));
                    });
                }
            }).start();
        };

        send.setOnAction(e -> submit.run());
        input.setOnAction(e -> submit.run());

        VBox root = new VBox(16, center, responseCard, inputRow);
        root.setAlignment(Pos.TOP_CENTER);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: " + BG_PAGE + ";");

        Scene scene = new Scene(root, 460, 480);
        stage.setTitle("Mortis");
        stage.setScene(scene);
        stage.show();

        input.requestFocus();
    }

    private String fieldStyle(boolean focused) {
        String borderColor = focused ? ACCENT : BORDER;
        return "-fx-background-color: " + BG_INNER + "; -fx-background-radius: 8; "
                + "-fx-border-color: " + borderColor + "; -fx-border-radius: 8; -fx-border-width: 0.5; "
                + "-fx-text-fill: " + TEXT_PRIMARY + "; -fx-prompt-text-fill: " + TEXT_MUTED + ";";
    }

    private static class Circle {
        private final javafx.scene.shape.Circle shape;
        private final StackPane wrapper;

        Circle(String borderColor) {
            shape = new javafx.scene.shape.Circle(40);
            shape.setFill(Color.TRANSPARENT);
            shape.setStroke(Color.web(borderColor));
            shape.setStrokeWidth(1);

            Label icon = new Label("\u25CF\u25CF\u25CF");
            icon.setTextFill(Color.web(ACCENT));
            icon.setFont(Font.font(10));

            wrapper = new StackPane(shape, icon);
        }

        StackPane node() {
            return wrapper;
        }
    }
}