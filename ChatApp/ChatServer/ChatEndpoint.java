package com.chatapp.server;

import javax.websocket.CloseReason;
import javax.websocket.OnClose;
import javax.websocket.OnError;
import javax.websocket.OnMessage;
import javax.websocket.OnOpen;
import javax.websocket.Session;
import javax.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The chat protocol (client -> server):
 *   SIGNUP:username:password      LOGIN:username:password
 *   PRIVATE:sender:recipient:text:messageId:clientTime
 *   FILE:recipient:filename:size:clientTransferId   (then ONE binary message with the bytes)
 *   HISTORY_REQUEST:otherUser
 *   FILES_REQUEST:otherUser
 *   DOWNLOAD_FILE:fileId
 *   PROFILE_REQUEST
 *
 * (server -> client):
 *   LOGIN_OK / LOGIN_FAILED:reason
 *   USERLIST:name:online,name:online,...
 *   PRIVATE:sender:recipient:text:messageId:serverTime
 *   ACK:messageId:recipient:serverTime:DELIVERED|STORED     NACK:messageId:reason
 *   READY_TO_RECEIVE_FILE   FILEACK:clientTransferId:fileId:serverTime
 *   FILE_NOTICE:sender:filename:fileId:size:serverTime
 *   FILES_RESPONSE:otherUser:entry|entry...   HISTORY_RESPONSE:otherUser:entry|entry...
 *   FILE_METADATA:filename:fileId   (then ONE binary message)
 *   PROFILE:name:createdMillis:messagesSent   ERROR:text
 *
 * Every field is URL-encoded, see {@link Protocol}.
 */
@ServerEndpoint("/chat")
public class ChatEndpoint {

    static final int MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
    private static final int MAX_MESSAGE_LENGTH = 4000;
    private static final Pattern USERNAME = Pattern.compile("^[\\p{L}\\p{N}_.-]{1,30}$");
    private static final int MIN_PASSWORD = 6;
    private static final int MAX_PASSWORD = 100;
    private static final int MAX_LOGIN_ATTEMPTS = 5; // per connection

    /** session -> logged-in username */
    private static final Map<Session, String> usernames = new ConcurrentHashMap<>();
    /** username -> session (the one that currently owns the name) */
    private static final Map<String, Session> userSessions = new ConcurrentHashMap<>();
    /** upload announced with FILE: and waiting for its binary message */
    private static final Map<Session, PendingUpload> pendingUploads = new ConcurrentHashMap<>();

    private static final Object LOGIN_LOCK = new Object();
    private static final String DUMMY_HASH = PasswordUtil.hash("dummy-password");
    private static final int MAX_FAILS_PER_USER = 10;
    private static final long LOCK_MILLIS = 5 * 60 * 1000L;
    /** username -> {failed attempts, locked-until time}: stops password guessing across many connections */
    private static final Map<String, long[]> userFailures = new ConcurrentHashMap<>();
    /** wrong-password counter for each connection */
    private static final Map<Session, Integer> failedLogins = new ConcurrentHashMap<>();

    private static class PendingUpload {
        final String recipient;
        final String filename;
        final int size;
        final String clientId;

        PendingUpload(String recipient, String filename, int size, String clientId) {
            this.recipient = recipient;
            this.filename = filename;
            this.size = size;
            this.clientId = clientId;
        }
    }

    // ------------------------------------------------------------ lifecycle

    @OnOpen
    public void onOpen(Session session) {
        session.setMaxBinaryMessageBufferSize(MAX_FILE_SIZE + 8192);
        session.setMaxTextMessageBufferSize(1024 * 1024);
    }

    @OnClose
    public void onClose(Session session) {
        cleanup(session);
    }

    @OnError
    public void onError(Session session, Throwable throwable) {
        System.err.println("WebSocket error (" + usernames.get(session) + "): " + throwable);
        cleanup(session);
    }

    private void cleanup(Session session) {
        String name = usernames.remove(session);
        pendingUploads.remove(session);
        failedLogins.remove(session);
        // Only mark the user offline if THIS session still owned the name
        // (it may already have been taken over by a newer login).
        if (name != null && userSessions.remove(name, session)) {
            try {
                ChatDatabase.updateUserStatus(name, false);
            } catch (SQLException e) {
                e.printStackTrace();
            }
            broadcastUserList();
        }
    }

    // ----------------------------------------------------------- text messages

