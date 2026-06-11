package com.mpesa;

import java.util.*;

public class LoyaltyProgram {
    private static final Map<String, LoyaltyCustomer> loyaltyCustomers = new HashMap<>();
    private static final Map<String, LoyaltyReward> rewards = new HashMap<>();
    
    static {
        // Initialize loyalty rewards
        rewards.put("BRONZE", new LoyaltyReward("BRONZE", 100, "10% off next purchase", 0.10));
        rewards.put("SILVER", new LoyaltyReward("SILVER", 250, "15% off next purchase", 0.15));
        rewards.put("GOLD", new LoyaltyReward("GOLD", 500, "20% off next purchase", 0.20));
        rewards.put("PLATINUM", new LoyaltyReward("PLATINUM", 1000, "25% off next purchase + Free 1GB", 0.25));
    }
    
    public static void main(String[] args) {
        System.out.println("🎁 LOYALTY PROGRAM");
        System.out.println("===================");
        System.out.println("1. Add loyalty points");
        System.out.println("2. Show customer status");
        System.out.println("3. Show all customers");
        System.out.println("4. Process referral");
        System.out.println("5. Exit");
        System.out.println();
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.print("Enter choice (1-5): ");
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        addLoyaltyPointsInteractive(scanner);
                        break;
                    case "2":
                        showLoyaltyStatusInteractive(scanner);
                        break;
                    case "3":
                        showAllLoyaltyCustomers();
                        break;
                    case "4":
                        processReferralInteractive(scanner);
                        break;
                    case "5":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
                
                System.out.println();
            }
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("LoyaltyProgram validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("LoyaltyProgram system error", null, null, e);
        } finally {
        }
    }
    
    private static void addLoyaltyPointsInteractive(Scanner scanner) {
        System.out.print("Enter phone number: ");
        String phone = scanner.nextLine().trim();
        
        System.out.print("Enter purchase amount (KES): ");
        String amountStr = scanner.nextLine().trim();
        double amount = Double.parseDouble(amountStr);
        
        addLoyaltyPoints(phone, amount);
    }
    
    private static void showLoyaltyStatusInteractive(Scanner scanner) {
        System.out.print("Enter phone number: ");
        String phone = scanner.nextLine().trim();
        
        showLoyaltyStatus(phone);
    }
    
    private static void processReferralInteractive(Scanner scanner) {
        System.out.print("Enter referrer phone: ");
        String referrerPhone = scanner.nextLine().trim();
        
        System.out.print("Enter referred phone: ");
        String referredPhone = scanner.nextLine().trim();
        
        processReferral(referrerPhone, referredPhone);
    }
    
    public static void addLoyaltyPoints(String phoneNumber, double purchaseAmount) {
        // Add points: 1 point per KES 10 spent
        int pointsEarned = (int) (purchaseAmount / 10);
        
        LoyaltyCustomer customer = loyaltyCustomers.get(phoneNumber);
        if (customer == null) {
            customer = new LoyaltyCustomer(phoneNumber);
            loyaltyCustomers.put(phoneNumber, customer);
        }
        
        customer.addPoints(pointsEarned);
        customer.updateTier();
        
        System.out.println("🎁 LOYALTY POINTS ADDED:");
        System.out.println("========================");
        System.out.println("Phone: " + phoneNumber);
        System.out.println("Purchase: KES " + purchaseAmount);
        System.out.println("Points Earned: " + pointsEarned);
        System.out.println("Total Points: " + customer.getTotalPoints());
        System.out.println("Current Tier: " + customer.getCurrentTier());
        System.out.println();
        
        // Check for tier upgrade
        checkTierUpgrade(customer);
        
        // Send loyalty notification
        sendLoyaltyNotification(customer, pointsEarned);
    }
    
    private static void checkTierUpgrade(LoyaltyCustomer customer) {
        String newTier = customer.getCurrentTier();
        String oldTier = customer.getPreviousTier();
        
        if (!newTier.equals(oldTier) && !oldTier.equals("NONE")) {
            System.out.println("🎉 TIER UPGRADE!");
            System.out.println("================");
            System.out.println("Phone: " + customer.getPhoneNumber());
            System.out.println("Upgraded from: " + oldTier);
            System.out.println("Upgraded to: " + newTier);
            
            LoyaltyReward reward = rewards.get(newTier);
            System.out.println("New Benefit: " + reward.getDescription());
            System.out.println();
        }
    }
    
    public static boolean redeemReward(String phoneNumber, String serviceAmount) {
        LoyaltyCustomer customer = loyaltyCustomers.get(phoneNumber);
        if (customer == null) {
            System.out.println("❌ Customer not found in loyalty program");
            return false;
        }
        
        String tier = customer.getCurrentTier();
        LoyaltyReward reward = rewards.get(tier);
        
        if (reward == null) {
            System.out.println("❌ No rewards available for tier: " + tier);
            return false;
        }
        
        double originalAmount = Double.parseDouble(serviceAmount);
        double discount = originalAmount * reward.getDiscountPercentage();
        double finalAmount = originalAmount - discount;
        
        System.out.println("🎁 LOYALTY REDEEMED:");
        System.out.println("==================");
        System.out.println("Phone: " + phoneNumber);
        System.out.println("Tier: " + tier);
        System.out.println("Original Amount: KES " + originalAmount);
        System.out.println("Discount: KES " + String.format("%.2f", discount));
        System.out.println("Final Amount: KES " + String.format("%.2f", finalAmount));
        System.out.println("Benefit: " + reward.getDescription());
        System.out.println();
        
        // Mark reward as used
        customer.useReward();
        
        return true;
    }
    
    public static void showLoyaltyStatus(String phoneNumber) {
        LoyaltyCustomer customer = loyaltyCustomers.get(phoneNumber);
        if (customer == null) {
            System.out.println("❌ Customer not found in loyalty program");
            return;
        }
        
        System.out.println("👑 LOYALTY STATUS");
        System.out.println("=================");
        System.out.println("Phone: " + phoneNumber);
        System.out.println("Current Tier: " + customer.getCurrentTier());
        System.out.println("Total Points: " + customer.getTotalPoints());
        System.out.println("Points to Next Tier: " + customer.getPointsToNextTier());
        System.out.println("Rewards Available: " + (customer.hasRewardsAvailable() ? "Yes" : "No"));
        
        // Show tier benefits
        String currentTier = customer.getCurrentTier();
        LoyaltyReward reward = rewards.get(currentTier);
        if (reward != null) {
            System.out.println("Current Benefit: " + reward.getDescription());
        }
        
        // Show next tier
        String nextTier = getNextTier(currentTier);
        if (nextTier != null) {
            LoyaltyReward nextReward = rewards.get(nextTier);
            if (nextReward != null) {
                System.out.println("Next Tier: " + nextTier + " - " + nextReward.getDescription());
            }
        }
        System.out.println();
    }
    
    public static void showAllLoyaltyCustomers() {
        System.out.println("👥 LOYALTY CUSTOMERS");
        System.out.println("===================");
        
        if (loyaltyCustomers.isEmpty()) {
            System.out.println("No loyalty customers yet");
            return;
        }
        
        System.out.println("Phone         | Tier    | Points | Rewards");
        System.out.println("---------------|---------|--------|---------");
        
        for (LoyaltyCustomer customer : loyaltyCustomers.values()) {
            System.out.printf("%-14s | %-7s | %-6d | %-7s\n", 
                customer.getPhoneNumber(), 
                customer.getCurrentTier(), 
                customer.getTotalPoints(),
                customer.hasRewardsAvailable() ? "Yes" : "No");
        }
        System.out.println();
    }
    
    private static String getNextTier(String currentTier) {
        switch (currentTier) {
            case "NONE": return "BRONZE";
            case "BRONZE": return "SILVER";
            case "SILVER": return "GOLD";
            case "GOLD": return "PLATINUM";
            case "PLATINUM": return null; // Max tier
            default: return null;
        }
    }
    
    private static void sendLoyaltyNotification(LoyaltyCustomer customer, int pointsEarned) {
        System.out.println("📱 Sending loyalty notification to " + customer.getPhoneNumber());
        
        String message = "🎁 You earned " + pointsEarned + " loyalty points! " +
                       "Total: " + customer.getTotalPoints() + " points. " +
                       "Current tier: " + customer.getCurrentTier() + ". " +
                       "Keep earning for more rewards!";
        
        SMSService.sendPaymentConfirmation(customer.getPhoneNumber(), "0", "LOYALTY_POINTS", "LOYALTY_" + System.currentTimeMillis());
        System.out.println("📨 Loyalty SMS sent: " + message);
    }
    
    public static void processReferral(String referrerPhone, String referredPhone) {
        // Add bonus points for referrals
        LoyaltyCustomer referrer = loyaltyCustomers.get(referrerPhone);
        if (referrer == null) {
            referrer = new LoyaltyCustomer(referrerPhone);
            loyaltyCustomers.put(referrerPhone, referrer);
        }
        
        referrer.addPoints(50); // 50 bonus points for referral
        referrer.updateTier();
        
        System.out.println("🤝 REFERRAL BONUS!");
        System.out.println("==================");
        System.out.println("Referrer: " + referrerPhone);
        System.out.println("Referred: " + referredPhone);
        System.out.println("Bonus Points: 50");
        System.out.println("New Total: " + referrer.getTotalPoints());
        System.out.println();
        
        sendReferralNotification(referrerPhone, referredPhone);
    }
    
    private static void sendReferralNotification(String referrerPhone, String referredPhone) {
        System.out.println("📱 Sending referral bonus notification to " + referrerPhone);
        
        String message = "🤝 Referral Bonus! You earned 50 points for referring " + 
                       referredPhone + ". Total points: " + 
                       loyaltyCustomers.get(referrerPhone).getTotalPoints();
        
        SMSService.sendPaymentConfirmation(referrerPhone, "0", "REFERRAL_BONUS", "REFERRAL_" + System.currentTimeMillis());
        System.out.println("📨 Referral SMS sent: " + message);
    }
    
    static class LoyaltyCustomer {
        private String phoneNumber;
        private int totalPoints;
        private String currentTier;
        private String previousTier;
        private boolean rewardsUsed;
        
        public LoyaltyCustomer(String phoneNumber) {
            this.phoneNumber = phoneNumber;
            this.totalPoints = 0;
            this.currentTier = "NONE";
            this.previousTier = "NONE";
            this.rewardsUsed = false;
        }
        
        public void addPoints(int points) {
            this.totalPoints += points;
        }
        
        public void updateTier() {
            previousTier = currentTier;
            
            if (totalPoints >= 1000) {
                currentTier = "PLATINUM";
            } else if (totalPoints >= 500) {
                currentTier = "GOLD";
            } else if (totalPoints >= 250) {
                currentTier = "SILVER";
            } else if (totalPoints >= 100) {
                currentTier = "BRONZE";
            } else {
                currentTier = "NONE";
            }
        }
        
        public void useReward() {
            this.rewardsUsed = true;
        }
        
        public void resetRewards() {
            this.rewardsUsed = false;
        }
        
        // Getters
        public String getPhoneNumber() { return phoneNumber; }
        public int getTotalPoints() { return totalPoints; }
        public String getCurrentTier() { return currentTier; }
        public String getPreviousTier() { return previousTier; }
        public boolean hasRewardsAvailable() { return !rewardsUsed && !currentTier.equals("NONE"); }
        public int getPointsToNextTier() {
            switch (currentTier) {
                case "NONE": return 100 - totalPoints;
                case "BRONZE": return 250 - totalPoints;
                case "SILVER": return 500 - totalPoints;
                case "GOLD": return 1000 - totalPoints;
                case "PLATINUM": return 0; // Max tier
                default: return 0;
            }
        }
    }
    
    static class LoyaltyReward {
        private String tier;
        private int requiredPoints;
        private String description;
        private double discountPercentage;
        
        public LoyaltyReward(String tier, int requiredPoints, String description, double discountPercentage) {
            this.tier = tier;
            this.requiredPoints = requiredPoints;
            this.description = description;
            this.discountPercentage = discountPercentage;
        }
        
        // Getters
        public String getTier() { return tier; }
        public int getRequiredPoints() { return requiredPoints; }
        public String getDescription() { return description; }
        public double getDiscountPercentage() { return discountPercentage; }
    }
}
