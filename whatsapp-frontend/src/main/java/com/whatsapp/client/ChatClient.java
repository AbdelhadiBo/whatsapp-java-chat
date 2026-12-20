package com.whatsapp.client;

import com.whatsapp.util.JsonUtil;

import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * TCP JSON-line client.
 * - Sends requests: {"action":..., "requestId":..., ...}
 * - Receives responses/events as one JSON object per line.
 */
public class ChatClient {

    private Socket socket;
    private BufferedReader input;
    private BufferedWriter output;
    private volatile boolean running;
    private Thread readerThread;

    private final AtomicInteger requestSeq = new AtomicInteger(1);
    private final ConcurrentHashMap<String, CompletableFuture<Map<String, Object>>> pendingById = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<CompletableFuture<Map<String, Object>>> pendingQueue = new ConcurrentLinkedQueue<>();
    private final CopyOnWriteArrayList<Consumer<Map<String, Object>>> eventListeners = new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<Runnable> disconnectListeners = new CopyOnWriteArrayList<>();

    public synchronized void connect(String host, int port) throws IOException {
        if (isConnected()) return;
        socket = new Socket(host, port);
        socket.setTcpNoDelay(true);
        input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        output = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
        running = true;
        readerThread = new Thread(this::readLoop, "chat-client-reader");
        readerThread.setDaemon(true);
        readerThread.start();
        System.out.println("[CLIENT] Connected to " + host + ":" + port);
    }

    public boolean isConnected() {
        return socket != null && socket.isConnected() && !socket.isClosed() && running;
    }

    private void readLoop() {
        try {
            String line;
            while (running && (line = input.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                final Map<String, Object> msg = JsonUtil.parseObject(line);
                handleIncoming(msg);
            }
        } catch (IOException e) {
            if (running) {
                System.out.println("[CLIENT] Connection lost: " + e.getMessage());
            }
        } finally {
            running = false;
            failPending(new IOException("Disconnected from server"));
            for (Runnable r : disconnectListeners) {
                try { r.run(); } catch (Exception ignored) {}
            }
        }
    }

    private void handleIncoming(Map<String, Object> msg) {
        String type = JsonUtil.getString(msg, "type");
        if ("response".equalsIgnoreCase(type)) {
            String requestId = JsonUtil.getString(msg, "requestId");
            CompletableFuture<Map<String, Object>> f = null;
            if (requestId != null) {
                f = pendingById.remove(requestId);
                if (f != null) pendingQueue.remove(f);
            }
            if (f == null) {
                // Backend may not echo requestId: complete oldest pending response.
                f = pendingQueue.poll();
                if (f != null) {
                    final CompletableFuture<Map<String, Object>> matched = f;
                    pendingById.entrySet().removeIf(e -> e.getValue() == matched);
                }
            }
            if (f != null) {
                f.complete(msg);
                return;
            }
            // no pending request (unsolicited response) -> treat as event
        }
        // events / hello / presence / push notifications
        for (Consumer<Map<String, Object>> l : eventListeners) {
            try { l.accept(msg); } catch (Exception ignored) {}
        }
    }

    public CompletableFuture<Map<String, Object>> sendRequest(Map<String, Object> payload) {
        String requestId = "r-" + requestSeq.getAndIncrement();
        payload.put("requestId", requestId);
        CompletableFuture<Map<String, Object>> future = new CompletableFuture<>();
        pendingById.put(requestId, future);
        pendingQueue.add(future);

        // timeout guard
        future.orTimeout(15, TimeUnit.SECONDS).whenComplete((res, err) -> {
            pendingById.remove(requestId);
            pendingQueue.remove(future);
        });

        try {
            sendRaw(JsonUtil.toJson(payload));
        } catch (IOException e) {
            pendingById.remove(requestId);
            pendingQueue.remove(future);
            future.completeExceptionally(e);
        }
        return future;
    }

    public synchronized void sendRaw(String jsonLine) throws IOException {
        if (!isConnected()) throw new IOException("Not connected");
        output.write(jsonLine);
        output.write("\n");
        output.flush();
    }

    /** Legacy simple send (kept for compatibility). */
    public void sendMessage(String message) {
        try {
            sendRaw(message);
        } catch (IOException e) {
            System.out.println("Send error: " + e.getMessage());
        }
    }

    /** Legacy blocking receive (kept for compatibility; prefer async API). */
    public String receiveMessage() throws IOException {
        if (input == null) return null;
        return input.readLine();
    }

    public void addEventListener(Consumer<Map<String, Object>> listener) {
        if (listener != null) eventListeners.add(listener);
    }

    public void addDisconnectListener(Runnable listener) {
        if (listener != null) disconnectListeners.add(listener);
    }

    public synchronized void disconnect() {
        running = false;
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        socket = null;
        failPending(new IOException("Client disconnected"));
    }

    private void failPending(Exception ex) {
        for (Map.Entry<String, CompletableFuture<Map<String, Object>>> e : pendingById.entrySet()) {
            e.getValue().completeExceptionally(ex);
        }
        pendingById.clear();
        pendingQueue.clear();
    }
}