    @OnMessage
    public void onText(String message, Session session) {
        try {
            int i = message.indexOf(':');
            String cmd = i < 0 ? message : message.substring(0, i);
            String data = i < 0 ? "" : message.substring(i + 1);

            if (cmd.equals("LOGIN") || cmd.equals("SIGNUP")) {
                authenticate(session, cmd.equals("SIGNUP"), data);
                return;
            }

            String me = usernames.get(session);
            if (me == null) {
                send(session, Protocol.build("ERROR", "Please log in first"));
                return;
            }

            switch (cmd) {
                case "PRIVATE":
                    handlePrivate(me, session, data);
                    break;
                case "FILE":
                    handleFileStart(me, session, data);
                    break;
                case "HISTORY_REQUEST":
                    handleHistory(me, session, data);
                    break;
                case "FILES_REQUEST":
                    handleFilesRequest(me, session, data);
                    break;
                case "DOWNLOAD_FILE":
                    handleDownload(me, session, data);
                    break;
                case "PROFILE_REQUEST":
                    handleProfile(me, session);
                    break;
                default:
                    send(session, Protocol.build("ERROR", "Unknown command"));
            }
        } catch (Exception e) {
            // A bad message must never drop the connection.
            e.printStackTrace();
            send(session, Protocol.build("ERROR", "Server could not process that request"));
        }
    }

    /** Handles LOGIN and SIGNUP. */
    private void authenticate(Session session, boolean signup, String data) throws SQLException {
        if (usernames.containsKey(session)) return; // already logged in

        String[] f = Protocol.fields(data, 2); // username, password
        if (f == null) {
            loginFailed(session, "Malformed request", false);
            return;
        }
        String name = f[0].trim();
        String password = f[1];

        if (!USERNAME.matcher(name).matches()) {
            loginFailed(session, "Username must be 1-30 letters, digits, '_', '.' or '-'", false);
            return;
        }

        if (signup) {
            if (password.length() < MIN_PASSWORD || password.length() > MAX_PASSWORD) {
                loginFailed(session, "Password must be " + MIN_PASSWORD + "-" + MAX_PASSWORD + " characters", false);
                return;
            }
            if (!ChatDatabase.createAccount(name, PasswordUtil.hash(password))) {
                loginFailed(session, "That username is already taken", false);
                return;
            }
        } else {
            long[] fails = userFailures.get(name);
            if (fails != null && fails[1] > System.currentTimeMillis()) {
                loginFailed(session, "Too many failed attempts for this user. Try again in a few minutes.", false);
                return;
            }
            String stored = ChatDatabase.getPasswordHash(name);
            // Always do the (slow) hash work so timing does not reveal whether the user exists.
            boolean ok = PasswordUtil.verify(password, stored != null ? stored : DUMMY_HASH);
            if (stored == null || !ok) {
                recordFailure(name);
                loginFailed(session, "Invalid username or password", true);
                return;
            }
            userFailures.remove(name);
        }
        failedLogins.remove(session);
        startSession(session, name);
    }

    private static void recordFailure(String name) {
        long[] f = userFailures.computeIfAbsent(name, k -> new long[2]);
        synchronized (f) {
            if (f[1] != 0 && f[1] <= System.currentTimeMillis()) { // an old lock has expired
                f[0] = 0;
                f[1] = 0;
            }
            if (++f[0] >= MAX_FAILS_PER_USER) {
                f[0] = 0;
                f[1] = System.currentTimeMillis() + LOCK_MILLIS;
            }
        }
    }

