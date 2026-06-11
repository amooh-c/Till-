package com.mpesa;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.io.File;

public class ProductionDatabase {
    private static HikariDataSource dataSource;
    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Returns a connection from the pool. Caller must close() it (try-with-resources). */
    public static Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            initializeDatabase();
        }
        return dataSource.getConnection();
    }

    private static synchronized void initPool(String dbPath) {
        if (dataSource != null && !dataSource.isClosed()) return;
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:sqlite:" + dbPath);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setConnectionTimeout(30_000);
        config.setIdleTimeout(600_000);
        config.setMaxLifetime(1_800_000);
        // SQLite-specific: enable WAL mode for concurrent reads
        config.addDataSourceProperty("journal_mode", "WAL");
        dataSource = new HikariDataSource(config);
    }
    
    public static void main(String[] args) {
        System.out.println("🗄️ PRODUCTION DATABASE SYSTEM");
        System.out.println("==============================");

        Scanner scanner = AppScanner.get();

        try {
            initializeDatabase();

            while (true) {
                System.out.println("\n📋 DATABASE OPTIONS:");
                System.out.println("1. Initialize Database");
                System.out.println("2. Create Test Data");
                System.out.println("3. View Customers");
                System.out.println("4. View Transactions");
                System.out.println("5. Database Statistics");
                System.out.println("6. Backup Database");
                System.out.println("7. Restore Database");
                System.out.println("8. Database Health Check");
                System.out.println("9. Exit");
                System.out.println();
                System.out.print("Choose option (1-9): ");

                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1": initializeDatabase(); break;
                    case "2": createTestData(scanner); break;
                    case "3": viewCustomers(); break;
                    case "4": viewTransactions(scanner); break;
                    case "5": showDatabaseStatistics(); break;
                    case "6": backupDatabase(); break;
                    case "7": restoreDatabase(scanner); break;
                    case "8": performHealthCheck(); break;
                    case "9":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } catch (Exception e) {
            System.out.println("❌ Database error: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }
    
    public static void initializeDatabase() {
        String dbPath = System.getenv("DATABASE_PATH") != null
                ? System.getenv("DATABASE_PATH") : "mpesa_production.db";
        initPool(dbPath);

        try (Connection conn = dataSource.getConnection()) {
            createCustomersTable(conn);
            createTransactionsTable(conn);
            createReferralsTable(conn);
            createLoyaltyTable(conn);
            createPromoCodesTable(conn);
            createServicesTable(conn);
            createAuditLogTable(conn);
            System.out.println("✅ Database initialized successfully!");
            System.out.println("📁 Database file: " + dbPath);
        } catch (SQLException e) {
            System.out.println("❌ Database initialization failed: " + e.getMessage());
        }

        // Initialize auxiliary tables
        PendingTransactionStore.createTable();
        CustomerBalance.createTable();
        RateLimiter.createTable();
    }
    
    private static void createCustomersTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS customers (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "phone_number TEXT UNIQUE NOT NULL, " +
                "full_name TEXT NOT NULL, " +
                "email TEXT, " +
                "id_number TEXT, " +
                "registration_date TEXT NOT NULL, " +
                "last_updated TEXT NOT NULL, " +
                "total_purchases REAL DEFAULT 0.0, " +
                "total_transactions INTEGER DEFAULT 0, " +
                "loyalty_points INTEGER DEFAULT 0, " +
                "loyalty_tier TEXT DEFAULT 'BRONZE', " +
                "is_active INTEGER DEFAULT 1, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Customers table created/verified");
    }

    private static void createTransactionsTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS transactions (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "transaction_id TEXT UNIQUE NOT NULL, " +
                "phone_number TEXT NOT NULL, " +
                "amount REAL NOT NULL, " +
                "service_name TEXT NOT NULL, " +
                "service_type TEXT NOT NULL, " +
                "payment_method TEXT DEFAULT 'M-Pesa', " +
                "status TEXT NOT NULL, " +
                "mpesa_receipt TEXT, " +
                "checkout_request_id TEXT, " +
                "account_reference TEXT, " +
                "transaction_description TEXT, " +
                "referral_used INTEGER DEFAULT 0, " +
                "promo_code_used TEXT, " +
                "okoa_protected INTEGER DEFAULT 0, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "processed_at TEXT, " +
                "FOREIGN KEY (phone_number) REFERENCES customers (phone_number)" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Transactions table created/verified");
    }

    private static void createReferralsTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS referrals (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "referrer_phone TEXT NOT NULL, " +
                "referred_phone TEXT NOT NULL, " +
                "referral_code TEXT UNIQUE NOT NULL, " +
                "status TEXT DEFAULT 'PENDING', " +
                "service_offered TEXT, " +
                "amount_offered REAL, " +
                "referral_date TEXT NOT NULL, " +
                "confirmed_date TEXT, " +
                "reward_delivered INTEGER DEFAULT 0, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (referrer_phone) REFERENCES customers (phone_number), " +
                "FOREIGN KEY (referred_phone) REFERENCES customers (phone_number)" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Referrals table created/verified");
    }

    private static void createLoyaltyTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS loyalty_points (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "phone_number TEXT NOT NULL, " +
                "points_earned INTEGER DEFAULT 0, " +
                "points_redeemed INTEGER DEFAULT 0, " +
                "transaction_id TEXT, " +
                "transaction_amount REAL, " +
                "tier_achieved TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "FOREIGN KEY (phone_number) REFERENCES customers (phone_number), " +
                "FOREIGN KEY (transaction_id) REFERENCES transactions (transaction_id)" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Loyalty table created/verified");
    }

    private static void createPromoCodesTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS promo_codes (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "code TEXT UNIQUE NOT NULL, " +
                "discount_type TEXT NOT NULL, " +
                "discount_value REAL NOT NULL, " +
                "min_amount REAL DEFAULT 0.0, " +
                "max_uses INTEGER DEFAULT 0, " +
                "current_uses INTEGER DEFAULT 0, " +
                "valid_from TEXT NOT NULL, " +
                "valid_until TEXT NOT NULL, " +
                "is_active INTEGER DEFAULT 1, " +
                "created_by TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Promo codes table created/verified");
    }

    private static void createServicesTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS services (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "amount REAL UNIQUE NOT NULL, " +
                "service_name TEXT NOT NULL, " +
                "service_type TEXT NOT NULL, " +
                "description TEXT, " +
                "category TEXT, " +
                "is_daily_limited INTEGER DEFAULT 0, " +
                "daily_limit INTEGER DEFAULT 1, " +
                "is_active INTEGER DEFAULT 1, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP, " +
                "updated_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Services table created/verified");
    }

    private static void createAuditLogTable(Connection conn) throws SQLException {
        String sql = "CREATE TABLE IF NOT EXISTS audit_log (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "action TEXT NOT NULL, " +
                "table_name TEXT, " +
                "record_id TEXT, " +
                "old_values TEXT, " +
                "new_values TEXT, " +
                "user_id TEXT, " +
                "ip_address TEXT, " +
                "created_at TEXT DEFAULT CURRENT_TIMESTAMP" +
                ")";
        
        executeUpdate(conn, sql);
        System.out.println("✅ Audit log table created/verified");
    }
    
    private static void createTestData(Scanner scanner) {
        System.out.println("\n🧪 CREATE TEST DATA");
        System.out.println("=====================");
        System.out.println("This will create sample customers and transactions");
        System.out.print("Continue? (y/n): ");

        String confirm = scanner.nextLine().trim();
        if (!confirm.equalsIgnoreCase("y")) return;

        try (Connection conn = getConnection()) {
            createTestCustomers(conn);
            createTestServices(conn);
            createTestTransactions(conn);
            createTestPromoCodes(conn);
            System.out.println("✅ Test data created successfully!");
        } catch (SQLException e) {
            System.out.println("❌ Failed to create test data: " + e.getMessage());
        }
    }

    private static void createTestCustomers(Connection conn) throws SQLException {
        String[] sqls = {
            "INSERT OR IGNORE INTO customers (phone_number, full_name, email, id_number, registration_date, last_updated) VALUES ('254712345678', 'John Mwangi', 'john@email.com', '12345678', '2024-01-15 10:00:00', '2024-03-28 15:30:00')",
            "INSERT OR IGNORE INTO customers (phone_number, full_name, email, id_number, registration_date, last_updated) VALUES ('254798765432', 'Mary Kamau', 'mary@email.com', '98765432', '2024-01-20 14:30:00', '2024-03-28 16:45:00')",
            "INSERT OR IGNORE INTO customers (phone_number, full_name, email, id_number, registration_date, last_updated) VALUES ('254756789012', 'Joseph Njoroge', 'joseph@email.com', '45678901', '2024-02-01 09:15:00', '2024-03-28 17:20:00')"
        };
        for (String sql : sqls) executeUpdate(conn, sql);
    }

    private static void createTestServices(Connection conn) throws SQLException {
        String[] services = {
            "INSERT OR IGNORE INTO services (amount, service_name, service_type, description, category, is_daily_limited) VALUES (20.0, '1GB for 24 hours', 'DATA', 'High-speed 1GB data bundle valid for 24 hours', 'Data', 1)",
            "INSERT OR IGNORE INTO services (amount, service_name, service_type, description, category, is_daily_limited) VALUES (49.0, '350MB for 7 days', 'DATA', '350MB data bundle valid for 7 days', 'Data', 1)",
            "INSERT OR IGNORE INTO services (amount, service_name, service_type, description, category, is_daily_limited) VALUES (51.0, '50 minutes till midnight', 'VOICE', '50 voice minutes valid until midnight', 'Voice', 1)",
            "INSERT OR IGNORE INTO services (amount, service_name, service_type, description, category, is_daily_limited) VALUES (10.0, '200 SMS for 24 hours', 'SMS', '200 SMS bundle valid for 24 hours', 'SMS', 1)",
            "INSERT OR IGNORE INTO services (amount, service_name, service_type, description, category, is_daily_limited) VALUES (101.0, '15000 SMS for 30 days', 'SMS', '15000 SMS bundle valid for 30 days', 'SMS', 0)"
        };
        for (String sql : services) executeUpdate(conn, sql);
    }

    private static void createTestTransactions(Connection conn) throws SQLException {
        String[] transactions = {
            "INSERT OR IGNORE INTO transactions (transaction_id, phone_number, amount, service_name, service_type, status, mpesa_receipt, account_reference) VALUES ('MPESA001', '254712345678', 20.0, '1GB for 24 hours', 'DATA', 'COMPLETED', 'QWE123', 'Data purchase')",
            "INSERT OR IGNORE INTO transactions (transaction_id, phone_number, amount, service_name, service_type, status, mpesa_receipt, account_reference) VALUES ('MPESA002', '254798765432', 49.0, '350MB for 7 days', 'DATA', 'COMPLETED', 'RTY456', 'Data purchase')",
            "INSERT OR IGNORE INTO transactions (transaction_id, phone_number, amount, service_name, service_type, status, mpesa_receipt, account_reference) VALUES ('MPESA003', '254756789012', 51.0, '50 minutes till midnight', 'VOICE', 'COMPLETED', 'UIO789', 'Voice purchase')"
        };
        for (String sql : transactions) executeUpdate(conn, sql);
    }

    private static void createTestPromoCodes(Connection conn) throws SQLException {
        String[] promos = {
            "INSERT OR IGNORE INTO promo_codes (code, discount_type, discount_value, min_amount, max_uses, valid_from, valid_until) VALUES ('WELCOME10', 'PERCENTAGE', 10.0, 50.0, 100, '2024-01-01 00:00:00', '2024-12-31 23:59:59')",
            "INSERT OR IGNORE INTO promo_codes (code, discount_type, discount_value, min_amount, max_uses, valid_from, valid_until) VALUES ('DATA20', 'FIXED', 20.0, 100.0, 50, '2024-01-01 00:00:00', '2024-12-31 23:59:59')",
            "INSERT OR IGNORE INTO promo_codes (code, discount_type, discount_value, min_amount, max_uses, valid_from, valid_until) VALUES ('FRIDAY15', 'PERCENTAGE', 15.0, 0.0, 200, '2024-01-01 00:00:00', '2024-12-31 23:59:59')"
        };
        for (String sql : promos) executeUpdate(conn, sql);
    }
    
    private static void viewCustomers() {
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(
                     "SELECT * FROM customers ORDER BY registration_date DESC");
             ResultSet rs = stmt.executeQuery()) {

            System.out.println("\n👥 CUSTOMERS DATABASE");
            System.out.println("=====================");
            System.out.println("ID | Phone Number | Name                | Email               | Total Spent | Tier");
            System.out.println("---|--------------|---------------------|---------------------|-------------|------");

            while (rs.next()) {
                System.out.printf("%-3d| %-13s| %-20s| %-20s| KES %-9.2f| %s\n",
                        rs.getInt("id"), rs.getString("phone_number"),
                        rs.getString("full_name"), rs.getString("email"),
                        rs.getDouble("total_purchases"), rs.getString("loyalty_tier"));
            }
            System.out.println();
        } catch (SQLException e) {
            System.out.println("❌ Error viewing customers: " + e.getMessage());
        }
    }

    private static void viewTransactions(Scanner scanner) {
        try {
            System.out.print("Enter phone number (or press Enter for all): ");
            String phoneFilter = scanner.nextLine().trim();

            String sql = phoneFilter.isEmpty()
                    ? "SELECT * FROM transactions ORDER BY created_at DESC LIMIT 50"
                    : "SELECT * FROM transactions WHERE phone_number = ? ORDER BY created_at DESC LIMIT 50";

            try (Connection conn = getConnection();
                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                if (!phoneFilter.isEmpty()) stmt.setString(1, phoneFilter);

                try (ResultSet rs = stmt.executeQuery()) {
                    System.out.println("\n💰 TRANSACTIONS DATABASE");
                    System.out.println("=======================");
                    System.out.println("ID | Transaction ID | Phone Number | Amount | Service           | Status");
                    System.out.println("---|----------------|--------------|--------|-------------------|--------");

                    while (rs.next()) {
                        System.out.printf("%-3d| %-15s| %-13s| KES %-6.2f| %-18s| %s\n",
                                rs.getInt("id"), rs.getString("transaction_id"),
                                rs.getString("phone_number"), rs.getDouble("amount"),
                                rs.getString("service_name"), rs.getString("status"));
                    }
                    System.out.println();
                }
            }
        } catch (SQLException e) {
            System.out.println("❌ Error viewing transactions: " + e.getMessage());
        }
    }

    private static void showDatabaseStatistics() {
        try (Connection conn = getConnection()) {
            System.out.println("\n📊 DATABASE STATISTICS");
            System.out.println("=======================");

            try (ResultSet rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM customers")) {
                if (rs.next()) System.out.println("👥 Total Customers: " + rs.getInt(1));
            }
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*), COALESCE(SUM(amount),0) FROM transactions WHERE status='COMPLETED'")) {
                if (rs.next()) {
                    System.out.println("💰 Total Transactions: " + rs.getInt(1));
                    System.out.printf("💵 Total Revenue: KES %,.2f%n", rs.getDouble(2));
                }
            }
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) FROM services WHERE is_active=1")) {
                if (rs.next()) System.out.println("📱 Active Services: " + rs.getInt(1));
            }
            try (ResultSet rs = conn.createStatement().executeQuery(
                    "SELECT COUNT(*) FROM referrals WHERE status='CONFIRMED'")) {
                if (rs.next()) System.out.println("🎁 Successful Referrals: " + rs.getInt(1));
            }
            System.out.println();
        } catch (SQLException e) {
            System.out.println("❌ Error generating statistics: " + e.getMessage());
        }
    }
    
    private static void backupDatabase() {
        try {
            String dbPath = System.getenv("DATABASE_PATH") != null
                    ? System.getenv("DATABASE_PATH") : "mpesa_production.db";
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            String backupFile = "mpesa_backup_" + timestamp + ".db";

            // Close pool before copying to get a clean snapshot
            if (dataSource != null && !dataSource.isClosed()) dataSource.close();

            File source = new File(dbPath);
            if (source.exists()) {
                java.nio.file.Files.copy(source.toPath(), new File(backupFile).toPath());
                System.out.println("✅ Database backed up to: " + backupFile);
            } else {
                System.out.println("❌ Database file not found: " + dbPath);
            }
            // Re-initialise pool
            initializeDatabase();
        } catch (Exception e) {
            System.out.println("❌ Backup failed: " + e.getMessage());
        }
    }

    private static void restoreDatabase(Scanner scanner) {
        System.out.println("\n🔄 RESTORE DATABASE");
        System.out.println("=====================");
        System.out.println("⚠️  This will overwrite the current database!");
        System.out.print("Enter backup file path: ");
        String backupFile = scanner.nextLine().trim();

        try {
            String dbPath = System.getenv("DATABASE_PATH") != null
                    ? System.getenv("DATABASE_PATH") : "mpesa_production.db";
            File source = new File(backupFile);
            if (!source.exists()) { System.out.println("❌ Backup file not found: " + backupFile); return; }

            if (dataSource != null && !dataSource.isClosed()) dataSource.close();

            java.nio.file.Files.copy(source.toPath(), new File(dbPath).toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            System.out.println("✅ Database restored from: " + backupFile);
            initializeDatabase();
        } catch (Exception e) {
            System.out.println("❌ Restore failed: " + e.getMessage());
        }
    }

    private static void performHealthCheck() {
        System.out.println("\n🏥 DATABASE HEALTH CHECK");
        System.out.println("========================");

        boolean poolOk = dataSource != null && !dataSource.isClosed();
        System.out.println("🔗 Connection Pool: " + (poolOk ? "✅ Running" : "❌ Down"));

        if (poolOk) {
            String[] tables = {"customers", "transactions", "referrals", "loyalty_points", "promo_codes", "services"};
            try (Connection conn = getConnection()) {
                for (String table : tables) {
                    try (ResultSet rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM " + table)) {
                        rs.next();
                        System.out.println("📋 " + table + ": ✅ OK (" + rs.getInt(1) + " records)");
                    } catch (SQLException e) {
                        System.out.println("📋 " + table + ": ❌ Error - " + e.getMessage());
                    }
                }
            } catch (SQLException e) {
                System.out.println("❌ Health check failed: " + e.getMessage());
            }

            String dbPath = System.getenv("DATABASE_PATH") != null
                    ? System.getenv("DATABASE_PATH") : "mpesa_production.db";
            File dbFile = new File(dbPath);
            if (dbFile.exists()) {
                System.out.printf("💾 Database Size: %.2f MB%n", dbFile.length() / (1024.0 * 1024.0));
            }
        }
        System.out.println();
    }
    
    // ── Database utility methods ──────────────────────────────────────────────

    private static void executeUpdate(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        }
    }

    /** @deprecated Use getConnection() with try-with-resources instead. */
    public static void closeConnection() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            System.out.println("✅ Connection pool closed");
        }
    }

    public static void saveCustomer(String phone, String name, String email, String idNumber) {
        String sql = "INSERT OR REPLACE INTO customers " +
                "(phone_number, full_name, email, id_number, registration_date, last_updated) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, phone);
            stmt.setString(2, name);
            stmt.setString(3, email);
            stmt.setString(4, idNumber);
            stmt.setString(5, LocalDateTime.now().format(DATE_FORMATTER));
            stmt.setString(6, LocalDateTime.now().format(DATE_FORMATTER));
            stmt.executeUpdate();
            System.out.println("✅ Customer saved to database");
        } catch (SQLException e) {
            System.out.println("❌ Error saving customer: " + e.getMessage());
        }
    }

    public static void saveTransaction(String transactionId, String phone, double amount,
                                       String serviceName, String serviceType, String status) {
        String sql = "INSERT OR IGNORE INTO transactions " +
                "(transaction_id, phone_number, amount, service_name, service_type, status) " +
                "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, transactionId);
            stmt.setString(2, phone);
            stmt.setDouble(3, amount);
            stmt.setString(4, serviceName);
            stmt.setString(5, serviceType);
            stmt.setString(6, status);
            stmt.executeUpdate();
            System.out.println("✅ Transaction saved to database");
        } catch (SQLException e) {
            System.out.println("❌ Error saving transaction: " + e.getMessage());
        }
    }

    // ── Analytics methods ──────────────────────────────────────────────────────

    public static double getTodayRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE DATE(created_at) = DATE('now') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting today revenue: " + e.getMessage());
            return 0.0;
        }
    }

    public static double getWeeklyRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-7 days') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting weekly revenue: " + e.getMessage());
            return 0.0;
        }
    }

    public static double getMonthlyRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-30 days') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting monthly revenue: " + e.getMessage());
            return 0.0;
        }
    }

    public static double getTodayGrowth() {
        // Calculate growth compared to yesterday
        double todayRevenue = getTodayRevenue();
        double yesterdayRevenue = getYesterdayRevenue();
        return yesterdayRevenue > 0 ? ((todayRevenue - yesterdayRevenue) / yesterdayRevenue) * 100 : 0.0;
    }

    private static double getYesterdayRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE DATE(created_at) = DATE('now', '-1 day') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            return 0.0;
        }
    }

    public static double getWeeklyGrowth() {
        double weeklyRevenue = getWeeklyRevenue();
        double previousWeekRevenue = getPreviousWeekRevenue();
        return previousWeekRevenue > 0 ? ((weeklyRevenue - previousWeekRevenue) / previousWeekRevenue) * 100 : 0.0;
    }

    private static double getPreviousWeekRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-14 days') AND created_at < DATE('now', '-7 days') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            return 0.0;
        }
    }

    public static double getMonthlyGrowth() {
        double monthlyRevenue = getMonthlyRevenue();
        double previousMonthRevenue = getPreviousMonthRevenue();
        return previousMonthRevenue > 0 ? ((monthlyRevenue - previousMonthRevenue) / previousMonthRevenue) * 100 : 0.0;
    }

    private static double getPreviousMonthRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-60 days') AND created_at < DATE('now', '-30 days') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            return 0.0;
        }
    }

    public static Map<String, Integer> getServicePopularity() {
        Map<String, Integer> popularity = new LinkedHashMap<>();
        String sql = "SELECT service_name, COUNT(*) as count FROM transactions " +
                     "WHERE status = 'SUCCESS' GROUP BY service_name ORDER BY count DESC LIMIT 10";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                popularity.put(rs.getString("service_name"), rs.getInt("count"));
            }
        } catch (SQLException e) {
            System.err.println("Error getting service popularity: " + e.getMessage());
        }
        return popularity;
    }

    public static int getTotalCustomers() {
        String sql = "SELECT COUNT(*) FROM customers";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting total customers: " + e.getMessage());
            return 0;
        }
    }

    public static int getNewCustomersToday() {
        String sql = "SELECT COUNT(*) FROM customers WHERE DATE(registration_date) = DATE('now')";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting new customers today: " + e.getMessage());
            return 0;
        }
    }

    public static int getRepeatCustomers() {
        String sql = "SELECT COUNT(DISTINCT phone_number) FROM transactions " +
                     "WHERE phone_number IN (SELECT phone_number FROM customers)";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting repeat customers: " + e.getMessage());
            return 0;
        }
    }

    public static double getAverageCustomerSpending() {
        String sql = "SELECT COALESCE(AVG(amount), 0) FROM transactions WHERE status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting average customer spending: " + e.getMessage());
            return 0.0;
        }
    }

    public static int getTotalTransactions() {
        String sql = "SELECT COUNT(*) FROM transactions";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting total transactions: " + e.getMessage());
            return 0;
        }
    }

    public static int getSuccessfulTransactions() {
        String sql = "SELECT COUNT(*) FROM transactions WHERE status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting successful transactions: " + e.getMessage());
            return 0;
        }
    }

    public static int getRefundedTransactions() {
        String sql = "SELECT COUNT(*) FROM transactions WHERE status = 'REFUNDED'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting refunded transactions: " + e.getMessage());
            return 0;
        }
    }

    public static double getAverageTransactionValue() {
        String sql = "SELECT COALESCE(AVG(amount), 0) FROM transactions WHERE status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting average transaction value: " + e.getMessage());
            return 0.0;
        }
    }

    public static Map<String, Integer> getHourlyActivity() {
        Map<String, Integer> hourlyData = new LinkedHashMap<>();
        String sql = "SELECT strftime('%H', created_at) as hour, COUNT(*) as count " +
                     "FROM transactions GROUP BY hour ORDER BY hour";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String hour = rs.getString("hour");
                String timeRange = getTimeRange(hour);
                hourlyData.put(timeRange, hourlyData.getOrDefault(timeRange, 0) + rs.getInt("count"));
            }
        } catch (SQLException e) {
            System.err.println("Error getting hourly activity: " + e.getMessage());
        }
        return hourlyData;
    }

    private static String getTimeRange(String hour) {
        int h = Integer.parseInt(hour);
        int start = (h / 2) * 2;
        int end = start + 2;
        return String.format("%02d:00-%02d:00", start, end);
    }

    public static Map<String, Integer> getRefundReasons() {
        Map<String, Integer> reasons = new LinkedHashMap<>();
        String sql = "SELECT refund_reason, COUNT(*) as count FROM transactions " +
                     "WHERE status = 'REFUNDED' GROUP BY refund_reason ORDER BY count DESC";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                reasons.put(rs.getString("refund_reason"), rs.getInt("count"));
            }
        } catch (SQLException e) {
            System.err.println("Error getting refund reasons: " + e.getMessage());
        }
        return reasons;
    }

    public static double getTotalRefunds() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE status = 'REFUNDED'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting total refunds: " + e.getMessage());
            return 0.0;
        }
    }

    public static List<String> getTopCustomersBySpending(int limit) {
        List<String> topCustomers = new ArrayList<>();
        String sql = "SELECT c.full_name, COALESCE(SUM(t.amount), 0) as total_spending " +
                     "FROM customers c LEFT JOIN transactions t ON c.phone_number = t.phone_number " +
                     "WHERE t.status = 'SUCCESS' GROUP BY c.phone_number, c.full_name " +
                     "ORDER BY total_spending DESC LIMIT ?";
        try (Connection conn = getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, limit);
            ResultSet rs = stmt.executeQuery();
            int rank = 1;
            while (rs.next()) {
                String name = rs.getString("full_name");
                double spending = rs.getDouble("total_spending");
                topCustomers.add(String.format("%s - %s", name, currencyFormat.format(spending)));
                rank++;
            }
        } catch (SQLException e) {
            System.err.println("Error getting top customers: " + e.getMessage());
        }
        return topCustomers;
    }

    private static final DecimalFormat currencyFormat = new DecimalFormat("KES #,##0.00");

    public static int getActiveUsers() {
        String sql = "SELECT COUNT(DISTINCT phone_number) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-1 hour')";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting active users: " + e.getMessage());
            return 0;
        }
    }

    public static int getPendingTransactions() {
        String sql = "SELECT COUNT(*) FROM transactions WHERE status = 'PENDING'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting pending transactions: " + e.getMessage());
            return 0;
        }
    }

    public static double getCurrentHourRevenue() {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
                     "WHERE created_at >= DATE('now', '-1 hour') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getDouble(1) : 0.0;
        } catch (SQLException e) {
            System.err.println("Error getting current hour revenue: " + e.getMessage());
            return 0.0;
        }
    }

    public static int getServicesDeliveredToday() {
        String sql = "SELECT COUNT(*) FROM transactions " +
                     "WHERE DATE(created_at) = DATE('now') AND status = 'SUCCESS'";
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            System.err.println("Error getting services delivered today: " + e.getMessage());
            return 0;
        }
    }
}
