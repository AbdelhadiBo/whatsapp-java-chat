package com.whatsapp.client;



public class ConnectionTest {

    public static void main(String[] args) {

        ChatClient client = new ChatClient();

        try {
            client.connect("localhost", 5000);

            client.sendMessage("Hello from JavaFX frontend!");

            System.out.println("Message sent successfully!");

            client.disconnect();

        } catch (Exception e) {
            System.out.println("Connection failed!");
            e.printStackTrace();
        }
    }
}
