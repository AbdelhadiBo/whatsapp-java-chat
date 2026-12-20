package com.whatsapp.view;

import com.whatsapp.call.CallManager;
import com.whatsapp.call.CallUi;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Non-blocking overlay shown for incoming, outgoing and active audio calls. */
public final class CallView extends StackPane implements CallUi {

    private final Label stateLabel = new Label("Audio call");
    private final Label nameLabel = new Label("");
    private final Label detailLabel = new Label("");

    private final Button acceptButton = new Button("Accept");
    private final Button rejectButton = new Button("Reject");
    private final Button cancelButton = new Button("Cancel");
    private final Button muteButton = new Button("Mute");
    private final Button endButton = new Button("End call");

    private final VBox card = new VBox(10, stateLabel, nameLabel, detailLabel, buttonRow());

    public CallView() {
        StackPane.setAlignment(this, Pos.TOP_RIGHT);
        setPadding(new Insets(18, 18, 0, 0));

        stateLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + AppTheme.MUTED + ";");
        nameLabel.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        detailLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + AppTheme.MUTED + ";");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPrefWidth(320);
        card.setPickOnBounds(true);
        card.setPadding(new Insets(16));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14;"
                + " -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;"
                + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 16, 0, 0, 4);");

        acceptButton.setStyle(AppTheme.buttonPrimary());
        rejectButton.setStyle(AppTheme.buttonSecondary());
        cancelButton.setStyle(AppTheme.buttonSecondary());
        muteButton.setStyle(AppTheme.buttonSecondary());
        endButton.setStyle("-fx-background-color: " + AppTheme.RED + "; -fx-text-fill: white;"
                + " -fx-background-radius: 8; -fx-padding: 8 14 8 14; -fx-cursor: hand;");

        acceptButton.setOnAction(e -> CallManager.get().accept());
        rejectButton.setOnAction(e -> CallManager.get().reject());
        cancelButton.setOnAction(e -> CallManager.get().cancelOutgoing());
        muteButton.setOnAction(e -> CallManager.get().toggleMute());
        endButton.setOnAction(e -> CallManager.get().end());

        getChildren().add(card);
        hide();
    }

    private static HBox buttonRow() {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private void show(String state, String name, String detail,
                      boolean incoming, boolean outgoing, boolean active, boolean muted) {
        stateLabel.setText(state);
        nameLabel.setText(name == null ? "" : name);
        detailLabel.setText(detail == null ? "" : detail);

        setManaged(true);
        setVisible(true);

        setButton(acceptButton, incoming);
        setButton(rejectButton, incoming);
        setButton(cancelButton, outgoing);
        setButton(muteButton, active);
        setButton(endButton, active);
        if (active) muteButton.setText(muted ? "Unmute" : "Mute");

        HBox row = (HBox) card.getChildren().get(card.getChildren().size() - 1);
        row.getChildren().clear();
        if (incoming) row.getChildren().addAll(acceptButton, rejectButton);
        if (outgoing) row.getChildren().add(cancelButton);
        if (active) row.getChildren().addAll(muteButton, endButton);
    }

    private static void setButton(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    @Override
    public void showIncoming(String peerName) {
        show("Incoming audio call", peerName, "Accept to start talking", true, false, false, false);
    }

    @Override
    public void showOutgoing(String peerName) {
        show("Calling...", peerName, "Ringing", false, true, false, false);
    }

    @Override
    public void showActive(String peerName, boolean muted) {
        show("Audio call connected", peerName, muted ? "Microphone muted" : "Microphone on",
                false, false, true, muted);
    }

    @Override
    public void showError(String message) {
        UiUtil.error("Audio call", message);
    }

    @Override
    public void hide() {
        setVisible(false);
        setManaged(false);
    }
}
