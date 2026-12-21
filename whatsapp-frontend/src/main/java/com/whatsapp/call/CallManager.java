package com.whatsapp.call;

import com.whatsapp.service.FrontendService;
import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import javafx.application.Platform;
import javafx.scene.image.Image;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Owns signaling/UI state for one 1:1 audio or video call.
 *
 * <p>Signaling is TCP JSON via the existing backend. Audio and video media are
 * sent directly over UDP.</p>
 */
public final class CallManager {

    private static final CallManager INSTANCE = new CallManager();

    private final FrontendService service = new FrontendService();
    private final AudioCallManager audio = new AudioCallManager(this::onAudioFailure);
    private final VideoCallManager video = new VideoCallManager(
            this::onLocalVideoFrame,
            this::onRemoteVideoFrame,
            this::onVideoFailure);
    private final AtomicBoolean cancelRequested = new AtomicBoolean(false);

    private volatile CallUi ui;
    private volatile String callId;
    private volatile int peerId = -1;
    private volatile String peerPhone;
    private volatile String peerName = "";
    private volatile String remoteHost;
    private volatile int remoteAudioPort = -1;
    private volatile int remoteVideoPort = -1;
    private volatile boolean outgoing;
    private volatile boolean muted;
    private volatile boolean videoEnabled; // call type
    private volatile boolean cameraEnabled = true;

    private CallManager() {
        Session.get().client().addEventListener(this::onServerEvent);
        Session.get().client().addDisconnectListener(this::resetAfterCall);
    }

    public static CallManager get() { return INSTANCE; }

    /** Called by the app shell once its call overlay exists. */
    public void bind(CallUi view) {
        this.ui = view;
        if (view == null || callId == null) return;
        runOnUi(() -> {
            CallUi v = ui;
            if (v == null) return;
            if (audio.isRunning() || video.isRunning()) {
                v.showActive(peerName, videoEnabled, muted, cameraEnabled);
            } else if (outgoing) {
                v.showOutgoing(peerName, videoEnabled);
            } else {
                v.showIncoming(peerName, videoEnabled);
            }
        });
    }

    public void startAudioCall(int targetUserId, String targetPhone, String displayName) {
        startCallInternal(targetUserId, targetPhone, displayName, false);
    }

    public void startVideoCall(int targetUserId, String targetPhone, String displayName) {
        startCallInternal(targetUserId, targetPhone, displayName, true);
    }

    /**
     * Backward-compatible audio start used by existing code paths.
     */
    public void startCall(int targetUserId, String targetPhone, String displayName) {
        startAudioCall(targetUserId, targetPhone, displayName);
    }

    private void startCallInternal(int targetUserId, String targetPhone, String displayName, boolean videoCall) {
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
            if (videoCall) video.prepare();
        } catch (Exception e) {
            audio.stop();
            video.stop();
            showError((videoCall ? "Camera/Micro/UDP indisponible: " : "Microphone/UDP indisponible: ") + friendly(e));
            return;
        }

        final String host = audio.localHost();
        final int audioPort = audio.localPort();
        final int videoPort = videoCall ? video.localPort() : -1;
        final int targetId = targetUserId;
        final String phone = targetPhone;
        final String name = displayName == null || displayName.isBlank()
                ? ("Utilisateur " + targetId) : displayName.trim();
        cancelRequested.set(false);

        CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> data = service.startCall(targetId, phone, host, audioPort, videoPort, videoCall);
                String newCallId = JsonUtil.getString(data, "callId");
                if (newCallId == null || newCallId.isBlank()) {
                    throw new IllegalStateException("Reponse d'appel invalide");
                }
                if (cancelRequested.get()) {
                    try { service.endCall(newCallId); } catch (Exception ignored) {}
                    audio.stop();
                    video.stop();
                    return;
                }
                callId = newCallId;
                peerId = targetId;
                peerPhone = phone;
                peerName = name;
                outgoing = true;
                muted = false;
                videoEnabled = videoCall;
                cameraEnabled = true;
                remoteHost = null;
                remoteAudioPort = -1;
                remoteVideoPort = -1;
                runOnUi(() -> {
                    CallUi v = ui;
                    if (v != null) v.showOutgoing(peerName, videoEnabled);
                });
            } catch (Exception e) {
                audio.stop();
                video.stop();
                showError("Appel impossible: " + friendly(e));
            }
        });
    }

    /** Accepts the currently incoming call. */
    public void accept() {
        final String id = callId;
        if (id == null || outgoing || audio.isRunning() || video.isRunning()) return;
        final boolean wantsVideo = videoEnabled;
        try {
            audio.prepare();
            if (wantsVideo) video.prepare();
        } catch (Exception e) {
            audio.stop();
            video.stop();
            showError("Peripherique/UDP indisponible: " + friendly(e));
            return;
        }
        final String host = audio.localHost();
        final int audioPort = audio.localPort();
        final int videoPort = wantsVideo ? video.localPort() : -1;
        final String hostSnapshot = remoteHost;
        final int remoteAudio = remoteAudioPort;
        final int remoteVideo = remoteVideoPort;

        CompletableFuture.runAsync(() -> {
            try {
                service.acceptCall(id, host, audioPort, videoPort, wantsVideo);
                startMedia(hostSnapshot, remoteAudio, remoteVideo, wantsVideo);
                runOnUi(() -> {
                    CallUi v = ui;
                    if (v != null) v.showActive(peerName, wantsVideo, muted, cameraEnabled);
                });
            } catch (Exception e) {
                resetAfterCall();
                showError("Impossible d'accepter l'appel: " + friendly(e));
            }
        });
    }

    public void reject() {
        final String id = callId;
        if (id == null || outgoing) return;
        CompletableFuture.runAsync(() -> {
            try { service.rejectCall(id); } catch (Exception ignored) {}
        });
        resetAfterCall();
    }

    public void cancelOutgoing() {
        if (callId == null) {
            cancelRequested.set(true);
            resetAfterCall();
            return;
        }
        end();
    }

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
        // Mute toggles microphone capture/transmission only (remote audio keeps playing).
        if (callId == null) return;
        muted = !muted;
        audio.setMuted(muted);
        final boolean currentMuted = muted;
        final boolean currentCamera = cameraEnabled;
        final boolean currentVideo = videoEnabled;
        final boolean active = audio.isRunning() || video.isRunning();
        runOnUi(() -> {
            CallUi v = ui;
            if (v == null) return;
            if (active) v.showActive(peerName, currentVideo, currentMuted, currentCamera);
        });
    }

    public void toggleCamera() {
        // Camera toggles local capture/transmission only (remote video keeps rendering).
        if (!videoEnabled || callId == null) return;
        cameraEnabled = !cameraEnabled;
        video.setCameraEnabled(cameraEnabled);
        final boolean currentMuted = muted;
        final boolean currentCamera = cameraEnabled;
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.showActive(peerName, true, currentMuted, currentCamera);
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
            CompletableFuture.runAsync(() -> {
                try { service.rejectCall(incomingId); } catch (Exception ignored) {}
            });
            return;
        }
        callId = incomingId;
        peerId = JsonUtil.getInt(data, "callerId", -1);
        remoteHost = JsonUtil.getString(data, "udpHost");
        remoteAudioPort = firstInt(data, -1, "audioUdpPort", "udpPort");
        remoteVideoPort = JsonUtil.getInt(data, "videoUdpPort", -1);
        videoEnabled = JsonUtil.getBoolean(data, "video", remoteVideoPort > 0);
        String pseudo = JsonUtil.getString(data, "callerPseudo");
        peerName = (pseudo == null || pseudo.isBlank()) ? ("Utilisateur " + peerId) : pseudo;
        outgoing = false;
        muted = false;
        cameraEnabled = true;
        if (videoEnabled) {
            // Warm up camera asynchronously while the user decides to accept/reject.
            try { video.warmupCameraAsync(); } catch (Exception ignored) {}
        }
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.showIncoming(peerName, videoEnabled);
        });
    }

    private void handleAccepted(Map<String, Object> data) {
        if (!Objects.equals(JsonUtil.getString(data, "callId"), callId)) return;
        remoteHost = JsonUtil.getString(data, "udpHost");
        remoteAudioPort = firstInt(data, -1, "audioUdpPort", "udpPort");
        remoteVideoPort = JsonUtil.getInt(data, "videoUdpPort", -1);
        final boolean wantsVideo = JsonUtil.getBoolean(data, "video", videoEnabled);
        final String host = remoteHost;
        final int aPort = remoteAudioPort;
        final int vPort = remoteVideoPort;
        final String expectedCallId = callId;
        // Start media off the TCP reader thread (camera/audio open can block).
        CompletableFuture.runAsync(() -> {
            try {
                startMedia(host, aPort, vPort, wantsVideo);
                if (!Objects.equals(expectedCallId, callId)) {
                    audio.stop();
                    video.stop();
                    return;
                }
            } catch (Exception e) {
                if (Objects.equals(expectedCallId, callId)) {
                    resetAfterCall();
                    showError("Impossible de demarrer l'appel: " + friendly(e));
                }
                return;
            }
            runOnUi(() -> {
                CallUi v = ui;
                if (v != null && Objects.equals(expectedCallId, callId)) {
                    v.showActive(peerName, wantsVideo, muted, cameraEnabled);
                }
            });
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

    private void startMedia(String host, int audioPort, int videoPort, boolean wantsVideo) throws Exception {
        if (host == null || host.isBlank()) throw new IllegalArgumentException("Adresse distante manquante");
        audio.start(host, audioPort);
        if (wantsVideo) {
            if (videoPort < 1 || videoPort > 65535) {
                throw new IllegalArgumentException("Port video distant invalide");
            }
            video.start(host, videoPort);
            video.setCameraEnabled(cameraEnabled);
        }
    }

    private void onLocalVideoFrame(Image image) {
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.showLocalVideo(image);
        });
    }

    private void onRemoteVideoFrame(Image image) {
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.showRemoteVideo(image);
        });
    }

    private void onAudioFailure(String message) {
        showError(message);
        end();
    }

    private void onVideoFailure(String message) {
        showError(message);
        end();
    }

    // ----------------------------- helpers -------------------------------

    private void resetAfterCall() {
        audio.stop();
        video.stop();
        callId = null;
        peerId = -1;
        peerPhone = null;
        peerName = "";
        remoteHost = null;
        remoteAudioPort = -1;
        remoteVideoPort = -1;
        outgoing = false;
        muted = false;
        videoEnabled = false;
        cameraEnabled = true;
        cancelRequested.set(false);
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.hide();
        });
    }

    private void showError(String message) {
        runOnUi(() -> {
            CallUi v = ui;
            if (v != null) v.showError(message);
            else System.err.println("[CALL] " + message);
        });
    }

    private static void runOnUi(Runnable r) {
        if (Platform.isFxApplicationThread()) r.run();
        else Platform.runLater(r);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object o) { return (Map<String, Object>) o; }

    private static int firstInt(Map<String, Object> data, int def, String... keys) {
        for (String key : keys) {
            if (data.containsKey(key) && data.get(key) != null) {
                Object v = data.get(key);
                if (v instanceof Number) return ((Number) v).intValue();
                try { return Integer.parseInt(String.valueOf(v)); } catch (Exception ignored) {}
            }
        }
        return def;
    }

    private static String friendly(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) t = t.getCause();
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }
}