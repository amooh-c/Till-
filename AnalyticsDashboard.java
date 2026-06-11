package com.mpesa;

import java.util.*;
import java.text.*;

public class AnalyticsDashboard {
    private static final DecimalFormat currencyFormat = new DecimalFormat("KES #,##0.00");
    
    public static void main(String[] args) {
        System.out.println("=====================================");
        System.out.println("📊 ANALYTICS DASHBOARD 📊");
        System.out.println("=====================================");
        System.out.println("View your business analytics");
        System.out.println("=====================================");
        
        // Generate sample analytics data
        generateRevenueReport();
        showPopularServices();
        displayCustomerAnalytics();
        showTransactionMetrics();
        displayPeakHours();
        showRefundAnalysis();
        
        System.out.println();
        System.out.println("📈 Export Options:");
        System.out.println("1. Generate CSV report");
        System.out.println("2. Generate customer report");
        System.out.println("3. Exit");
        System.out.println();
        
        Scanner scanner = AppScanner.get();
        
        try {
            System.out.print("Enter choice (1-3): ");
            String choice = scanner.nextLine().trim();
            
            switch (choice) {
                case "1":
                    exportReport();
                    break;
                case "2":
                    generateCustomerReport();
                    break;
                case "3":
                    System.out.println("Exiting...");
                    return;
                default:
                    System.out.println("Invalid choice. Please try again.");
            }
        } finally {
        }
    }
    
    public static void showDashboard() {
        System.out.println("=====================================");
        System.out.println("📊 ANALYTICS DASHBOARD 📊");
        System.out.println("=====================================");
        
        // Generate sample analytics data
        generateRevenueReport();
        showPopularServices();
        displayCustomerAnalytics();
        showTransactionMetrics();
        displayPeakHours();
        showRefundAnalysis();
        
        System.out.println("=====================================\n");
    }
    
    private static void generateRevenueReport() {
        System.out.println("💰 REVENUE REPORT");
        System.out.println("==================");
        
        try {
            // Get real revenue data from database
            double todayRevenue = ProductionDatabase.getTodayRevenue();
            double weeklyRevenue = ProductionDatabase.getWeeklyRevenue();
            double monthlyRevenue = ProductionDatabase.getMonthlyRevenue();
            
            double todayGrowth = ProductionDatabase.getTodayGrowth();
            double weeklyGrowth = ProductionDatabase.getWeeklyGrowth();
            double monthlyGrowth = ProductionDatabase.getMonthlyGrowth();
            
            System.out.println("Today:      " + currencyFormat.format(todayRevenue) + " (+" + todayGrowth + "%)");
            System.out.println("This Week:  " + currencyFormat.format(weeklyRevenue) + " (+" + weeklyGrowth + "%)");
            System.out.println("This Month: " + currencyFormat.format(monthlyRevenue) + " (+" + monthlyGrowth + "%)");
        } catch (Exception e) {
            System.err.println("Error fetching revenue data: " + e.getMessage());
            // Fallback to zero values if database query fails
            System.out.println("Today:      " + currencyFormat.format(0.00) + " (+0.0%)");
            System.out.println("This Week:  " + currencyFormat.format(0.00) + " (+0.0%)");
            System.out.println("This Month: " + currencyFormat.format(0.00) + " (+0.0%)");
        }
        System.out.println();
    }
    
    private static void showPopularServices() {
        System.out.println("🔥 POPULAR SERVICES");
        System.out.println("==================");
        
        try {
            // Get real service popularity data from database
            Map<String, Integer> servicePopularity = ProductionDatabase.getServicePopularity();
            
            System.out.println("Service                    | Sales | Revenue");
            System.out.println("---------------------------|-------|---------");
            
            Map<String, ServiceManager.ServicePackage> services = ServiceManager.getAllServices();
            
            for (Map.Entry<String, Integer> entry : servicePopularity.entrySet()) {
                String serviceName = entry.getKey();
                int sales = entry.getValue();
                
                // Extract amount from service name
                String amountStr = serviceName.split("KES ")[1].split("\\)")[0];
                double revenue = sales * Double.parseDouble(amountStr);
                
                System.out.printf("%-26s | %-5d | %s\n", serviceName, sales, currencyFormat.format(revenue));
            }
        } catch (Exception e) {
            System.err.println("Error fetching service popularity data: " + e.getMessage());
            System.out.println("No service data available");
        }
        System.out.println();
    }
    
