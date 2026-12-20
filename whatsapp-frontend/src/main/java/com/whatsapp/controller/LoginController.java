package com.whatsapp.controller;

import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import com.whatsapp.view.MainShellView;
import com.whatsapp.view.SceneNavigator;
import com.whatsapp.view.UiUtil;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public class LoginController {
    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 5000;

    public void login(String phone, String password, Runnable onStart, Runnable onFinally,
                      java.util.function.Consumer<String> onError) {
        String p = phone == null ? "" : phone.trim();
        String pass = password == null ? "" : password;
        if (p.isEmpty() || pass.isEmpty()) {
            onError.accept("Please enter your phone number and password.");
            return;
        }
        onStart.run();
        UiUtil.runAsync(() -> {
            try {
                ensureConnected();
                Map<String, Object> req = new LinkedHashMap<>();
                req.put("action", "login");
                req.put("numeroTel", p);
                req.put("password", pass);
                Map<String, Object> resp = Session.get().client().sendRequest(req).join();
                return resp;
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, resp -> {
            onFinally.run();
            handleLoginResponse(resp, onError);
        }, err -> {
            onFinally.run();
            Throwable cause = unwrap(err);
            onError.accept(friendlyMessage(cause));
        });
    }

    private void handleLoginResponse(Map<String, Object> resp, java.util.function.Consumer<String> onError) {
        String status = JsonUtil.getString(resp, "status");
        if (!"ok".equalsIgnoreCase(status)) {
            onError.accept(JsonUtil.getString(resp, "message") != null
                    ? JsonUtil.getString(resp, "message")
                    : "Login failed.");
            return;
        }
        Object dataObj = resp.get("data");
        Map<String, Object> data = (dataObj instanceof Map) ? (Map<String, Object>) dataObj : new LinkedHashMap<>();
        Object userObj = data.get("user");
        if (userObj instanceof Map) {
            Session.get().setCurrentUser((Map<String, Object>) userObj);
        } else {
            // fallback: maybe data is the user
            Session.get().setCurrentUser(data);
        }
        MainShellView shell = new MainShellView();
        SceneNavigator.setRoot(shell, "WhatsApp");
    }

    public void ensureConnected() throws IOException {
        if (!Session.get().client().isConnected()) {
            Session.get().client().connect(DEFAULT_HOST, DEFAULT_PORT);
        }
    }

    public static Throwable unwrap(Throwable t) {
        if (t == null) return null;
        if (t.getCause() != null && (t instanceof RuntimeException || t instanceof java.util.concurrent.CompletionException)) {
            return unwrap(t.getCause());
        }
        return t;
    }

    public static String friendlyMessage(Throwable t) {
        if (t == null) return "Unknown error.";
        String msg = t.getMessage() == null ? "" : t.getMessage();
        if (t instanceof java.net.ConnectException || msg.toLowerCase().contains("connection refused")) {
            return "Cannot connect to backend server on localhost:5000. Start the backend first.";
        }
        if (msg.toLowerCase().contains("timed out")) {
            return "Server did not respond in time. Check that the backend is running.";
        }
        if (msg.isBlank()) return t.getClass().getSimpleName();
        return msg;
    }
}
