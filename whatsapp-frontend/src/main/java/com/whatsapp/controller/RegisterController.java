package com.whatsapp.controller;

import com.whatsapp.session.Session;
import com.whatsapp.util.JsonUtil;
import com.whatsapp.view.UiUtil;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

public class RegisterController {
    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_PORT = 5000;

    public void register(String phone, String pseudo, String password, String confirm,
                         Runnable onStart, Runnable onFinally,
                         Consumer<String> onError, Runnable onSuccess) {
        String p = phone == null ? "" : phone.trim();
        String u = pseudo == null ? "" : pseudo.trim();
        String pass = password == null ? "" : password;
        String conf = confirm == null ? "" : confirm;

        if (p.isEmpty() || u.isEmpty() || pass.isEmpty() || conf.isEmpty()) {
            onError.accept("Please fill in all fields.");
            return;
        }
        if (p.length() < 6) {
            onError.accept("Phone number looks too short.");
            return;
        }
        if (pass.length() < 4) {
            onError.accept("Password must be at least 4 characters.");
            return;
        }
        if (!pass.equals(conf)) {
            onError.accept("Passwords do not match.");
            return;
        }

        onStart.run();
        UiUtil.runAsync(() -> {
            try {
                ensureConnected();
                Map<String, Object> req = new LinkedHashMap<>();
                req.put("action", "register");
                req.put("numeroTel", p);
                req.put("pseudo", u);
                req.put("password", pass);
                return Session.get().client().sendRequest(req).join();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }, resp -> {
            onFinally.run();
            String status = JsonUtil.getString(resp, "status");
            if ("ok".equalsIgnoreCase(status)) {
                onSuccess.run();
            } else {
                String msg = JsonUtil.getString(resp, "message");
                onError.accept(msg != null ? msg : "Registration failed.");
            }
        }, err -> {
            onFinally.run();
            Throwable cause = LoginController.unwrap(err);
            onError.accept(LoginController.friendlyMessage(cause));
        });
    }

    private void ensureConnected() throws IOException {
        if (!Session.get().client().isConnected()) {
            Session.get().client().connect(DEFAULT_HOST, DEFAULT_PORT);
        }
    }
}
