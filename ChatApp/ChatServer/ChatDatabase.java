package com.chatapp.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * All MySQL access for the chat server.
 *
 * SETTINGS: edit the three DEFAULT_ values below, or override them without
 * touching the code by setting an environment variable / JVM option:
 *   DB_URL       (or -Dchat.db.url)
 *   DB_USER      (or -Dchat.db.user)
 *   DB_PASSWORD  (or -Dchat.db.password)
 *
 * The database and every table are created automatically on first start, so
 * nothing has to be set up by hand in MySQL Workbench.
 */
//users
 public static boolean userExists(String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Creates an account.
     *
     * @return false if the username is already taken
     */
    public static boolean createAccount(String username, String passwordHash) throws SQLException {
        try (Connection conn = getConnection()) {
            // Accounts created before passwords existed have no hash: whoever signs up first claims them.
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET password_hash = ? WHERE username = ? AND password_hash IS NULL")) {
                ps.setString(1, passwordHash);
                ps.setString(2, username);
                if (ps.executeUpdate() > 0) return true;
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO users (username, password_hash) VALUES (?, ?)")) {
                ps.setString(1, username);
                ps.setString(2, passwordHash);
                ps.executeUpdate();
                return true;
            } catch (SQLException e) {
                if ("23000".equals(e.getSQLState())) return false; // duplicate username
                throw e;
            }
        }
    }

    /** @return the stored hash, or null if the user does not exist (or has no password yet) */
    public static String getPasswordHash(String username) throws SQLException {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT password_hash FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public static void updateUserStatus(String username, boolean isOnline) throws SQLException {
        String upsert = "INSERT INTO users (username, is_online) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE is_online = VALUES(is_online), last_seen = CURRENT_TIMESTAMP";
        String log = "INSERT INTO connection_history (username, event_type) VALUES (?, ?)";
        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                ps.setString(1, username);
                ps.setBoolean(2, isOnline);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(log)) {
                ps.setString(1, username);
                ps.setString(2, isOnline ? "CONNECT" : "DISCONNECT");
                ps.executeUpdate();
            }
        }
    }

    /** Every user that has ever logged in. */
    public static List<String> getAllUsers() throws SQLException {
        List<String> users = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT username FROM users ORDER BY username")) {
            while (rs.next()) users.add(rs.getString(1));
        }
        return users;
    }

    /** @return {username, createdAtMillis, messagesSent} or null */
    public static String[] getUserProfile(String username) throws SQLException {
        String sql = "SELECT username, UNIX_TIMESTAMP(created_at) * 1000 AS created_ms, "
                + "(SELECT COUNT(*) FROM messages WHERE sender = ?) AS sent_count "
                + "FROM users WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[]{rs.getString("username"),
                            String.valueOf(rs.getLong("created_ms")),
                            String.valueOf(rs.getInt("sent_count"))};
                }
            }
        }
        return null;



//user database msg main

public class ChatDatabase {
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/chat_app?createDatabaseIfNotExist=true&useUnicode=true&characterEncoding=UTF-8";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "*******";

    private static final String DB_URL = setting("db.url", "DB_URL", DEFAULT_URL);
    private static final String DB_USER = setting("db.user", "DB_USER", DEFAULT_USER);
    private static final String DB_PASSWORD = setting("db.password", "DB_PASSWORD", DEFAULT_PASSWORD);

    private static String setting(String prop, String env, String def) {
        String v = System.getProperty("chat." + prop);
        if (v == null || v.isEmpty()) v = System.getenv(env);
        return (v == null || v.isEmpty()) ? def : v;
    }

