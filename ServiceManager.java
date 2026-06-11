package com.mpesa;

import java.util.*;

public class ServiceManager {
    // Using a List so multiple services at the same price are all preserved.
    // Lookup by amount returns the first match; all services are iterable.
    private static final List<ServicePackage> serviceList = new ArrayList<>();
    // Legacy map kept for fast single-lookup; populated alongside the list.
    private static final Map<String, ServicePackage> availableServices = new LinkedHashMap<>();
    
    // Initialize with default services - you can customize these!
    static {
        // DATA SERVICES// buy once per day
        addService("19", "Data", "1gb for 1 hour", "DATA");
        addService("50", "Data", "1.5GB for 3 hours", "DATA");
        addService("55", "Data", "1.25GB till midnight", "DATA");
        addService("20", "Data", "1GB for 24 hours", "DATA");
        addService("99", "Data", "1GB for 24 hours", "DATA");
        addService("49", "Data", "1 350MB for 7 days", "DATA");
        addService("300", "Data", "2.5GB for 7 days", "DATA");
        addService("700", "Data", "6GB for 7 days", "DATA");

        // DATA SERVICES// unlimited purchase
        addService("23", "Data", "1GB for 1 hours", "DATA");
        addService("50", "Data", "1.5GB for 3 hours", "DATA");
        addService("110", "Data", "2GB for 24 hours", "DATA");
        
        // VOICE MINUTES unlimited purchase
        addService("22", "Minutes", "45 minutes for 3 hours", "MINUTES");
        addService("51", "Minutes", "50minutes for midnight", "MINUTES");
        addService("75", "Minutes", "100minutes for midnight", "MINUTES");
        
        // SMS BUNDLES
        addService("5", "SMS", "20 SMS for 24 hours", "SMS");
        addService("10", "SMS", "200 SMS for 24 hours", "SMS");
        addService("30", "SMS", "10000 SMS for 7 days", "SMS");
        addService("101", "SMS", "15000 SMS for 30 days", "SMS");
        addService("201", "SMS", "3500 SMS for 30 days", "SMS");
        
        // MIXED BUNDLES
        addService("40", "Bundle", "1GB + 100 minutes", "BUNDLE");
        addService("80", "Bundle", "2GB + 300 minutes + 500 SMS", "BUNDLE");
        addService("120", "Bundle", "3GB + 500 minutes + 1000 SMS", "BUNDLE");
        
        // WALLET TOP-UP
        addService("5", "Wallet", "Wallet Top-up", "WALLET");
        addService("10", "Wallet", "Wallet Top-up", "WALLET");
        addService("25", "Wallet", "Wallet Top-up", "WALLET");
        addService("50", "Wallet", "Wallet Top-up", "WALLET");
        addService("100", "Wallet", "Wallet Top-up", "WALLET");
    }
    
