package com.whatsapp.call;

import javafx.scene.image.Image;

/** UI callbacks used by {@link CallManager}. Always invoked on the JavaFX thread. */
public interface CallUi {
    void showIncoming(String peerName, boolean video);
    void showOutgoing(String peerName, boolean video);
    void showActive(String peerName, boolean video, boolean muted, boolean cameraEnabled);
    void showLocalVideo(Image image);
    void showRemoteVideo(Image image);
    void showError(String message);
    void hide();
}