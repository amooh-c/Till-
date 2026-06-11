package com.mpesa;

import org.mindrot.jbcrypt.BCrypt;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Authentication system using bcrypt for password hashing.
 *
 * Uses the shared HikariCP pool from ProductionDatabase — no separate connection.
 *
 * Default admin credentials are read from environment variables
 * MPESA_ADMIN_USER and MPESA_ADMIN_PASSWORD on first boot.
 * If those are not set, a secure random password is generated and printed ONCE.
 */
public class AuthenticationSystem {
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final SecureRandom random = new SecureRandom();

    // bcrypt work factor — 12 is a good balance of security and speed
    private static final int BCRYPT_ROUNDS = 12;

    // Tracks the currently logged-in user for this session (role enforcement)
    private static String currentUser = null;
    private static int    currentRole = 0; // 1=ADMIN, 2=OPERATOR, 3=VIEWER

    public static void main(String[] args) {
        System.out.println("🔐 AUTHENTICATION SYSTEM");
        System.out.println("=========================");

        Scanner scanner = AppScanner.get();

        try {
            initializeAuthDatabase();

            while (true) {
                System.out.println("\n📋 AUTHENTICATION OPTIONS:");
                System.out.println("1. Login");
                System.out.println("2. Register New User");
                System.out.println("3. Reset Password");
                System.out.println("4. View Active Sessions");
                System.out.println("5. User Management (Admin)");
                System.out.println("6. Security Settings");
                System.out.println("7. View Audit Log");
                System.out.println("8. Logout");
                System.out.println("9. Exit");
                System.out.println();
                System.out.print("Choose option (1-9): ");

                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1": loginUser(scanner); break;
                    case "2": registerUser(scanner); break;
                    case "3": resetPassword(scanner); break;
                    case "4": viewActiveSessions(); break;
                    case "5": userManagement(scanner); break;
                    case "6": securitySettings(scanner); break;
                    case "7": viewAuditLog(scanner); break;
                    case "8": logoutUser(scanner); break;
                    case "9":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("AuthenticationSystem validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ Authentication error: " + e.getMessage());
            ProductionLogger.logError("AuthenticationSystem system error", null, null, e);
        } finally {
            // Connection pool is managed by ProductionDatabase — no close needed here
            // Do NOT close scanner — AppScanner.get() is shared
        }
    }

    private static void initializeAuthDatabase() {
        // Ensure the pool is up (safe to call multiple times)
        ProductionDatabase.initializeDatabase();

        try (Connection conn = ProductionDatabase.getConnection()) {
            createUsersTable(conn);
            createSessionsTable(conn);
            createRolesTable(conn);
            createPermissionsTable(conn);
            createPasswordResetsTable(conn);
            createAuthAuditTable(conn);
            System.out.println("✅ Authentication database initialized");
            createDefaultAdmin();
        } catch (SQLException e) {
            System.out.println("❌ Authentication database error: " + e.getMessage());
        }
    }

    private static void createUsersTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS users (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "username TEXT UNIQUE NOT NULL, " +
                "email TEXT UNIQUE NOT NULL, " +
                "password_hash TEXT NOT NULL, " +
                "role_id INTEGER DEFAULT 2, " +
                "is_active INTEGER DEFAULT 1, " +
                "is_locked INTEGER DEFAULT 0, " +
                "failed_login_attempts INTEGER DEFAULT 0, " +
                "last_login TEXT, " +
                "password_changed_at TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "updated_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (role_id) REFERENCES roles (id)" +
                ")";
        executeUpdate(conn, sql);
        System.out.println("✅ Users table created/verified");
    }

    private static void createSessionsTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS user_sessions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "session_token TEXT UNIQUE NOT NULL, " +
                "ip_address TEXT, " +
                "user_agent TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "expires_at TEXT NOT NULL, " +
                "is_active INTEGER DEFAULT 1, " +
                "FOREIGN KEY (user_id) REFERENCES users (id)" +
                ")";
        executeUpdate(conn, sql);
        System.out.println("✅ Sessions table created/verified");
    }

