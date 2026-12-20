package com.whatsapp;

import com.whatsapp.server.ChatServer;

public class Main {
    public static void main(String[] args) throws Exception {
        ChatServer server = new ChatServer(5000);
        server.start();
    }
}