package com.whatsapp.view;

import com.whatsapp.call.CallManager;
import com.whatsapp.call.CallUi;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Non-blocking overlay for 1:1 audio/video calls. */
public final class CallView extends StackPane implements CallUi {

    private final Label stateLabel = new Label("Call");
    private final Label nameLabel = new Label("");
    private final Label detailLabel = new Label("");

    private final Button acceptButton = new Button("Accept");
    private final Button rejectButton = new Button("Reject");
    private final Button cancelButton = new Button("Cancel");
    private final Button muteButton = new Button("Mute");
    private final Button cameraButton = new Button("Camera off");
    private final Button endButton = new Button("End call");

    private final ImageView remoteVideo = new ImageView();
    private final ImageView localVideo = new ImageView();
    private final Label remotePlaceholder = new Label("Waiting for remote video...");
    private final Label localPlaceholder = new Label("Your camera");
    private final StackPane remoteFrame = new StackPane(remoteVideo, remotePlaceholder);
    private final StackPane localFrame = new StackPane(localVideo, localPlaceholder);
    private final StackPane videoPane = new StackPane(remoteFrame, localFrame);
    private final HBox row = new HBox(8);
    private final VBox card = new VBox(10, stateLabel, nameLabel, detailLabel, videoPane, row);

    public CallView() {
        StackPane.setAlignment(this, Pos.TOP_RIGHT);
        setPadding(new Insets(18, 18, 0, 0));

        stateLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: " + AppTheme.MUTED + ";");
        nameLabel.setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: " + AppTheme.TEXT + ";");
        detailLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: " + AppTheme.MUTED + ";");
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPrefWidth(420);
        card.setPickOnBounds(true);
        card.setPadding(new Insets(16));
        card.setStyle("-fx-background-color: white; -fx-background-radius: 14;"
                + " -fx-border-color: " + AppTheme.BORDER + "; -fx-border-radius: 14;"
                + " -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.18), 16, 0, 0, 4);");

        remoteVideo.setPreserveRatio(true);
        remoteVideo.setFitWidth(388);
        remoteVideo.setFitHeight(260);
        remoteVideo.setSmooth(true);

        localVideo.setPreserveRatio(true);
        localVideo.setFitWidth(132);
        localVideo.setFitHeight(92);
        localVideo.setSmooth(true);

        remotePlaceholder.setStyle("-fx-text-fill: white; -fx-font-size: 13px;");
        localPlaceholder.setStyle("-fx-text-fill: white; -fx-font-size: 10px;");

        remoteFrame.setMinHeight(260);
        remoteFrame.setPrefHeight(260);
        remoteFrame.setMaxWidth(Double.MAX_VALUE);
        remoteFrame.setStyle("-fx-background-color: #1f2c33; -fx-background-radius: 10;");
        remoteFrame.getChildren().setAll(remoteVideo, remotePlaceholder);

        localFrame.setPrefSize(132, 92);
        localFrame.setMaxSize(132, 92);
        localFrame.setStyle("-fx-background-color: #2a3942; -fx-background-radius: 8; -fx-border-color: white; -fx-border-radius: 8;");
        localFrame.getChildren().setAll(localVideo, localPlaceholder);
        StackPane.setAlignment(localFrame, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(localFrame, new Insets(0, 10, 10, 0));

        videoPane.getChildren().setAll(remoteFrame, localFrame);
        videoPane.setMaxWidth(Double.MAX_VALUE);

        acceptButton.setStyle(AppTheme.buttonPrimary());
        rejectButton.setStyle(AppTheme.buttonSecondary());
        cancelButton.setStyle(AppTheme.buttonSecondary());
        muteButton.setStyle(AppTheme.buttonSecondary());
        cameraButton.setStyle(AppTheme.buttonSecondary());
        endButton.setStyle("-fx-background-color: " + AppTheme.RED + "; -fx-text-fill: white;"
                + " -fx-background-radius: 8; -fx-padding: 8 14 8 14; -fx-cursor: hand;");

        acceptButton.setOnAction(e -> CallManager.get().accept());
        rejectButton.setOnAction(e -> CallManager.get().reject());
        cancelButton.setOnAction(e -> CallManager.get().cancelOutgoing());
        muteButton.setOnAction(e -> CallManager.get().toggleMute());
        cameraButton.setOnAction(e -> CallManager.get().toggleCamera());
        endButton.setOnAction(e -> CallManager.get().end());

        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(row, Priority.ALWAYS);
        getChildren().add(card);
        hide();
    }

    private void show(String state, String name, String detail,
                      boolean incoming, boolean outgoing, boolean active,
                      boolean video, boolean muted, boolean cameraEnabled) {
        stateLabel.setText(state);
        nameLabel.setText(name == null ? "" : name);
        detailLabel.setText(detail == null ? "" : detail);

        setManaged(true);
        setVisible(true);

        setNode(videoPane, video);
        setButton(acceptButton, incoming);
        setButton(rejectButton, incoming);
        setButton(cancelButton, outgoing);
        setButton(muteButton, active);
        setButton(cameraButton, active && video);
        setButton(endButton, active);

        if (active) {
            muteButton.setText(muted ? "Unmute" : "Mute");
            cameraButton.setText(cameraEnabled ? "Camera off" : "Camera on");
            detailLabel.setText((muted ? "Mic muted" : "Mic on")
                    + (video ? (cameraEnabled ? " \u2022 Camera on" : " \u2022 Camera off") : ""));
        }
        if (!video) {
            remoteVideo.setImage(null);
            localVideo.setImage(null);
            remotePlaceholder.setVisible(true);
            localPlaceholder.setVisible(true);
        }

        row.getChildren().clear();
        if (incoming) row.getChildren().addAll(acceptButton, rejectButton);
        if (outgoing) row.getChildren().add(cancelButton);
        if (active) {
            row.getChildren().add(muteButton);
            if (video) row.getChildren().add(cameraButton);
            row.getChildren().add(endButton);
        }
    }

    private static void setButton(Button button, boolean visible) {
        button.setVisible(visible);
        button.setManaged(visible);
    }

    private static void setNode(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    @Override
    public void showIncoming(String peerName, boolean video) {
        show(video ? "Incoming video call" : "Incoming audio call", peerName,
                "Accept to start", true, false, false, video, false, true);
    }

    @Override
    public void showOutgoing(String peerName, boolean video) {
        show(video ? "Calling (video)..." : "Calling...", peerName, "Ringing",
                false, true, false, video, false, true);
    }

    @Override
    public void showActive(String peerName, boolean video, boolean muted, boolean cameraEnabled) {
        show(video ? "Video call connected" : "Audio call connected", peerName,
                muted ? "Microphone muted" : "Microphone on",
                false, false, true, video, muted, cameraEnabled);
    }

    @Override
    public void showLocalVideo(Image image) {
        localVideo.setImage(image);
        localPlaceholder.setVisible(image == null);
    }

    @Override
    public void showRemoteVideo(Image image) {
        remoteVideo.setImage(image);
        remotePlaceholder.setVisible(image == null);
    }

    @Override
    public void showError(String message) {
        UiUtil.error("Call", message);
    }

    @Override
    public void hide() {
        setVisible(false);
        setManaged(false);
        remoteVideo.setImage(null);
        localVideo.setImage(null);
        remotePlaceholder.setVisible(true);
        localPlaceholder.setVisible(true);
    }
}
