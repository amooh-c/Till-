package com.mpesa;

import java.util.*;

public class PromoCodeManager {
    private static final Map<String, PromoCode> activePromos = new HashMap<>();
    
    static {
        // Initialize some promo codes
        addPromoCode("WELCOME10", 10, 0.10, "Welcome bonus - 10% off", 100);
        addPromoCode("DATA20", 20, 0.20, "Data special - 20% off", 50);
        addPromoCode("FRIDAY15", 15, 0.15, "Friday special - 15% off", 75);
        addPromoCode("LOYALTY25", 25, 0.25, "Loyalty reward - 25% off", 25);
    }
    
    public static void main(String[] args) {
        System.out.println("🎫 PROMO CODE MANAGER");
        System.out.println("=====================");
        System.out.println("1. Show active promos");
        System.out.println("2. Create custom promo");
        System.out.println("3. Generate promo report");
        System.out.println("4. Exit");
        System.out.println();
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.print("Enter choice (1-4): ");
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        showActivePromos();
                        break;
                    case "2":
                        createCustomPromo();
                        break;
                    case "3":
                        generatePromoReport();
                        break;
                    case "4":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
                
                System.out.println();
            }
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("PromoCodeManager validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("PromoCodeManager system error", null, null, e);
        } finally {
        }
    }
    
    public static void addPromoCode(String code, int minAmount, double discountPercent, String description, int maxUses) {
        activePromos.put(code.toUpperCase(), new PromoCode(code, minAmount, discountPercent, description, maxUses));
    }
    
    public static boolean validatePromoCode(String code, double purchaseAmount) {
        PromoCode promo = activePromos.get(code.toUpperCase());
        
        if (promo == null) {
            System.out.println("❌ Invalid promo code: " + code);
            return false;
        }
        
        if (promo.getUsesRemaining() <= 0) {
            System.out.println("❌ Promo code expired: " + code);
            return false;
        }
        
        if (purchaseAmount < promo.getMinAmount()) {
            System.out.println("❌ Minimum amount not met for promo: " + code);
            System.out.println("   Required: KES " + promo.getMinAmount());
            System.out.println("   Your amount: KES " + purchaseAmount);
            return false;
        }
        
        return true;
    }
    
    public static double applyPromoCode(String code, double originalAmount) {
        PromoCode promo = activePromos.get(code.toUpperCase());
        
        if (promo == null) {
            return originalAmount;
        }
        
        double discount = originalAmount * promo.getDiscountPercent();
        double finalAmount = originalAmount - discount;
        
        // Use the promo
        promo.usePromo();
        
        System.out.println("🎉 PROMO CODE APPLIED:");
        System.out.println("======================");
        System.out.println("Code: " + code.toUpperCase());
        System.out.println("Description: " + promo.getDescription());
        System.out.println("Original Amount: KES " + originalAmount);
        System.out.println("Discount: KES " + String.format("%.2f", discount));
        System.out.println("Final Amount: KES " + String.format("%.2f", finalAmount));
        System.out.println("Uses Remaining: " + promo.getUsesRemaining());
        System.out.println();
        
        return finalAmount;
    }
    
    public static void showActivePromos() {
        System.out.println("🎫 ACTIVE PROMO CODES");
        System.out.println("=====================");
        
        if (activePromos.isEmpty()) {
            System.out.println("No active promo codes");
            return;
        }
        
        System.out.println("Code      | Min Amount | Discount | Description           | Uses Left");
        System.out.println("----------|------------|----------|----------------------|----------");
        
        for (PromoCode promo : activePromos.values()) {
            System.out.printf("%-9s | KES %-7d | %-8s | %-20s | %-8d\n",
                promo.getCode(),
                promo.getMinAmount(),
                (int)(promo.getDiscountPercent() * 100) + "%",
                promo.getDescription(),
                promo.getUsesRemaining());
        }
        System.out.println();
    }
    
    public static void createCustomPromo() {
        Scanner scanner = AppScanner.get();
        
        try {
            System.out.println("🎫 CREATE CUSTOM PROMO");
            System.out.println("======================");
            
            System.out.print("Enter promo code: ");
            String code = scanner.nextLine().trim().toUpperCase();
            
            System.out.print("Enter minimum amount (KES): ");
            int minAmount = Integer.parseInt(scanner.nextLine().trim());
            
            System.out.print("Enter discount percentage (e.g., 15 for 15%): ");
            double discountPercent = Double.parseDouble(scanner.nextLine().trim()) / 100;
            
            System.out.print("Enter description: ");
            String description = scanner.nextLine().trim();
            
            System.out.print("Enter maximum uses: ");
            int maxUses = Integer.parseInt(scanner.nextLine().trim());
            
            addPromoCode(code, minAmount, discountPercent, description, maxUses);
            
            System.out.println("✅ Promo code created successfully!");
            showActivePromos();
        } finally {
        }
    }
    
    public static void generatePromoReport() {
        System.out.println("📊 PROMO CODE REPORT");
        System.out.println("====================");
        
        int totalPromos = activePromos.size();
        int totalUses = 0;
        double totalDiscounts = 0;
        
        for (PromoCode promo : activePromos.values()) {
            totalUses += promo.getTotalUses();
            // Simulate total discounts (would calculate from actual usage)
            totalDiscounts += promo.getTotalUses() * promo.getMinAmount() * promo.getDiscountPercent();
        }
        
        System.out.println("Total Active Promos: " + totalPromos);
        System.out.println("Total Uses: " + totalUses);
        System.out.println("Total Discounts Given: KES " + String.format("%.2f", totalDiscounts));
        System.out.println();
        
        System.out.println("Top Performing Promos:");
        System.out.println("Code      | Uses | Success Rate");
        System.out.println("----------|------|-------------");
        
        // Sort by usage and show top 3
        List<PromoCode> sortedPromos = new ArrayList<>(activePromos.values());
        sortedPromos.sort((a, b) -> Integer.compare(b.getTotalUses(), a.getTotalUses()));
        
        for (int i = 0; i < Math.min(3, sortedPromos.size()); i++) {
            PromoCode promo = sortedPromos.get(i);
            double successRate = promo.getMaxUses() > 0 ? 
                (double) promo.getTotalUses() / promo.getMaxUses() * 100 : 0;
            
            System.out.printf("%-9s | %-4d | %.1f%%\n",
                promo.getCode(),
                promo.getTotalUses(),
                successRate);
        }
        System.out.println();
    }
    
    static class PromoCode {
        private String code;
        private int minAmount;
        private double discountPercent;
        private String description;
        private int maxUses;
        private int originalMaxUses;
        private int totalUses;
        
        public PromoCode(String code, int minAmount, double discountPercent, String description, int maxUses) {
            this.code = code;
            this.minAmount = minAmount;
            this.discountPercent = discountPercent;
            this.description = description;
            this.maxUses = maxUses;
            this.originalMaxUses = maxUses;
            this.totalUses = 0;
        }
        
        public void usePromo() {
            if (maxUses > 0) {
                maxUses--;
                totalUses++;
            }
        }
        
        // Getters
        public String getCode() { return code; }
        public int getMinAmount() { return minAmount; }
        public double getDiscountPercent() { return discountPercent; }
        public String getDescription() { return description; }
        public int getUsesRemaining() { return maxUses; }
        public int getTotalUses() { return totalUses; }
        public int getMaxUses() { return originalMaxUses; }
    }
}