    private static void createRolesTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS roles (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "role_name TEXT UNIQUE NOT NULL, " +
                "description TEXT, " +
                "permissions TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        executeUpdate(conn, sql);

        String[] roles = {
            "INSERT OR IGNORE INTO roles (id, role_name, description) VALUES (1, 'ADMIN', 'Full system access')",
            "INSERT OR IGNORE INTO roles (id, role_name, description) VALUES (2, 'OPERATOR', 'Basic operations access')",
            "INSERT OR IGNORE INTO roles (id, role_name, description) VALUES (3, 'VIEWER', 'Read-only access')"
        };
        for (String role : roles) executeUpdate(conn, role);
    }

    private static void createPermissionsTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS permissions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "permission_name TEXT UNIQUE NOT NULL, " +
                "description TEXT, " +
                "module TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        executeUpdate(conn, sql);
    }

    private static void createPasswordResetsTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS password_resets (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER NOT NULL, " +
                "reset_token TEXT UNIQUE NOT NULL, " +
                "expires_at TEXT NOT NULL, " +
                "is_used INTEGER DEFAULT 0, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (user_id) REFERENCES users (id)" +
                ")";
        executeUpdate(conn, sql);
        System.out.println("✅ Password resets table created/verified");
    }

    private static void createAuthAuditTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS auth_audit (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "user_id INTEGER, " +
                "action TEXT NOT NULL, " +
                "ip_address TEXT, " +
                "user_agent TEXT, " +
                "success INTEGER DEFAULT 0, " +
                "failure_reason TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (user_id) REFERENCES users (id)" +
                ")";
        executeUpdate(conn, sql);
        System.out.println("✅ Auth audit table created/verified");
    }

    /**
     * Creates the default admin account on first boot.
     * Password is read from MPESA_ADMIN_PASSWORD env var.
     * If not set, a secure random password is generated and printed ONCE — store it immediately.
     */
    private static void createDefaultAdmin() {
        try (Connection conn = ProductionDatabase.getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(
                    "SELECT COUNT(*) FROM users WHERE role_id = 1");
                 ResultSet rs = check.executeQuery()) {

                if (rs.next() && rs.getInt(1) == 0) {
                    String adminUsername = System.getenv("MPESA_ADMIN_USER") != null
                            ? System.getenv("MPESA_ADMIN_USER") : "admin";
                    String adminEmail = "admin@mpesa.local";

                    String envPassword = System.getenv("MPESA_ADMIN_PASSWORD");
                    String defaultPassword = (envPassword != null && !envPassword.isEmpty())
                            ? envPassword : generateSecurePassword();

                    String passwordHash = BCrypt.hashpw(defaultPassword, BCrypt.gensalt(BCRYPT_ROUNDS));

                    try (PreparedStatement stmt = conn.prepareStatement(
                            "INSERT INTO users (username, email, password_hash, role_id, password_changed_at) " +
                            "VALUES (?, ?, ?, 1, ?)")) {
                        stmt.setString(1, adminUsername);
                        stmt.setString(2, adminEmail);
                        stmt.setString(3, passwordHash);
                        stmt.setString(4, LocalDateTime.now().format(DATE_FORMATTER));
                        stmt.executeUpdate();
                    }

                    System.out.println("✅ Default admin user created: " + adminUsername);
                    if (envPassword == null || envPassword.isEmpty()) {
                        System.out.println("⚠️  GENERATED ADMIN PASSWORD (save this now, it will not be shown again): " + defaultPassword);
                    } else {
                        System.out.println("ℹ️  Admin password loaded from MPESA_ADMIN_PASSWORD environment variable.");
                    }
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Error creating default admin: " + e.getMessage());
        }
    }

    private static void loginUser(Scanner scanner) {
        System.out.println("\n🔐 USER LOGIN");
        System.out.println("================");

        try {
            System.out.print("Username: ");
            String username = scanner.nextLine().trim();

            System.out.print("Password: ");
            String password = scanner.nextLine().trim();

            System.out.print("IP Address (optional): ");
            String ipAddress = scanner.nextLine().trim();

            int role = authenticateUser(username, password, ipAddress);
            if (role > 0) {
                currentUser = username;
                currentRole = role;
                System.out.println("✅ Login successful! Role: " + getRoleName(role));
                String sessionToken = createSession(username, ipAddress);
                System.out.println("🎫 Session Token: " + sessionToken);
                System.out.println("🔒 Session expires in 24 hours");
                logAuthAction(username, "LOGIN", ipAddress, true, null);
            } else {
                System.out.println("❌ Login failed! Please check your username and password.");
                logAuthAction(username, "LOGIN", ipAddress, false, "Invalid credentials");
            }
        } catch (Exception e) {
            System.out.println("❌ Login error: " + e.getMessage());
        }
    }

    private static void registerUser(Scanner scanner) {
        System.out.println("\n👤 REGISTER NEW USER");
        System.out.println("====================");

        try {
            System.out.print("Username: ");
            String username = scanner.nextLine().trim();

            System.out.print("Email: ");
            String email = scanner.nextLine().trim();

            System.out.print("Password (min 8 chars): ");
            String password = scanner.nextLine().trim();

            System.out.print("Confirm Password: ");
            String confirmPassword = scanner.nextLine().trim();

            System.out.print("Role (1=ADMIN, 2=OPERATOR, 3=VIEWER): ");
            String roleStr = scanner.nextLine().trim();

            if (username.length() < 3) { System.out.println("❌ Username must be at least 3 characters"); return; }
            if (!email.contains("@"))  { System.out.println("❌ Invalid email format"); return; }
            if (password.length() < 8) { System.out.println("❌ Password must be at least 8 characters"); return; }
            if (!password.equals(confirmPassword)) { System.out.println("❌ Passwords do not match"); return; }

            int roleId = Integer.parseInt(roleStr);
            if (roleId < 1 || roleId > 3) { System.out.println("❌ Invalid role"); return; }

            if (userExists(username, email)) { System.out.println("❌ User already exists"); return; }

            String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_ROUNDS));

            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "INSERT INTO users (username, email, password_hash, role_id, password_changed_at) " +
                         "VALUES (?, ?, ?, ?, ?)")) {
                stmt.setString(1, username);
                stmt.setString(2, email);
                stmt.setString(3, passwordHash);
                stmt.setInt(4, roleId);
                stmt.setString(5, LocalDateTime.now().format(DATE_FORMATTER));
                stmt.executeUpdate();
            }

            System.out.println("✅ User registered successfully!");
            System.out.println("   Username: " + username + " | Role: " + getRoleName(roleId));
        } catch (Exception e) {
            System.out.println("❌ Registration error: " + e.getMessage());
        }
    }

    private static void resetPassword(Scanner scanner) {
        System.out.println("\n🔄 RESET PASSWORD");
        System.out.println("==================");

        // Only ADMIN can reset any user's password.
        // OPERATOR/VIEWER can only reset their own.
        if (currentUser == null) {
            System.out.println("❌ You must be logged in to reset a password.");
            return;
        }

        try {
            System.out.print("Username to reset: ");
            String username = scanner.nextLine().trim();

            if (currentRole != 1 && !username.equals(currentUser)) {
                System.out.println("❌ Permission denied. You can only reset your own password.");
                return;
            }

            System.out.print("New Password (min 8 chars): ");
            String newPassword = scanner.nextLine().trim();

            System.out.print("Confirm New Password: ");
            String confirmPassword = scanner.nextLine().trim();

            if (newPassword.length() < 8) { System.out.println("❌ Password must be at least 8 characters"); return; }
            if (!newPassword.equals(confirmPassword)) { System.out.println("❌ Passwords do not match"); return; }

            String passwordHash = BCrypt.hashpw(newPassword, BCrypt.gensalt(BCRYPT_ROUNDS));

            try (Connection conn = ProductionDatabase.getConnection();
                 PreparedStatement stmt = conn.prepareStatement(
                         "UPDATE users SET password_hash = ?, password_changed_at = ?, " +
                         "failed_login_attempts = 0, is_locked = 0 WHERE username = ?")) {
                stmt.setString(1, passwordHash);
                stmt.setString(2, LocalDateTime.now().format(DATE_FORMATTER));
                stmt.setString(3, username);
                int rows = stmt.executeUpdate();
                System.out.println(rows > 0
                        ? "✅ Password reset successfully for: " + username
                        : "❌ User not found: " + username);
            }
        } catch (Exception e) {
            System.out.println("❌ Password reset error: " + e.getMessage());
        }
    }

    private static void viewActiveSessions() {
        System.out.println("\n🎫 ACTIVE SESSIONS");
        System.out.println("===================");
        if (currentRole != 1) { System.out.println("❌ Admin access required."); return; }

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT u.username, s.ip_address, s.created_at, s.expires_at " +
                     "FROM user_sessions s JOIN users u ON s.user_id = u.id " +
                     "WHERE s.is_active = 1 AND s.expires_at > ? ORDER BY s.created_at DESC")) {

            stmt.setString(1, LocalDateTime.now().format(DATE_FORMATTER));
            try (ResultSet rs = stmt.executeQuery()) {
                System.out.printf("%-15s | %-15s | %-20s | %-20s%n",
                        "Username", "IP Address", "Created", "Expires");
                System.out.println("----------------|-----------------|---------------------|---------------------");
                boolean found = false;
                while (rs.next()) {
                    found = true;
                    System.out.printf("%-15s | %-15s | %-20s | %-20s%n",
                            rs.getString("username"), rs.getString("ip_address"),
                            rs.getString("created_at"), rs.getString("expires_at"));
                }
                if (!found) System.out.println("No active sessions.");
            }
        } catch (SQLException e) {
            System.out.println("❌ Error viewing sessions: " + e.getMessage());
        }
    }

    private static void userManagement(Scanner scanner) {
        System.out.println("\n👥 USER MANAGEMENT");
        System.out.println("==================");
        if (currentRole != 1) { System.out.println("❌ Admin access required."); return; }

        System.out.println("1. List all users");
        System.out.println("2. Lock user");
        System.out.println("3. Unlock user");
        System.out.println("4. Deactivate user");
        System.out.print("Choose option (1-4): ");
        String choice = scanner.nextLine().trim();

        try (Connection conn = ProductionDatabase.getConnection()) {
            switch (choice) {
                case "1":
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "SELECT u.id, u.username, u.email, r.role_name, u.is_active, u.is_locked, u.last_login " +
                            "FROM users u JOIN roles r ON u.role_id = r.id ORDER BY u.id");
                         ResultSet rs = stmt.executeQuery()) {
                        System.out.printf("%-4s | %-15s | %-25s | %-10s | %-8s | %-8s%n",
                                "ID", "Username", "Email", "Role", "Active", "Locked");
                        System.out.println("-----|-----------------|---------------------------|------------|----------|--------");
                        while (rs.next()) {
                            System.out.printf("%-4d | %-15s | %-25s | %-10s | %-8s | %-8s%n",
                                    rs.getInt("id"), rs.getString("username"), rs.getString("email"),
                                    rs.getString("role_name"),
                                    rs.getInt("is_active") == 1 ? "Yes" : "No",
                                    rs.getInt("is_locked") == 1 ? "Yes" : "No");
                        }
                    }
                    break;
                case "2":
                    System.out.print("Username to lock: ");
                    updateUserFlag(conn, scanner.nextLine().trim(), "is_locked", 1);
                    break;
                case "3":
                    System.out.print("Username to unlock: ");
                    updateUserFlag(conn, scanner.nextLine().trim(), "is_locked", 0);
                    break;
                case "4":
                    System.out.print("Username to deactivate: ");
                    updateUserFlag(conn, scanner.nextLine().trim(), "is_active", 0);
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        } catch (Exception e) {
            System.out.println("❌ User management error: " + e.getMessage());
        }
    }

    private static void updateUserFlag(Connection conn, String username, String column, int value)
            throws SQLException {
        // Prevent locking/deactivating yourself
        if (username.equals(currentUser) && column.equals("is_active")) {
            System.out.println("❌ You cannot deactivate your own account.");
            return;
        }
        try (PreparedStatement stmt = conn.prepareStatement(
                "UPDATE users SET " + column + " = ? WHERE username = ?")) {
            stmt.setInt(1, value);
            stmt.setString(2, username);
            int rows = stmt.executeUpdate();
            System.out.println(rows > 0 ? "✅ Updated " + username : "❌ User not found: " + username);
        }
    }

    private static void securitySettings(Scanner scanner) {
        System.out.println("\n🔒 SECURITY SETTINGS");
        System.out.println("====================");
        if (currentRole != 1) { System.out.println("❌ Admin access required."); return; }

        System.out.println("1. Expire all sessions for a user");
        System.out.println("2. Unlock all locked accounts");
        System.out.print("Choose option (1-2): ");
        String choice = scanner.nextLine().trim();

        try (Connection conn = ProductionDatabase.getConnection()) {
            switch (choice) {
                case "1":
                    System.out.print("Username: ");
                    String username = scanner.nextLine().trim();
                    try (PreparedStatement stmt = conn.prepareStatement(
                            "UPDATE user_sessions SET is_active = 0 " +
                            "WHERE user_id = (SELECT id FROM users WHERE username = ?)")) {
                        stmt.setString(1, username);
                        int rows = stmt.executeUpdate();
                        System.out.println("✅ Expired " + rows + " session(s) for " + username);
                    }
                    break;
                case "2":
                    try (Statement stmt = conn.createStatement()) {
                        stmt.executeUpdate("UPDATE users SET is_locked = 0, failed_login_attempts = 0");
                    }
                    System.out.println("✅ All accounts unlocked.");
                    break;
                default:
                    System.out.println("Invalid choice.");
            }
        } catch (Exception e) {
            System.out.println("❌ Security settings error: " + e.getMessage());
        }
    }

    private static void viewAuditLog(Scanner scanner) {
        System.out.println("\n📋 AUTHENTICATION AUDIT LOG");
        System.out.println("===============================");
        if (currentRole != 1) { System.out.println("❌ Admin access required."); return; }

        System.out.print("Filter by username (or press Enter for all): ");
        String filter = scanner.nextLine().trim();

        String sql = filter.isEmpty()
                ? "SELECT a.action, u.username, a.ip_address, a.success, a.failure_reason, a.created_at " +
                  "FROM auth_audit a LEFT JOIN users u ON a.user_id = u.id ORDER BY a.created_at DESC LIMIT 50"
                : "SELECT a.action, u.username, a.ip_address, a.success, a.failure_reason, a.created_at " +
                  "FROM auth_audit a LEFT JOIN users u ON a.user_id = u.id " +
                  "WHERE u.username = ? ORDER BY a.created_at DESC LIMIT 50";

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            if (!filter.isEmpty()) stmt.setString(1, filter);
            try (ResultSet rs = stmt.executeQuery()) {
                System.out.printf("%-10s | %-15s | %-15s | %-7s | %-20s | %-20s%n",
                        "Action", "Username", "IP", "Success", "Reason", "Time");
                System.out.println("-----------|-----------------|-----------------|---------|----------------------|---------------------");
                while (rs.next()) {
                    System.out.printf("%-10s | %-15s | %-15s | %-7s | %-20s | %-20s%n",
                            rs.getString("action"),
                            rs.getString("username"),
                            rs.getString("ip_address"),
                            rs.getInt("success") == 1 ? "Yes" : "No",
                            rs.getString("failure_reason") != null ? rs.getString("failure_reason") : "",
                            rs.getString("created_at"));
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Audit log error: " + e.getMessage());
        }
    }

    private static void logoutUser(Scanner scanner) {
        System.out.println("\n🚪 LOGOUT");
        System.out.println("===========");
        System.out.print("Session Token: ");
        String token = scanner.nextLine().trim();

        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE user_sessions SET is_active = 0 WHERE session_token = ?")) {
            stmt.setString(1, token);
            int rows = stmt.executeUpdate();
            if (rows > 0) {
                currentUser = null;
                currentRole = 0;
                System.out.println("✅ Logged out successfully.");
            } else {
                System.out.println("❌ Session not found.");
            }
        } catch (SQLException e) {
            System.out.println("❌ Logout error: " + e.getMessage());
        }
    }

    // ── Authentication helpers ────────────────────────────────────────────────

    /** Returns the user's role id (1/2/3) on success, or 0 on failure. */
    private static int authenticateUser(String username, String password, String ipAddress) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT id, password_hash, role_id, is_active, is_locked, failed_login_attempts " +
                     "FROM users WHERE username = ?")) {

            stmt.setString(1, username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return 0;

                String storedHash    = rs.getString("password_hash");
                int    roleId        = rs.getInt("role_id");
                boolean isActive     = rs.getBoolean("is_active");
                boolean isLocked     = rs.getBoolean("is_locked");
                int failedAttempts   = rs.getInt("failed_login_attempts");

                if (!isActive) { System.out.println("❌ Account is inactive");  return 0; }
                if (isLocked)  { System.out.println("❌ Account is locked");    return 0; }

                if (BCrypt.checkpw(password, storedHash)) {
                    updateFailedAttempts(username, 0);
                    updateLastLogin(username);
                    return roleId;
                } else {
                    int newAttempts = failedAttempts + 1;
                    updateFailedAttempts(username, newAttempts);
                    if (newAttempts >= 5) lockAccount(username);
                    return 0;
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Authentication error: " + e.getMessage());
            return 0;
        }
    }

    private static String createSession(String username, String ipAddress) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT id FROM users WHERE username = ?")) {

            stmt.setString(1, username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) return null;
                int userId = rs.getInt("id");

                String sessionToken = generateSessionToken();
                String expiresAt    = LocalDateTime.now().plusHours(24).format(DATE_FORMATTER);

                try (PreparedStatement ins = conn.prepareStatement(
                        "INSERT INTO user_sessions (user_id, session_token, ip_address, expires_at) " +
                        "VALUES (?, ?, ?, ?)")) {
                    ins.setInt(1, userId);
                    ins.setString(2, sessionToken);
                    ins.setString(3, ipAddress);
                    ins.setString(4, expiresAt);
                    ins.executeUpdate();
                }
                return sessionToken;
            }
        } catch (SQLException e) {
            System.out.println("❌ Session creation error: " + e.getMessage());
            return null;
        }
    }

    // ── Utility methods ───────────────────────────────────────────────────────

    private static String generateSecurePassword() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*";
        StringBuilder sb = new StringBuilder(16);
        for (int i = 0; i < 16; i++) sb.append(chars.charAt(random.nextInt(chars.length())));
        return sb.toString();
    }

    private static String generateSessionToken() {
        byte[] token = new byte[32];
        random.nextBytes(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(token);
    }

    private static boolean userExists(String username, String email) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT COUNT(*) FROM users WHERE username = ? OR email = ?")) {
            stmt.setString(1, username);
            stmt.setString(2, email);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            return true; // Assume exists to be safe
        }
    }

    private static String getRoleName(int roleId) {
        switch (roleId) {
            case 1: return "ADMIN";
            case 2: return "OPERATOR";
            case 3: return "VIEWER";
            default: return "UNKNOWN";
        }
    }

    private static void updateFailedAttempts(String username, int attempts) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET failed_login_attempts = ? WHERE username = ?")) {
            stmt.setInt(1, attempts);
            stmt.setString(2, username);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("❌ Error updating failed attempts: " + e.getMessage());
        }
    }

    private static void updateLastLogin(String username) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET last_login = ? WHERE username = ?")) {
            stmt.setString(1, LocalDateTime.now().format(DATE_FORMATTER));
            stmt.setString(2, username);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("❌ Error updating last login: " + e.getMessage());
        }
    }

    private static void lockAccount(String username) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "UPDATE users SET is_locked = 1 WHERE username = ?")) {
            stmt.setString(1, username);
            stmt.executeUpdate();
            System.out.println("🔒 Account locked due to too many failed attempts: " + username);
        } catch (SQLException e) {
            System.out.println("❌ Error locking account: " + e.getMessage());
        }
    }

    private static void logAuthAction(String username, String action, String ipAddress,
                                      boolean success, String reason) {
        try (Connection conn = ProductionDatabase.getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "INSERT INTO auth_audit (user_id, action, ip_address, success, failure_reason) " +
                     "VALUES ((SELECT id FROM users WHERE username = ?), ?, ?, ?, ?)")) {
            stmt.setString(1, username);
            stmt.setString(2, action);
            stmt.setString(3, ipAddress);
            stmt.setBoolean(4, success);
            stmt.setString(5, reason);
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.out.println("❌ Error logging auth action: " + e.getMessage());
        }
    }

    // ── Database utilities ────────────────────────────────────────────────────

    private static void executeUpdate(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }
}