    private static void displayCustomerAnalytics() {
        System.out.println("👥 CUSTOMER ANALYTICS");
        System.out.println("=====================");
        
        try {
            // Get real customer data from database
            int totalCustomers = ProductionDatabase.getTotalCustomers();
            int newCustomersToday = ProductionDatabase.getNewCustomersToday();
            int repeatCustomers = ProductionDatabase.getRepeatCustomers();
            double avgSpending = ProductionDatabase.getAverageCustomerSpending();
            
            System.out.println("Total Customers:     " + totalCustomers);
            System.out.println("New Today:           " + newCustomersToday);
            System.out.println("Repeat Customers:    " + repeatCustomers + " (" + String.format("%.1f", totalCustomers > 0 ? (double)repeatCustomers/totalCustomers*100 : 0) + "%)");
            System.out.println("Avg. Spending:       " + currencyFormat.format(avgSpending));
        } catch (Exception e) {
            System.err.println("Error fetching customer data: " + e.getMessage());
            System.out.println("Total Customers:     0");
            System.out.println("New Today:           0");
            System.out.println("Repeat Customers:    0 (0.0%)");
            System.out.println("Avg. Spending:       " + currencyFormat.format(0.00));
        }
        System.out.println();
    }
    
    private static void showTransactionMetrics() {
        System.out.println("📈 TRANSACTION METRICS");
        System.out.println("======================");
        
        try {
            // Get real transaction data from database
            int totalTransactions = ProductionDatabase.getTotalTransactions();
            int successfulTransactions = ProductionDatabase.getSuccessfulTransactions();
            int refundedTransactions = ProductionDatabase.getRefundedTransactions();
            double successRate = totalTransactions > 0 ? (double) successfulTransactions / totalTransactions * 100 : 0;
            double avgTransactionValue = ProductionDatabase.getAverageTransactionValue();
            
            System.out.println("Total Transactions:  " + totalTransactions);
            System.out.println("Successful:          " + successfulTransactions + " (" + String.format("%.1f", successRate) + "%)");
            System.out.println("Refunded:            " + refundedTransactions + " (" + String.format("%.1f", totalTransactions > 0 ? (double)refundedTransactions/totalTransactions*100 : 0) + "%)");
            System.out.println("Success Rate:         " + String.format("%.1f", successRate) + "%");
            System.out.println("Avg. Transaction:    " + currencyFormat.format(avgTransactionValue));
        } catch (Exception e) {
            System.err.println("Error fetching transaction data: " + e.getMessage());
            System.out.println("Total Transactions:  0");
            System.out.println("Successful:          0 (0.0%)");
            System.out.println("Refunded:            0 (0.0%)");
            System.out.println("Success Rate:         0.0%");
            System.out.println("Avg. Transaction:    " + currencyFormat.format(0.00));
        }
        System.out.println();
    }
    
    private static void displayPeakHours() {
        System.out.println("⏰ PEAK ACTIVITY HOURS");
        System.out.println("======================");
        
        try {
            // Get real hourly activity data from database
            Map<String, Integer> hourlyActivity = ProductionDatabase.getHourlyActivity();
            
            System.out.println("Time Period   | Transactions");
            System.out.println("-------------|-------------");
            
            for (Map.Entry<String, Integer> entry : hourlyActivity.entrySet()) {
                System.out.printf("%-12s | %-11d\n", entry.getKey(), entry.getValue());
            }
        } catch (Exception e) {
            System.err.println("Error fetching hourly activity data: " + e.getMessage());
            System.out.println("No hourly activity data available");
        }
        System.out.println();
    }
    
    private static void showRefundAnalysis() {
        System.out.println("🔄 REFUND ANALYSIS");
        System.out.println("==================");
        
        try {
            // Get real refund data from database
            Map<String, Integer> refundReasons = ProductionDatabase.getRefundReasons();
            double totalRefunds = ProductionDatabase.getTotalRefunds();
            
            System.out.println("Total Refunded: " + currencyFormat.format(totalRefunds));
            System.out.println();
            System.out.println("Refund Reasons:");
            System.out.println("---------------------------");
            
            for (Map.Entry<String, Integer> entry : refundReasons.entrySet()) {
                System.out.printf("%-18s | %d\n", entry.getKey(), entry.getValue());
            }
        } catch (Exception e) {
            System.err.println("Error fetching refund data: " + e.getMessage());
            System.out.println("Total Refunded: " + currencyFormat.format(0.00));
            System.out.println();
            System.out.println("Refund Reasons:");
            System.out.println("---------------------------");
            System.out.println("No refund data available");
        }
        System.out.println();
    }
    
