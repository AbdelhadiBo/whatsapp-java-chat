package com.whatsapp.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory state for 1:1 audio/video calls.
 *
 * <p>TCP is used only for signaling. Audio and video media travel directly
 * between the two clients over UDP (separate ports), so the registry stores
 * who is calling whom and the UDP endpoints each side advertised.</p>
 */
public class CallRegistry {

    public enum State { RINGING, ACTIVE }

    public static final class CallInfo {
        private final String callId;
        private final int callerId;
        private final int calleeId;
        private final boolean video;
        private volatile State state;
        private volatile String callerHost;
        private volatile int callerAudioPort;
        private volatile int callerVideoPort;
        private volatile String calleeHost;
        private volatile int calleeAudioPort;
        private volatile int calleeVideoPort;

        private CallInfo(String callId, int callerId, int calleeId, boolean video,
                         String callerHost, int callerAudioPort, int callerVideoPort) {
            this.callId = callId;
            this.callerId = callerId;
            this.calleeId = calleeId;
            this.video = video;
            this.state = State.RINGING;
            this.callerHost = callerHost;
            this.callerAudioPort = callerAudioPort;
            this.callerVideoPort = callerVideoPort;
        }

        public String getCallId() { return callId; }
        public int getCallerId() { return callerId; }
        public int getCalleeId() { return calleeId; }
        public boolean isVideo() { return video; }
        public State getState() { return state; }
        public String getCallerHost() { return callerHost; }
        public int getCallerAudioPort() { return callerAudioPort; }
        public int getCallerVideoPort() { return callerVideoPort; }
        public String getCalleeHost() { return calleeHost; }
        public int getCalleeAudioPort() { return calleeAudioPort; }
        public int getCalleeVideoPort() { return calleeVideoPort; }

        // Backward-compatible aliases for the existing audio-only UI.
        public int getCallerPort() { return callerAudioPort; }
        public int getCalleePort() { return calleeAudioPort; }

        public boolean involves(int userId) { return callerId == userId || calleeId == userId; }
        public int otherParty(int userId) { return callerId == userId ? calleeId : callerId; }

        private void accept(String host, int audioPort, int videoPort) {
            this.calleeHost = host;
            this.calleeAudioPort = audioPort;
            this.calleeVideoPort = videoPort;
            this.state = State.ACTIVE;
        }

        private void finish() { this.state = null; }
    }

    public static final class EndedCall {
        private final CallInfo call;
        private final int otherUserId;
        private final String reason;

        private EndedCall(CallInfo call, int otherUserId, String reason) {
            this.call = call;
            this.otherUserId = otherUserId;
            this.reason = reason;
        }

        public CallInfo getCall() { return call; }
        public int getOtherUserId() { return otherUserId; }
        public String getReason() { return reason; }
    }

    private final Map<String, CallInfo> calls = new ConcurrentHashMap<>();

    public synchronized CallInfo start(int callerId, int calleeId, boolean video,
                                       String callerHost, int callerAudioPort, int callerVideoPort) {
        for (CallInfo existing : calls.values()) {
            if (existing.involves(callerId) || existing.involves(calleeId)) {
                throw new IllegalStateException("Un des utilisateurs est deja en appel");
            }
        }
        String callId = UUID.randomUUID().toString();
        CallInfo call = new CallInfo(callId, callerId, calleeId, video, callerHost, callerAudioPort, callerVideoPort);
        calls.put(callId, call);
        return call;
    }

    public synchronized CallInfo get(String callId) {
        return callId == null ? null : calls.get(callId);
    }

    public synchronized CallInfo findForUser(int userId) {
        for (CallInfo call : calls.values()) {
            if (call.involves(userId)) return call;
        }
        return null;
    }

    public synchronized CallInfo accept(String callId, int calleeId,
                                        String calleeHost, int calleeAudioPort, int calleeVideoPort) {
        CallInfo call = require(callId);
        if (call.getState() != State.RINGING) {
            throw new IllegalStateException("L'appel n'est plus en attente");
        }
        if (call.getCalleeId() != calleeId) {
            throw new IllegalArgumentException("Vous n'etes pas le destinataire de cet appel");
        }
        call.accept(calleeHost, calleeAudioPort, calleeVideoPort);
        return call;
    }

    public synchronized CallInfo reject(String callId, int calleeId) {
        CallInfo call = require(callId);
        if (call.getState() != State.RINGING) {
            throw new IllegalStateException("L'appel n'est plus en attente");
        }
        if (call.getCalleeId() != calleeId) {
            throw new IllegalArgumentException("Vous n'etes pas le destinataire de cet appel");
        }
        calls.remove(callId);
        call.finish();
        return call;
    }

    public synchronized CallInfo end(String callId, int userId) {
        CallInfo call = require(callId);
        if (!call.involves(userId)) {
            throw new IllegalArgumentException("Cet appel ne vous concerne pas");
        }
        calls.remove(callId);
        call.finish();
        return call;
    }

    public synchronized List<EndedCall> endAllForUser(int userId) {
        List<EndedCall> ended = new ArrayList<>();
        for (CallInfo call : new ArrayList<>(calls.values())) {
            if (call.involves(userId)) {
                calls.remove(call.getCallId());
                call.finish();
                ended.add(new EndedCall(call, call.otherParty(userId), "disconnected"));
            }
        }
        return ended;
    }

    private CallInfo require(String callId) {
        CallInfo call = callId == null ? null : calls.get(callId);
        if (call == null) throw new IllegalArgumentException("Appel introuvable: " + callId);
        return call;
    }
}
