package com.whatsapp.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory state for 1:1 audio calls.
 *
 * <p>The TCP connection is used only for signaling (start / accept / reject /
 * end). The actual audio travels directly between the two clients over UDP,
 * so the registry only stores who is calling whom and the UDP endpoint each
 * side advertised.</p>
 */
public class CallRegistry {

    public enum State { RINGING, ACTIVE }

    /** A single call. All mutators are guarded by the registry monitor. */
    public static final class CallInfo {
        private final String callId;
        private final int callerId;
        private final int calleeId;
        private volatile State state;
        private volatile String callerHost;
        private volatile int callerPort;
        private volatile String calleeHost;
        private volatile int calleePort;

        private CallInfo(String callId, int callerId, int calleeId,
                         String callerHost, int callerPort) {
            this.callId = callId;
            this.callerId = callerId;
            this.calleeId = calleeId;
            this.state = State.RINGING;
            this.callerHost = callerHost;
            this.callerPort = callerPort;
        }

        public String getCallId() { return callId; }
        public int getCallerId() { return callerId; }
        public int getCalleeId() { return calleeId; }
        public State getState() { return state; }
        public String getCallerHost() { return callerHost; }
        public int getCallerPort() { return callerPort; }
        public String getCalleeHost() { return calleeHost; }
        public int getCalleePort() { return calleePort; }

        public boolean involves(int userId) { return callerId == userId || calleeId == userId; }
        public int otherParty(int userId) { return callerId == userId ? calleeId : callerId; }

        private void accept(String host, int port) {
            this.calleeHost = host;
            this.calleePort = port;
            this.state = State.ACTIVE;
        }

        private void finish() { this.state = null; }
    }

    /** Result of cleaning up calls when a user disconnects. */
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

    /**
     * Creates a ringing call. Throws if either party already has a call in
     * progress (ringing or active).
     */
    public synchronized CallInfo start(int callerId, int calleeId,
                                       String callerHost, int callerPort) {
        for (CallInfo existing : calls.values()) {
            if (existing.involves(callerId) || existing.involves(calleeId)) {
                throw new IllegalStateException("Un des utilisateurs est deja en appel");
            }
        }
        String callId = UUID.randomUUID().toString();
        CallInfo call = new CallInfo(callId, callerId, calleeId, callerHost, callerPort);
        calls.put(callId, call);
        return call;
    }

    public synchronized CallInfo get(String callId) {
        return callId == null ? null : calls.get(callId);
    }

    /** Returns the current call for a user, if any. */
    public synchronized CallInfo findForUser(int userId) {
        for (CallInfo call : calls.values()) {
            if (call.involves(userId)) return call;
        }
        return null;
    }

    /** Marks a ringing call as active. Only the callee may do this. */
    public synchronized CallInfo accept(String callId, int calleeId,
                                         String calleeHost, int calleePort) {
        CallInfo call = require(callId);
        if (call.getState() != State.RINGING) {
            throw new IllegalStateException("L'appel n'est plus en attente");
        }
        if (call.getCalleeId() != calleeId) {
            throw new IllegalArgumentException("Vous n'etes pas le destinataire de cet appel");
        }
        call.accept(calleeHost, calleePort);
        return call;
    }

    /** Removes a ringing call. Only the callee may reject it. */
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

    /** Ends a ringing or active call. Either party may do this. */
    public synchronized CallInfo end(String callId, int userId) {
        CallInfo call = require(callId);
        if (!call.involves(userId)) {
            throw new IllegalArgumentException("Cet appel ne vous concerne pas");
        }
        calls.remove(callId);
        call.finish();
        return call;
    }

    /**
     * Ends every call involving a user (used on disconnect / logout).
     * The caller is told which peers must receive a call_ended event.
     */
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