    private ChatDatabase() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
    }

    // ------------------------------------------------------------------ setup

    /** Call once at startup. Throws if MySQL is unreachable or the login is wrong. */
    public static void init() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException("MySQL driver not found on the classpath", e);
        }

        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("CREATE TABLE IF NOT EXISTS users ("
                    + " username VARCHAR(100) PRIMARY KEY,"
                    + " is_online BOOLEAN NOT NULL DEFAULT FALSE,"
                    + " last_seen TIMESTAMP NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ") DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS connection_history ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " username VARCHAR(100) NOT NULL,"
                    + " event_type VARCHAR(20) NOT NULL,"
                    + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP"
                    + ") DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS messages ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " sender VARCHAR(100) NOT NULL,"
                    + " recipient VARCHAR(100) NOT NULL,"
                    + " content TEXT,"
                    + " delivered BOOLEAN NOT NULL DEFAULT FALSE,"
                    + " is_file BOOLEAN NOT NULL DEFAULT FALSE,"
                    + " file_name VARCHAR(255) NULL,"
                    + " file_data LONGBLOB NULL,"
                    + " `timestamp` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " INDEX idx_pair (sender, recipient),"
                    + " INDEX idx_pending (recipient, delivered)"
                    + ") DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS message_status ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " message_id VARCHAR(100) NOT NULL,"
                    + " sender VARCHAR(100) NOT NULL,"
                    + " recipient VARCHAR(100) NOT NULL,"
                    + " content TEXT,"
                    + " status VARCHAR(20) NOT NULL,"
                    + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " INDEX idx_msgid (message_id)"
                    + ") DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS file_transfers ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " file_id VARCHAR(100) NOT NULL,"
                    + " sender VARCHAR(100) NOT NULL,"
                    + " recipient VARCHAR(100) NOT NULL,"
                    + " filename VARCHAR(255) NOT NULL,"
                    + " size BIGINT NOT NULL DEFAULT 0,"
                    + " status VARCHAR(20) NOT NULL,"
                    + " created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " INDEX idx_fileid (file_id)"
                    + ") DEFAULT CHARSET=utf8mb4");

            st.executeUpdate("CREATE TABLE IF NOT EXISTS file_storage ("
                    + " id INT AUTO_INCREMENT PRIMARY KEY,"
                    + " file_id VARCHAR(100) NOT NULL,"
                    + " file_name VARCHAR(255) NOT NULL,"
                    + " file_data LONGBLOB,"
                    + " sender VARCHAR(100) NOT NULL,"
                    + " recipient VARCHAR(100) NOT NULL,"
                    + " uploaded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"
                    + " INDEX idx_fileid (file_id)"
                    + ") DEFAULT CHARSET=utf8mb4");

            // Passwords: add the column to an older "users" table if it is missing.
            boolean hasPasswordColumn;
            try (ResultSet rs = st.executeQuery("SELECT 1 FROM information_schema.columns "
                    + "WHERE table_schema = DATABASE() AND table_name = 'users' "
                    + "AND column_name = 'password_hash'")) {
                hasPasswordColumn = rs.next();
            }
            if (!hasPasswordColumn) {
                st.executeUpdate("ALTER TABLE users ADD COLUMN password_hash VARCHAR(255) NULL");
            }

            // After a crash nobody is really online any more.
            st.executeUpdate("UPDATE users SET is_online = FALSE");
        }
    }

    // ------------------------------------------------------------------ users

    public static boolean userExists(String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Creates an account.
     *
     * @return false if the username is already taken
     */
    public static boolean createAccount(String username, String passwordHash) throws SQLException {
        try (Connection conn = getConnection()) {
            // Accounts created before passwords existed have no hash: whoever signs up first claims them.
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE users SET password_hash = ? WHERE username = ? AND password_hash IS NULL")) {
                ps.setString(1, passwordHash);
                ps.setString(2, username);
                if (ps.executeUpdate() > 0) return true;
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO users (username, password_hash) VALUES (?, ?)")) {
                ps.setString(1, username);
                ps.setString(2, passwordHash);
                ps.executeUpdate();
                return true;
            } catch (SQLException e) {
                if ("23000".equals(e.getSQLState())) return false; // duplicate username
                throw e;
            }
        }
    }

    /** @return the stored hash, or null if the user does not exist (or has no password yet) */
    public static String getPasswordHash(String username) throws SQLException {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT password_hash FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
            }
        }
    }

    public static void updateUserStatus(String username, boolean isOnline) throws SQLException {
        String upsert = "INSERT INTO users (username, is_online) VALUES (?, ?) "
                + "ON DUPLICATE KEY UPDATE is_online = VALUES(is_online), last_seen = CURRENT_TIMESTAMP";
        String log = "INSERT INTO connection_history (username, event_type) VALUES (?, ?)";
        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(upsert)) {
                ps.setString(1, username);
                ps.setBoolean(2, isOnline);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(log)) {
                ps.setString(1, username);
                ps.setString(2, isOnline ? "CONNECT" : "DISCONNECT");
                ps.executeUpdate();
            }
        }
    }

    /** Every user that has ever logged in. */
    public static List<String> getAllUsers() throws SQLException {
        //Collections: Using ArrayList to store database results in memory
        List<String> users = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT username FROM users ORDER BY username")) {
            while (rs.next()) users.add(rs.getString(1));
        }
        return users;
    }

    /** @return {username, createdAtMillis, messagesSent} or null */
    public static String[] getUserProfile(String username) throws SQLException {
        String sql = "SELECT username, UNIX_TIMESTAMP(created_at) * 1000 AS created_ms, "
                + "(SELECT COUNT(*) FROM messages WHERE sender = ?) AS sent_count "
                + "FROM users WHERE username = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return new String[]{rs.getString("username"),
                            String.valueOf(rs.getLong("created_ms")),
                            String.valueOf(rs.getInt("sent_count"))};
                }
            }
        }
        return null;
    }

    // --------------------------------------------------------------- messages

    /**
     * Stores a new text message as "not delivered yet".
     *
     * @return the new row id, or -1 if this messageId was already used
     */
    public static long insertMessage(String sender, String recipient, String content,
                                     String messageId, long timestampMillis) throws SQLException {
        try (Connection conn = getConnection()) {
            // ERROR HANDLING: Transaction begins. If one insert fails, we rollback() so we don't get half-saved messages.
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT 1 FROM message_status WHERE message_id = ?")) {
                    ps.setString(1, messageId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            conn.rollback();
                            return -1;
                        }
                    }
                }

                long rowId;
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO messages (sender, recipient, content, delivered, is_file, `timestamp`) "
                                + "VALUES (?, ?, ?, FALSE, FALSE, FROM_UNIXTIME(?))",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, sender);
                    ps.setString(2, recipient);
                    ps.setString(3, content);
                    ps.setLong(4, timestampMillis / 1000);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        rowId = keys.next() ? keys.getLong(1) : -2;
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO message_status (message_id, sender, recipient, content, status) "
                                + "VALUES (?, ?, ?, ?, 'PENDING')")) {
                    ps.setString(1, messageId);
                    ps.setString(2, sender);
                    ps.setString(3, recipient);
                    ps.setString(4, content);
                    ps.executeUpdate();
                }
                conn.commit();
                return rowId;
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    public static void markDelivered(long rowId, String messageId) throws SQLException {
        try (Connection conn = getConnection()) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE messages SET delivered = TRUE WHERE id = ?")) {
                ps.setLong(1, rowId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE message_status SET status = 'DELIVERED', updated_at = NOW() WHERE message_id = ?")) {
                ps.setString(1, messageId);
                ps.executeUpdate();
            }
        }
    }

    public static List<PendingMessage> getPendingMessages(String username) throws SQLException {
        List<PendingMessage> list = new ArrayList<>();
        String sql = "SELECT id, sender, content, is_file, file_name, "
                + "UNIX_TIMESTAMP(`timestamp`) * 1000 AS ts_ms "
                + "FROM messages WHERE recipient = ? AND delivered = FALSE ORDER BY `timestamp` ASC, id ASC";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    PendingMessage m = new PendingMessage();
                    m.id = rs.getLong("id");
                    m.sender = rs.getString("sender");
                    m.content = rs.getString("content");
                    m.isFile = rs.getBoolean("is_file");
                    m.fileName = rs.getString("file_name");
                    m.timestamp = rs.getLong("ts_ms");
                    list.add(m);
                }
            }
        }
        return list;
    }

    public static void markMessagesAsDelivered(List<Long> ids) throws SQLException {
        if (ids.isEmpty()) return;
        StringBuilder in = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) in.append(i == 0 ? "?" : ",?");
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE messages SET delivered = TRUE WHERE id IN (" + in + ")")) {
            for (int i = 0; i < ids.size(); i++) ps.setLong(i + 1, ids.get(i));
            ps.executeUpdate();
        }
    }

    /** Last 100 messages between two users, oldest first. */
    public static List<HistoryEntry> getMessageHistory(String user1, String user2) throws SQLException {
        String sql = "SELECT sender, recipient, content, UNIX_TIMESTAMP(`timestamp`) * 1000 AS ts_ms, "
                + "is_file, file_name FROM messages "
                + "WHERE (sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?) "
                + "ORDER BY `timestamp` DESC, id DESC LIMIT 100";
        List<HistoryEntry> list = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user1);
            ps.setString(2, user2);
            ps.setString(3, user2);
            ps.setString(4, user1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    HistoryEntry h = new HistoryEntry();
                    h.sender = rs.getString("sender");
                    h.recipient = rs.getString("recipient");
                    h.content = rs.getString("content");
                    h.timestamp = rs.getLong("ts_ms");
                    h.isFile = rs.getBoolean("is_file");
                    h.fileName = rs.getString("file_name");
                    list.add(0, h); // reverse -> oldest first
                }
            }
        }
        return list;
    }

    // ------------------------------------------------------------------ files

    /** Saves the file and its chat entry in one transaction. */
    public static void storeFile(String fileId, String sender, String recipient, String filename,
                                 byte[] data, boolean recipientOnline, long timestampMillis) throws SQLException {
        try (Connection conn = getConnection()) {
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO file_storage (file_id, file_name, file_data, sender, recipient) "
                                + "VALUES (?, ?, ?, ?, ?)")) {
                    ps.setString(1, fileId);
                    ps.setString(2, filename);
                    ps.setBytes(3, data);
                    ps.setString(4, sender);
                    ps.setString(5, recipient);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO file_transfers (file_id, sender, recipient, filename, size, status) "
                                + "VALUES (?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, fileId);
                    ps.setString(2, sender);
                    ps.setString(3, recipient);
                    ps.setString(4, filename);
                    ps.setLong(5, data.length);
                    ps.setString(6, recipientOnline ? "DELIVERED" : "STORED");
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO messages (sender, recipient, content, delivered, is_file, file_name, `timestamp`) "
                                + "VALUES (?, ?, ?, ?, TRUE, ?, FROM_UNIXTIME(?))")) {
                    ps.setString(1, sender);
                    ps.setString(2, recipient);
                    ps.setString(3, "[File: " + filename + "]");
                    ps.setBoolean(4, recipientOnline);
                    ps.setString(5, filename);
                    ps.setLong(6, timestampMillis / 1000);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }
        }
    }

    /** @return the stored file, or null if the id is unknown */
    public static StoredFile getFile(String fileId) throws SQLException {
        String sql = "SELECT file_name, file_data, sender, recipient FROM file_storage WHERE file_id = ?";
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, fileId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    StoredFile f = new StoredFile();
                    f.fileId = fileId;
                    f.name = rs.getString("file_name");
                    f.data = rs.getBytes("file_data");
                    f.sender = rs.getString("sender");
                    f.recipient = rs.getString("recipient");
                    return f;
                }
            }
        }
        return null;
    }

    /** File list WITHOUT the file contents (cheap). Newest first. */
    public static List<StoredFile> getSharedFiles(String user1, String user2) throws SQLException {
        String sql = "SELECT file_id, file_name, sender, recipient FROM file_storage "
                + "WHERE (sender = ? AND recipient = ?) OR (sender = ? AND recipient = ?) "
                + "ORDER BY uploaded_at DESC, id DESC";
        List<StoredFile> list = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, user1);
            ps.setString(2, user2);
            ps.setString(3, user2);
            ps.setString(4, user1);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    StoredFile f = new StoredFile();
                    f.fileId = rs.getString("file_id");
                    f.name = rs.getString("file_name");
                    f.sender = rs.getString("sender");
                    f.recipient = rs.getString("recipient");
                    list.add(f);
                }
            }
        }
        return list;
    }

    // ENCAPSULATION: Data holder classes that group related fields together in pendingMessages, HistoryEntry encapsulation

 // INHERITANCE & POLYMORPHISM: Base class for all message types
    public static abstract class BaseMessage {
        public String sender;
        public long timestamp;

        // POLYMORPHISM: Every child class must implement its own version of this method
        public abstract String getMessageType();
    }

    // Child Class 1 (inherits from BaseMessage)
    public static class PendingMessage extends BaseMessage {
        public long id;
        public String content;
        public boolean isFile;
        public String fileName;

        @Override
        public String getMessageType() {
            return "PENDING";
        }
    }

    // Child Class 2 (inherits from BaseMessage)
    public static class HistoryEntry extends BaseMessage {
        public String recipient;
        public String content;
        public boolean isFile;
        public String fileName;

        @Override
        public String getMessageType() {
            return "HISTORY";
        }
    }

    // Child Class 3 (inherits from BaseMessage)
    public static class StoredFile extends BaseMessage {
        public String fileId;
        public String name;
        public String recipient;
        public byte[] data;

        @Override
        public String getMessageType() {
            return "FILE";
        }
    }
    public static class HistoryEntry {
        public String sender;
        public String recipient;
        public String content;
        public long timestamp;
        public boolean isFile;
        public String fileName;
    }

    public static class StoredFile {
        public String fileId;
        public String name;
        public String sender;
        public String recipient;
        public byte[] data;
    }
}
