package com.mpesa;

import java.util.logging.*;
import java.io.IOException;

public class ProductionLogger {
    private static final Logger logger = Logger.getLogger(ProductionLogger.class.getName());
    
    public static void main(String[] args) {
        System.out.println("📝 PRODUCTION LOGGING SYSTEM");
        System.out.println("=============================");
        
        try {
            // Configure logger
            configureLogger();
            
            System.out.println("✅ Production logging system initialized");
            System.out.println("📄 Log files: mpesa_production.log, mpesa_errors.log, mpesa_audit.log");
            
            // Test logging
            logInfo("Production logging system started");
            logWarning("This is a warning message");
            logError("This is an error message", null, null, null);
            
        } catch (Exception e) {
            System.err.println("❌ Failed to initialize logger: " + e.getMessage());
        }
    }
    
    private static void configureLogger() {
        try {
            // Configure file handlers
            FileHandler fileHandler = new FileHandler("mpesa_production.log", 1024 * 1024, 10, true);
            fileHandler.setFormatter(new SimpleFormatter());
            
            FileHandler errorHandler = new FileHandler("mpesa_errors.log", 1024 * 1024, 10, true);
            errorHandler.setFormatter(new SimpleFormatter());
            errorHandler.setLevel(Level.SEVERE);
            
            FileHandler auditHandler = new FileHandler("mpesa_audit.log", 1024 * 1024, 10, true);
            auditHandler.setFormatter(new SimpleFormatter());
            auditHandler.setLevel(Level.INFO);
            
            // Add handlers to logger
            logger.addHandler(fileHandler);
            logger.addHandler(errorHandler);
            logger.addHandler(auditHandler);
            
            // Set log level
            logger.setLevel(Level.ALL);
            
            System.out.println("✅ Logger configured successfully");
            
        } catch (IOException e) {
            System.err.println("❌ Failed to configure logger: " + e.getMessage());
        }
    }
    
    // Public logging methods
    public static void logInfo(String message) {
        logInfo(message, null, null);
    }
    
    public static void logInfo(String message, String userId, String sessionId) {
        String logMessage = formatLogMessage(Level.INFO, message, userId, sessionId, null);
        logger.info(logMessage);
    }
    
    public static void logWarning(String message) {
        logWarning(message, null, null);
    }
    
    public static void logWarning(String message, String userId, String sessionId) {
        String logMessage = formatLogMessage(Level.WARNING, message, userId, sessionId, null);
        logger.warning(logMessage);
    }
    
    public static void logError(String message, String userId, String sessionId, Throwable throwable) {
        String logMessage = formatLogMessage(Level.SEVERE, message, userId, sessionId, throwable);
        logger.severe(logMessage);
    }
    
    public static void logAudit(String action, String userId, String details) {
        String auditMessage = String.format("AUDIT: %s | User: %s | %s", action, userId, details);
        String logMessage = formatLogMessage(Level.INFO, auditMessage, userId, null, null);
        logger.info(logMessage);
    }
    
    public static void logTransaction(String transactionId, String phone, String amount, String status, String details) {
        String transactionMessage = String.format("TRANSACTION: %s | Phone: %s | Amount: KES %s | Status: %s | %s", 
            transactionId, phone, amount, status, details);
        String logMessage = formatLogMessage(Level.INFO, transactionMessage, phone, null, null);
        logger.info(logMessage);
    }
    
    public static void logApiCall(String endpoint, String method, String userId, int responseCode, long responseTime) {
        String apiMessage = String.format("API: %s %s | User: %s | Response: %d | Time: %dms", 
            method, endpoint, userId, responseCode, responseTime);
        String logMessage = formatLogMessage(Level.INFO, apiMessage, userId, null, null);
        logger.info(logMessage);
    }
    
    public static void logSecurityEvent(String event, String userId, String ipAddress, String details) {
        String securityMessage = String.format("SECURITY: %s | User: %s | IP: %s | %s", 
            event, userId, ipAddress, details);
        String logMessage = formatLogMessage(Level.WARNING, securityMessage, userId, null, null);
        logger.warning(logMessage);
    }
    
    public static void logPerformance(String operation, long duration, String details) {
        String performanceMessage = String.format("PERFORMANCE: %s | Duration: %dms | %s", 
            operation, duration, details);
        String logMessage = formatLogMessage(Level.INFO, performanceMessage, null, null, null);
        logger.info(logMessage);
    }
    
    // Utility methods
    private static String formatLogMessage(Level level, String message, String userId, String sessionId, Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        sb.append(java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        sb.append(" [").append(level).append("]");
        
        if (userId != null) {
            sb.append(" [User: ").append(userId).append("]");
        }
        
        if (sessionId != null) {
            sb.append(" [Session: ").append(sessionId).append("]");
        }
        
        sb.append(" ").append(message);
        
        if (throwable != null) {
            sb.append("\n").append(getStackTrace(throwable));
        }
        
        return sb.toString();
    }
    
    private static String getStackTrace(Throwable throwable) {
        java.io.StringWriter sw = new java.io.StringWriter();
        java.io.PrintWriter pw = new java.io.PrintWriter(sw);
        throwable.printStackTrace(pw);
        return sw.toString();
    }
}
