package com.whatsapp.call;

import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import javafx.application.Platform;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns the signaling state of one 1:1 audio call and drives the UI/audio.
 *
 * <p>Signaling events arrive on the TCP reader thread and are marshalled to
 * the JavaFX thread. Call requests are sent asynchronously so the UI never
 * blocks while waiting for the server.</p>
 */
public final class CallManager {

    private static final CallManager INSTANCE = new CallManager();

    private final FrontendService service = new FrontendService();
    private final AudioCallManager audio = new AudioCallManager(this::onAudioFailure);
    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);

    private volatile CallUi ui;
    private volatile String callId;
    private volatile int peerId = -1;
    private volatile String peerPhone;
    private volatile String peerName = "";
    private volatile String remoteHost;
    private volatile int remotePort = -1;
    private volatile boolean outgoing;
    private volatile boolean muted;

    private CallManager() {
        Session.get().client().addEventListener(this::onServerEvent);
        Session.get().client().addDisconnectListener(() -> resetAfterCall());
    }

    public static CallManager get() { return INSTANCE; }

    /** Called by the app shell once its call overlay exists. */
    public void bind(CallUi view) {
        this.ui = view;
        if (view == null || callId == null) return;
        runOnUi(() -> {
            if (audio.isRunning()) view.showActive(peerName, muted);
            else if (outgoing) view.showOutgoing(peerName);
            else view.showIncoming(peerName);
        });
    }

    /** Starts an outgoing call. Either a user id or a phone number is required. */
    public void startCall(int targetUserId, String targetPhone, String displayName) {
        if (callId != null) {
            showError("Un appel est deja en cours");
            return;
        }
        if (targetUserId <= 0 && (targetPhone == null || targetPhone.isBlank())) {
            showError("Selectionnez un contact pour l'appel");
            return;
        }
        try {
            audio.prepare();
        } catch (Exception e) {
            showError("Microphone/UDP indisponible: " + friendly(e));
            return;
        }

        final String host = audio.localHost();
        final int port = audio.localPort();
        final int targetId = targetUserId;
        final String phone = targetPhone;
        final String name = displayName == null || displayName.isBlank()
                ? ("Utilisateur " + targetId) : displayName.trim();
        cancelRequested.set(false);

        CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> data = service.startCall(targetId, phone, host, port);
                String newCallId = JsonUtil.getString(data, "callId");
                if (newCallId == null || newCallId.isBlank()) {
                    throw new IllegalStateException("Reponse d'appel invalide");
                }
                if (cancelRequested.get()) {
                    try { service.endCall(newCallId); } catch (Exception ignored) {}
                    audio.stop();
                    return;
                }
                callId = newCallId;
                peerId = targetId;
                peerPhone = phone;
                peerName = name;
                outgoing = true;
                muted = false;
                runOnUi(() -> {
                    CallUi view = ui;
                    if (view != null) view.showOutgoing(peerName);
                });
            } catch (Exception e) {
                audio.stop();
                showError("Appel impossible: " + friendly(e));
            }
        });
    }

    /** Accepts the currently incoming call. */
    public void accept() {
        final String id = callId;
        if (id == null || outgoing || audio.isRunning()) return;
        try {
            audio.prepare();
        } catch (Exception e) {
            showError("Microphone/UDP indisponible: " + friendly(e));
            return;
        }
        final String host = audio.localHost();
        final int port = audio.localPort();

        CompletableFuture.runAsync(() -> {
            try {
                service.acceptCall(id, host, port);
                // The caller's endpoint came with call_incoming.
                if (remoteHost != null && remotePort > 0) {
                    audio.start(remoteHost, remotePort);
                }
                runOnUi(() -> {
                    CallUi view = ui;
                    if (view != null) view.showActive(peerName, muted);
                });
            } catch (Exception e) {
                resetAfterCall();
                showError("Impossible d'accepter l'appel: " + friendly(e));
            }
        });
    }

    /** Rejects an incoming call. */
    public void reject() {
        final String id = callId;
        if (id == null || outgoing) return;
        CompletableFuture.runAsync(() -> {
            try { service.rejectCall(id); } catch (Exception ignored) {}
        });
        resetAfterCall();
    }

    /** Cancels an outgoing call (ringing or active). */
    public void cancelOutgoing() {
        if (callId == null) {
            cancelRequested.set(true);
            resetAfterCall();
            return;
        }
        end();
    }

    /** Ends an active call (or an outgoing ring). */
    public void end() {
        final String id = callId;
        if (id != null) {
            CompletableFuture.runAsync(() -> {
                try { service.endCall(id); } catch (Exception ignored) {}
            });
        }
        resetAfterCall();
    }

    public void toggleMute() {
        if (!audio.isRunning()) return;
        muted = !muted;
        audio.setMuted(muted);
        final boolean current = muted;
        runOnUi(() -> {
            CallUi view = ui;
            if (view != null) view.showActive(peerName, current);
        });
    }

    // --------------------------- server events ---------------------------

    private void onServerEvent(Map<String, Object> msg) {
        if (!"event".equalsIgnoreCase(JsonUtil.getString(msg, "type"))) return;
        String event = JsonUtil.getString(msg, "event");
        if (event == null) return;
        Map<String, Object> data = msg.get("data") instanceof Map
                ? castMap(msg.get("data")) : Collections.emptyMap();

        switch (event) {
            case "call_incoming": handleIncoming(data); break;
            case "call_accepted": handleAccepted(data); break;
            case "call_rejected": handleRejected(data); break;
            case "call_ended": handleEnded(data); break;
            default: break;
        }
    }

    private void handleIncoming(Map<String, Object> data) {
        String incomingId = JsonUtil.getString(data, "callId");
        if (incomingId == null || incomingId.isBlank()) return;
        if (callId != null) {
            // Busy: automatically decline the second call, keep the current one.
            CompletableFuture.runAsync(() -> {
                try { service.rejectCall(incomingId); } catch (Exception ignored) {}
            });
            return;
        }
        callId = incomingId;
        peerId = JsonUtil.getInt(data, "callerId", -1);
        remoteHost = JsonUtil.getString(data, "udpHost");
        remotePort = JsonUtil.getInt(data, "udpPort", -1);
        String pseudo = JsonUtil.getString(data, "callerPseudo");
        peerName = (pseudo == null || pseudo.isBlank()) ? ("Utilisateur " + peerId) : pseudo;
        outgoing = false;
        muted = false;
        runOnUi(() -> {
            CallUi view = ui;
            if (view != null) view.showIncoming(peerName);
        });
    }

    private void handleAccepted(Map<String, Object> data) {
        if (!Objects.equals(JsonUtil.getString(data, "callId"), callId)) return;
        remoteHost = JsonUtil.getString(data, "udpHost");
        remotePort = JsonUtil.getInt(data, "udpPort", -1);
        try {
            audio.start(remoteHost, remotePort);
        } catch (Exception e) {
            resetAfterCall();
            showError("Impossible de demarrer l'audio: " + friendly(e));
            return;
        }
        runOnUi(() -> {
            CallUi view = ui;
            if (view != null) view.showActive(peerName, muted);
        });
    }

    private void handleRejected(Map<String, Object> data) {
        if (!Objects.equals(JsonUtil.getString(data, "callId"), callId)) return;
        resetAfterCall();
        showError("Appel refusé");
    }

    private void handleEnded(Map<String, Object> data) {
        if (!Objects.equals(JsonUtil.getString(data, "callId"), callId)) return;
        resetAfterCall();
        showError("Appel terminé");
    }

    private void onAudioFailure(String message) {
        showError(message);
        end();
    }

    // ----------------------------- helpers -------------------------------

    private void resetAfterCall() {
        audio.stop();
        callId = null;
        peerId = -1;
        peerPhone = null;
        peerName = "";
        remoteHost = null;
        remotePort = -1;
        outgoing = false;
        muted = false;
        cancelRequested.set(false);
        runOnUi(() -> {
            CallUi view = ui;
            if (view != null) view.hide();
        });
    }

    private void showError(String message) {
        runOnUi(() -> {
            CallUi view = ui;
            if (view != null) view.showError(message);
            else System.err.println("[CALL] " + message);
        });
    }

    private static void runOnUi(Runnable r) {
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object o) { return (Map<String, Object>) o; }

    private static String friendly(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}
