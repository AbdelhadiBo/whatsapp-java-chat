package com.whatsapp.call;

/** UI callbacks used by {@link CallManager}. Always invoked on the JavaFX thread. */
public interface CallUi {
    void showIncoming(String peerName);
    void showOutgoing(String peerName);
    void showActive(String peerName, boolean muted);
    void showError(String message);
    void hide();
}