    private void loginFailed(Session session, String reason, boolean countAttempt) {
        send(session, Protocol.build("LOGIN_FAILED", reason));
        if (countAttempt) {
            int n = failedLogins.merge(session, 1, Integer::sum);
            if (n >= MAX_LOGIN_ATTEMPTS) {
                try {
                    session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "Too many failed logins"));
                } catch (IOException ignored) {
                    // already gone
                }
            }
        }
    }

    /** The user is authenticated: register the session and send the initial data. */
    private void startSession(Session session, String name) throws SQLException {
        Session old;
        synchronized (LOGIN_LOCK) {
            old = userSessions.put(name, session);
            usernames.put(session, name);
        }
        if (old != null && old != session) {
            // Same name logged in somewhere else: the newest login wins.
            usernames.remove(old);
            pendingUploads.remove(old);
            send(old, Protocol.build("ERROR", "You logged in from another window"));
            try {
                old.close(new CloseReason(CloseReason.CloseCodes.NORMAL_CLOSURE, "REPLACED"));
            } catch (IOException ignored) {
                // already gone
            }
        }

        ChatDatabase.updateUserStatus(name, true);
        send(session, "LOGIN_OK");
        broadcastUserList();
        deliverPendingMessages(name, session);
    }

    private void handlePrivate(String me, Session session, String data) throws SQLException {
        String[] f = Protocol.fields(data, 5); // sender, recipient, text, id, clientTime
        if (f == null) {
            send(session, Protocol.build("ERROR", "Malformed message"));
            return;
        }
        String recipient = f[1];
        String content = f[2].trim();
        String messageId = f[3];

        if (messageId.isEmpty() || messageId.length() > 100) {
            send(session, Protocol.build("ERROR", "Malformed message id"));
            return;
        }
        String problem = null;
        if (!f[0].equals(me)) problem = "Sender mismatch";
        else if (recipient.equals(me)) problem = "You cannot message yourself";
        else if (content.isEmpty()) problem = "Empty message";
        else if (content.length() > MAX_MESSAGE_LENGTH) problem = "Message too long (max " + MAX_MESSAGE_LENGTH + ")";
        else if (!ChatDatabase.userExists(recipient)) problem = "User '" + recipient + "' does not exist";
        if (problem != null) {
            send(session, Protocol.build("NACK", messageId, problem));
            return;
        }

        long now = System.currentTimeMillis();
        long rowId = ChatDatabase.insertMessage(me, recipient, content, messageId, now);
        String state = "STORED";
        if (rowId >= 0) {
            Session target = userSessions.get(recipient);
            if (send(target, Protocol.build("PRIVATE", me, recipient, content, messageId, now))) {
                ChatDatabase.markDelivered(rowId, messageId);
                state = "DELIVERED";
            }
        }
        // rowId == -1 means a retry of a message we already have: just confirm it again.
        send(session, Protocol.build("ACK", messageId, recipient, now, state));
    }

    private void deliverPendingMessages(String username, Session session) throws SQLException {
        List<ChatDatabase.PendingMessage> pending = ChatDatabase.getPendingMessages(username);
        List<Long> delivered = new ArrayList<>();
        for (ChatDatabase.PendingMessage m : pending) {
            String text = m.content;
            if (send(session, Protocol.build("PRIVATE", m.sender, username, text,
                    UUID.randomUUID().toString(), m.timestamp))) {
                delivered.add(m.id);
            }
        }
        ChatDatabase.markMessagesAsDelivered(delivered);
    }

    // ------------------------------------------------------------ file transfer

    private void handleFileStart(String me, Session session, String data) throws SQLException {
        String[] f = Protocol.fields(data, 4); // recipient, filename, size, clientTransferId
        if (f == null) {
            send(session, Protocol.build("ERROR", "Malformed file request"));
            return;
        }
        String recipient = f[0];
        String filename = f[1].replaceAll("[\\\\/]", "_").trim();
        String clientId = f[3];
        long size;
        try {
            size = Long.parseLong(f[2]);
        } catch (NumberFormatException e) {
            send(session, Protocol.build("ERROR", "Bad file size"));
            return;
        }

        String problem = null;
        if (recipient.equals(me)) problem = "You cannot send a file to yourself";
        else if (filename.isEmpty() || filename.length() > 255) problem = "Invalid file name";
        else if (size <= 0) problem = "Empty file";
        else if (size > MAX_FILE_SIZE) problem = "File exceeds the 10MB limit";
        else if (!ChatDatabase.userExists(recipient)) problem = "User '" + recipient + "' does not exist";
        if (problem != null) {
            send(session, Protocol.build("ERROR", problem));
            return;
        }

        pendingUploads.put(session, new PendingUpload(recipient, filename, (int) size, clientId));
        send(session, "READY_TO_RECEIVE_FILE");
    }

    @OnMessage(maxMessageSize = MAX_FILE_SIZE + 8192)
    public void onBinary(ByteBuffer data, Session session) {
        PendingUpload up = pendingUploads.remove(session);
        String me = usernames.get(session);
        if (up == null || me == null) {
            send(session, Protocol.build("ERROR", "Unexpected file data"));
            return;
        }
        if (data.remaining() != up.size) {
            send(session, Protocol.build("ERROR", "File size did not match what was announced"));
            return;
        }

        try {
            byte[] bytes = new byte[data.remaining()];
            data.get(bytes);

            String fileId = UUID.randomUUID().toString();
            long now = System.currentTimeMillis();
            Session target = userSessions.get(up.recipient);
            boolean online = target != null && target.isOpen();

            ChatDatabase.storeFile(fileId, me, up.recipient, up.filename, bytes, online, now);

            send(session, Protocol.build("FILEACK", up.clientId, fileId, now));
            if (online) {
                send(target, Protocol.build("FILE_NOTICE", me, up.filename, fileId, bytes.length, now));
            }
            // refresh the "Files" panel for both people
            sendFilesList(session, me, up.recipient);
            if (online) sendFilesList(target, up.recipient, me);
        } catch (Exception e) {
            e.printStackTrace();
            send(session, Protocol.build("ERROR", "Failed to store the file"));
        }
    }

    private void handleDownload(String me, Session session, String data) throws SQLException {
        String[] f = Protocol.fields(data, 1);
        ChatDatabase.StoredFile file = (f == null) ? null : ChatDatabase.getFile(f[0]);
        // Only the two people in the conversation may download it.
        if (file == null || !(me.equals(file.sender) || me.equals(file.recipient))) {
            send(session, Protocol.build("ERROR", "File not found"));
            return;
        }
        sendTextThenBinary(session, Protocol.build("FILE_METADATA", file.name, file.fileId), file.data);
    }

    private void handleFilesRequest(String me, Session session, String data) throws SQLException {
        String[] f = Protocol.fields(data, 1);
        if (f == null) return;
        sendFilesList(session, me, f[0]);
    }

    private void sendFilesList(Session to, String me, String other) throws SQLException {
        StringBuilder sb = new StringBuilder();
        for (ChatDatabase.StoredFile file : ChatDatabase.getSharedFiles(me, other)) {
            if (sb.length() > 0) sb.append('|');
            sb.append(Protocol.join(file.sender, file.recipient, file.name, file.fileId));
        }
        send(to, "FILES_RESPONSE:" + Protocol.enc(other) + ":" + sb);
    }

    // ------------------------------------------------------- history / profile

    private void handleHistory(String me, Session session, String data) throws SQLException {
        String[] f = Protocol.fields(data, 1);
        if (f == null) return;
        String other = f[0];
        StringBuilder sb = new StringBuilder();
        for (ChatDatabase.HistoryEntry h : ChatDatabase.getMessageHistory(me, other)) {
            if (sb.length() > 0) sb.append('|');
            sb.append(Protocol.join(h.sender, h.recipient, h.content, h.timestamp,
                    h.isFile, h.fileName == null ? "" : h.fileName));
        }
        send(session, "HISTORY_RESPONSE:" + Protocol.enc(other) + ":" + sb);
    }

    private void handleProfile(String me, Session session) throws SQLException {
        String[] p = ChatDatabase.getUserProfile(me);
        if (p == null) {
            send(session, Protocol.build("ERROR", "User not found"));
        } else {
            send(session, Protocol.build("PROFILE", p[0], p[1], p[2]));
        }
    }

    // ----------------------------------------------------------------- helpers

    /** Everybody who ever logged in (except the receiver), flagged online/offline. */
    private void broadcastUserList() {
        List<String> all;
        try {
            all = ChatDatabase.getAllUsers();
        } catch (SQLException e) {
            System.err.println("Could not load user list: " + e.getMessage());
            return;
        }

        for (Map.Entry<Session, String> e : usernames.entrySet()) {
            Session s = e.getKey();
            String self = e.getValue();
            StringBuilder sb = new StringBuilder();
            for (String u : all) {
                if (u.equals(self)) continue;
                Session us = userSessions.get(u);
                boolean online = us != null && us.isOpen();
                if (sb.length() > 0) sb.append(',');
                sb.append(Protocol.join(u, online ? 1 : 0));
            }
            send(s, "USERLIST:" + sb);
        }
    }

    /**
     * Tyrus does not allow two threads to write to the same session at once,
     * so every write to a session goes through here (synchronized per session).
     */
    static boolean send(Session s, String text) {
        if (s == null || !s.isOpen()) return false;
        try {
            synchronized (s) {
                s.getBasicRemote().sendText(text);
            }
            return true;
        } catch (IOException | IllegalStateException e) {
            System.err.println("Send failed: " + e.getMessage());
            return false;
        }
    }

    private static void sendTextThenBinary(Session s, String text, byte[] bytes) {
        if (s == null || !s.isOpen()) return;
        try {
            synchronized (s) {
                s.getBasicRemote().sendText(text);
                s.getBasicRemote().sendBinary(ByteBuffer.wrap(bytes));
            }
        } catch (IOException | IllegalStateException e) {
            System.err.println("Send failed: " + e.getMessage());
        }
    }
}