    public static void generateCustomerReport() {
        System.out.println(" CUSTOMER ANALYTICS REPORT");
        System.out.println("===============================");
        
        try {
            // Get real customer data from database
            int totalCustomers = ProductionDatabase.getTotalCustomers();
            int newCustomersToday = ProductionDatabase.getNewCustomersToday();
            int repeatCustomers = ProductionDatabase.getRepeatCustomers();
            double avgSpending = ProductionDatabase.getAverageCustomerSpending();
            
            System.out.println("Total Customers: " + totalCustomers);
            System.out.println("New Customers Today: " + newCustomersToday);
            double repeatPercentage = totalCustomers > 0 ? (double) repeatCustomers / totalCustomers * 100 : 0;
            System.out.println("Repeat Customers: " + repeatCustomers + " (" + String.format("%.1f", repeatPercentage) + "%)");
            System.out.println("Average Spending: " + currencyFormat.format(avgSpending));
            
            // Get top customers
            List<String> topCustomers = ProductionDatabase.getTopCustomersBySpending(10);
            System.out.println("Top 10 Customers by Spending:");
            for (int i = 0; i < topCustomers.size(); i++) {
                System.out.println((i + 1) + ". " + topCustomers.get(i));
            }
        } catch (Exception e) {
            System.err.println("Error generating customer report: " + e.getMessage());
            System.out.println("Total Customers: 0");
            System.out.println("New Customers Today: 0");
            System.out.println("Repeat Customers: 0 (0.0%)");
            System.out.println("Average Spending: " + currencyFormat.format(0.00));
            System.out.println("Top 10 Customers by Spending:");
            System.out.println("No customer data available");
        }
        System.out.println();
    }
    
    public static void exportReport() {
        System.out.println(" EXPORTING REPORT...");
        System.out.println("=========================");
        
        try {
            String timestamp = new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
            String filename = "analytics_report_" + timestamp + ".csv";
            
            java.io.PrintWriter writer = new java.io.PrintWriter(new java.io.FileWriter(filename));
            
            // Write CSV header
            writer.println("Metric,Value");
            
            // Write revenue data
            writer.println("Today Revenue," + ProductionDatabase.getTodayRevenue());
            writer.println("Weekly Revenue," + ProductionDatabase.getWeeklyRevenue());
            writer.println("Monthly Revenue," + ProductionDatabase.getMonthlyRevenue());
            
            // Write transaction data
            writer.println("Total Transactions," + ProductionDatabase.getTotalTransactions());
            writer.println("Successful Transactions," + ProductionDatabase.getSuccessfulTransactions());
            writer.println("Refunded Transactions," + ProductionDatabase.getRefundedTransactions());
            
            // Write customer data
            writer.println("Total Customers," + ProductionDatabase.getTotalCustomers());
            writer.println("New Customers Today," + ProductionDatabase.getNewCustomersToday());
            writer.println("Average Spending," + ProductionDatabase.getAverageCustomerSpending());
            
            writer.close();
            
            System.out.println("Report exported to: " + filename);
            System.out.println("Format: CSV (Comma-separated)");
            System.out.println("Data: Revenue, transactions, customer metrics");
            System.out.println(" Export completed!");
            System.out.println("========================\n");
        } catch (Exception e) {
            System.err.println("Error exporting report: " + e.getMessage());
            System.out.println(" Export failed!");
            System.out.println("========================\n");
        }
    }
    
    public static void showRealTimeMetrics() {
        System.out.println(" REAL-TIME METRICS");
        System.out.println("===================");
        
        try {
            // Get real-time data from database
            int activeUsers = ProductionDatabase.getActiveUsers();
            int pendingTransactions = ProductionDatabase.getPendingTransactions();
            double currentHourRevenue = ProductionDatabase.getCurrentHourRevenue();
            int servicesDelivered = ProductionDatabase.getServicesDeliveredToday();
            
            System.out.println("Active Users:        " + activeUsers);
            System.out.println("Pending Transactions: " + pendingTransactions);
            System.out.println("Current Hour Revenue: " + currencyFormat.format(currentHourRevenue));
            System.out.println("Services Delivered:   " + servicesDelivered);
        } catch (Exception e) {
            System.err.println("Error fetching real-time metrics: " + e.getMessage());
            System.out.println("Active Users:        0");
            System.out.println("Pending Transactions: 0");
            System.out.println("Current Hour Revenue: " + currencyFormat.format(0.00));
            System.out.println("Services Delivered:   0");
        }
        System.out.println();
        
        System.out.println("🔄 Auto-refreshing every 30 seconds...");
        System.out.println("Press Ctrl+C to stop real-time monitoring\n");
    }
}
