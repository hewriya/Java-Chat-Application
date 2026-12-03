package com.chatapp.server;

import org.glassfish.tyrus.server.Server;

import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * Starts the chat server on ws://localhost:8080/ws/chat
 *
 * Optional settings (environment variables or -D options):
 *   CHAT_HOST  (default localhost; use 0.0.0.0 to accept other computers on your network)
 *   CHAT_PORT  (default 8080)
 *
 * No keystore / certificate is needed here. If you want people on the internet
 * to connect securely (wss://), put ngrok (or any TLS proxy) in front of this
 * server: it handles the encryption and forwards plain ws:// to this program.
 */
public class ChatServer {

    private static String setting(String name, String def) {
        String v = System.getProperty("chat." + name.toLowerCase());
        if (v == null || v.isEmpty()) v = System.getenv("CHAT_" + name);
        return (v == null || v.isEmpty()) ? def : v;
    }

    public static void main(String[] args) throws Exception {
        String host = setting("HOST", "localhost");
        int port = Integer.parseInt(setting("PORT", "8080"));

        try {
            ChatDatabase.init();
            System.out.println("Database connection OK");
        } catch (SQLException e) {
            System.err.println("Could not connect to MySQL: " + e.getMessage());
            System.err.println("Check that MySQL is running and that the URL / user / password");
            System.err.println("at the top of ChatDatabase.java are correct.");
            return;
        }

        // Tyrus rejects incoming messages bigger than ~4MB by default,
        // which would kill the connection when someone sends a 10MB file.
        Map<String, Object> props = new HashMap<>();
        props.put("org.glassfish.tyrus.incomingBufferSize", ChatEndpoint.MAX_FILE_SIZE + 64 * 1024);

        Server server = new Server(host, port, "/ws", props, ChatEndpoint.class);
        try {
            server.start();
            System.out.println("Chat server running at ws://" + host + ":" + port + "/ws/chat");
            System.out.println("Press Enter to stop.");
            if (System.in.read() == -1) {
                Thread.currentThread().join(); // no console attached: just keep running
            }
        } finally {
            server.stop();
        }
    }
}