    public static void main(String[] args) {
        System.out.println("🔧 SERVICE MANAGER");
        System.out.println("==================");
        System.out.println("1. Display all services");
        System.out.println("2. Add new service");
        System.out.println("3. Remove service");
        System.out.println("4. Update service");
        System.out.println("5. Exit");
        System.out.println();
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.print("Enter choice (1-5): ");
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        displayAllServices();
                        break;
                    case "2":
                        addNewService(scanner);
                        break;
                    case "3":
                        removeService(scanner);
                        break;
                    case "4":
                        updateService(scanner);
                        break;
                    case "5":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
            }
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("ServiceManager validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("ServiceManager system error", null, null, e);
        } finally {
        }
    }
    
    private static void addNewService(Scanner scanner) {
        System.out.print("Enter amount: ");
        String amount = scanner.nextLine().trim();
        
        System.out.print("Enter type: ");
        String type = scanner.nextLine().trim();
        
        System.out.print("Enter description: ");
        String description = scanner.nextLine().trim();
        
        System.out.print("Enter category: ");
        String category = scanner.nextLine().trim();
        
        addService(amount, type, description, category);
        System.out.println("✅ Service added successfully!");
        ProductionLogger.logInfo("New service added: " + type + " - " + amount + " KES");
    }
    
    private static void removeService(Scanner scanner) {
        System.out.print("Enter amount to remove: ");
        String amount = scanner.nextLine().trim();
        
        if (availableServices.containsKey(amount)) {
            availableServices.remove(amount);
            System.out.println("✅ Service removed successfully!");
            ProductionLogger.logInfo("Service removed: " + amount + " KES");
        } else {
            System.out.println("❌ Service not found!");
            ProductionLogger.logWarning("Attempted to remove non-existent service: " + amount + " KES");
        }
    }
    
    private static void updateService(Scanner scanner) {
        System.out.print("Enter amount to update: ");
        String amount = scanner.nextLine().trim();
        
        if (availableServices.containsKey(amount)) {
            ServicePackage service = availableServices.get(amount);
            
            System.out.println("Current service: " + service.getDescription());
            System.out.print("Enter new type: ");
            String type = scanner.nextLine().trim();
            
            System.out.print("Enter new description: ");
            String description = scanner.nextLine().trim();
            
            System.out.print("Enter new category: ");
            String category = scanner.nextLine().trim();
            
            service.setType(type);
            service.setDescription(description);
            service.setCategory(category);
            
            System.out.println("✅ Service updated successfully!");
        } else {
            System.out.println("❌ Service not found!");
        }
    }
    
    public static void addService(String amount, String type, String description, String category) {
        ServicePackage pkg = new ServicePackage(amount, type, description, category);
        serviceList.add(pkg);
        // Map stores first entry for a given amount (for backward-compat lookups)
        availableServices.putIfAbsent(amount, pkg);
    }

    public static void removeService(String amount) {
        serviceList.removeIf(s -> s.getAmount().equals(amount));
        availableServices.remove(amount);
    }

    public static void updateService(String amount, String type, String description, String category) {
        removeService(amount);
        addService(amount, type, description, category);
    }

    public static ServicePackage getService(String amount) {
        return availableServices.get(amount);
    }

    public static Map<String, ServicePackage> getAllServices() {
        return new LinkedHashMap<>(availableServices);
    }

    /** Returns all services including duplicates at the same price. */
    public static List<ServicePackage> getAllServicesList() {
        return new ArrayList<>(serviceList);
    }
    
    public static void displayAllServices() {
        System.out.println("=== AVAILABLE SERVICES ===");
        System.out.println("Amount | Type    | Description");
        System.out.println("--------|---------|------------");

        List<ServicePackage> sorted = new ArrayList<>(serviceList);
        sorted.sort(Comparator.comparingDouble(s -> Double.parseDouble(s.getAmount())));

        for (ServicePackage service : sorted) {
            System.out.printf("KES %-4s | %-7s | %s\n",
                    service.getAmount(), service.getType(), service.getDescription());
        }
        System.out.println("========================\n");
    }
    
    public static void displayServicesByCategory(String category) {
        System.out.println("=== " + category.toUpperCase() + " SERVICES ===");
        System.out.println("Amount | Description");
        System.out.println("--------|------------");
        
        List<String> sortedAmounts = new ArrayList<>();
        for (Map.Entry<String, ServicePackage> entry : availableServices.entrySet()) {
            if (entry.getValue().getCategory().equals(category)) {
                sortedAmounts.add(entry.getKey());
            }
        }
        Collections.sort(sortedAmounts);
        
        for (String amount : sortedAmounts) {
            ServicePackage service = availableServices.get(amount);
            System.out.printf("KES %-4s | %s\n", amount, service.getDescription());
        }
        System.out.println("========================\n");
    }
    
    public static void setupCustomServices() {
        Scanner scanner = AppScanner.get();
        
        System.out.println("🔧 SERVICE SETUP WIZARD");
        System.out.println("===================");
        System.out.println("1. Add new service");
        System.out.println("2. Remove existing service");
        System.out.println("3. Update existing service");
        System.out.println("4. View all services");
        System.out.println("5. View services by category");
        System.out.println("6. Reset to default services");
        System.out.print("Choose option (1-6): ");
        
        int choice = Integer.parseInt(scanner.nextLine().trim());
        
        switch (choice) {
            case 1:
                addNewService(scanner);
                break;
            case 2:
                removeExistingService(scanner);
                break;
            case 3:
                updateExistingService(scanner);
                break;
            case 4:
                displayAllServices();
                break;
            case 5:
                viewServicesByCategory(scanner);
                break;
            case 6:
                resetToDefault();
                break;
        }
    }
    
        
    private static void removeExistingService(Scanner scanner) {
        System.out.println("\n=== REMOVE SERVICE ===");
        displayAllServices();
        System.out.print("Enter Amount to Remove: ");
        String amount = scanner.nextLine().trim();
        
        if (availableServices.containsKey(amount)) {
            removeService(amount);
            System.out.println("✅ Service removed successfully!");
        } else {
            System.out.println("❌ Service not found!");
        }
        displayAllServices();
    }
    
    private static void updateExistingService(Scanner scanner) {
        System.out.println("\n=== UPDATE SERVICE ===");
        displayAllServices();
        System.out.print("Enter Amount to Update: ");
        String amount = scanner.nextLine().trim();
        
        if (availableServices.containsKey(amount)) {
            System.out.print("Enter New Type: ");
            String type = scanner.nextLine().trim();
            
            System.out.print("Enter New Description: ");
            String description = scanner.nextLine().trim();
            
            System.out.print("Enter New Category: ");
            String category = scanner.nextLine().trim().toUpperCase();
            
            updateService(amount, type, description, category);
            System.out.println("✅ Service updated successfully!");
        } else {
            System.out.println("❌ Service not found!");
        }
        displayAllServices();
    }
    
    private static void viewServicesByCategory(Scanner scanner) {
        System.out.println("\n=== VIEW BY CATEGORY ===");
        System.out.println("1. Data Services");
        System.out.println("2. Voice Minutes");
        System.out.println("3. SMS Bundles");
        System.out.println("4. Mixed Bundles");
        System.out.println("5. Wallet Top-up");
        System.out.print("Choose category (1-5): ");
        
        int choice = Integer.parseInt(scanner.nextLine().trim());
        String category = "";
        
        switch (choice) {
            case 1: category = "DATA"; break;
            case 2: category = "MINUTES"; break;
            case 3: category = "SMS"; break;
            case 4: category = "BUNDLE"; break;
            case 5: category = "WALLET"; break;
        }
        
        displayServicesByCategory(category);
    }
    
    private static void resetToDefault() {
        serviceList.clear();
        availableServices.clear();

        addService("10", "Data", "500MB for 1 day", "DATA");
        addService("20", "Data", "1GB for 7 days", "DATA");
        addService("50", "Data", "2.5GB for 30 days", "DATA");
        addService("100", "Data", "5GB for 30 days", "DATA");

        addService("15", "Minutes", "75 minutes", "MINUTES");
        addService("30", "Minutes", "200 minutes", "MINUTES");
        addService("75", "Minutes", "600 minutes", "MINUTES");

        addService("25", "SMS", "250 SMS", "SMS");
        addService("60", "SMS", "800 SMS", "SMS");

        addService("40", "Bundle", "1GB + 100 minutes", "BUNDLE");
        addService("80", "Bundle", "2GB + 300 minutes + 500 SMS", "BUNDLE");

        System.out.println("✅ Services reset to default!");
        displayAllServices();
    }
    
    static class ServicePackage {
        private String amount;
        private String type;
        private String description;
        private String category;
        
        public ServicePackage(String amount, String type, String description, String category) {
            this.amount = amount;
            this.type = type;
            this.description = description;
            this.category = category;
        }
        
        // Getters
        public String getAmount() { return amount; }
        public String getType() { return type; }
        public String getDescription() { return description; }
        public String getCategory() { return category; }
        
        // Setters
        public void setType(String type) { this.type = type; }
        public void setDescription(String description) { this.description = description; }
        public void setCategory(String category) { this.category = category; }
    }
}
