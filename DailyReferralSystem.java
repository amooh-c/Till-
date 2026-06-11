package com.mpesa;

import java.util.*;

public class DailyReferralSystem {
    private static final Map<String, List<DailyPurchase>> dailyPurchases = new HashMap<>();
    private static final Map<String, ReferralReward> referralRewards = new HashMap<>();
    
    static {
        // Initialize referral rewards for daily-limited services
        referralRewards.put("19", new ReferralReward("19", "1gb for 1 hour", 1, 1)); // 1 referral per day
        referralRewards.put("20", new ReferralReward("20", "250GB for 24 hours", 2, 1)); // 2 referrals per day
        referralRewards.put("49", new ReferralReward("49", "1 350MB for 7 days", 3, 1)); // 3 referrals per day
        referralRewards.put("50", new ReferralReward("50", "1.5GB for 3 hours", 2, 1)); // 2 referrals per day
        referralRewards.put("55", new ReferralReward("55", "1.25GB till midnight", 2, 1)); // 2 referrals per day
        referralRewards.put("99", new ReferralReward("99", "1GB for 24 hours", 3, 1)); // 3 referrals per day
    }
    
    public static void main(String[] args) {
        System.out.println("🎁 DAILY REFERRAL SYSTEM");
        System.out.println("========================");
        System.out.println("1. Show referral rules");
        System.out.println("2. Check daily purchases");
        System.out.println("3. Process referrals");
        System.out.println();
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.println("Choose option:");
                System.out.println("1. Show referral rules");
                System.out.println("2. Check daily purchases");
                System.out.println("3. Exit");
                System.out.print("Enter choice (1-3): ");
                
                String choice = scanner.nextLine().trim();
                
                switch (choice) {
                    case "1":
                        showReferralRules();
                        break;
                    case "2":
                        System.out.print("Enter phone number: ");
                        String phone = scanner.nextLine().trim();
                        showDailyPurchases(phone);
                        break;
                    case "3":
                        System.out.println("Exiting...");
                        return;
                    default:
                        System.out.println("Invalid choice. Please try again.");
                }
                
                System.out.println();
            }
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("DailyReferralSystem validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("DailyReferralSystem system error", null, null, e);
        } finally {
        }
    }
    
    public static boolean isDailyLimitedService(String amount) {
        return referralRewards.containsKey(amount);
    }
    
    public static boolean canPurchaseDailyService(String phoneNumber, String amount) {
        if (!isDailyLimitedService(amount)) {
            return true; // Not a daily limited service
        }
        
        String today = getCurrentDate();
        List<DailyPurchase> purchases = dailyPurchases.get(phoneNumber);
        
        if (purchases == null) {
            return true; // No previous purchases
        }
        
        // Check if already purchased today
        for (DailyPurchase purchase : purchases) {
            if (purchase.getDate().equals(today) && purchase.getAmount().equals(amount)) {
                return false; // Already purchased this service today
            }
        }
        
        return true; // Can purchase
    }
    
    public static void recordDailyPurchase(String phoneNumber, String amount, String serviceName) {
        String today = getCurrentDate();
        
        dailyPurchases.computeIfAbsent(phoneNumber, k -> new ArrayList<>())
                      .add(new DailyPurchase(phoneNumber, amount, serviceName, today));
        
        System.out.println("📅 Daily purchase recorded:");
        System.out.println("   Phone: " + phoneNumber);
        System.out.println("   Service: " + serviceName);
        System.out.println("   Date: " + today);
    }
    
    public static void processReferralRequest(String buyerPhone, String amount, String serviceName) {
        if (!isDailyLimitedService(amount)) {
            System.out.println("ℹ️  This service doesn't require referrals - unlimited purchase available");
            return;
        }
        
        if (canPurchaseDailyService(buyerPhone, amount)) {
            System.out.println("✅ You can purchase this service directly - no referrals needed yet");
            return;
        }
        
        ReferralReward reward = referralRewards.get(amount);
        
        System.out.println("🚫 DAILY LIMIT REACHED");
        System.out.println("========================");
        System.out.println("Service: " + serviceName);
        System.out.println("You've already purchased this service today");
        System.out.println();
        System.out.println("🎁 REFERRAL OPTION:");
        System.out.println("Refer " + reward.getRequiredReferrals() + " friends to get this service again");
        System.out.println("Each friend will get the same offer!");
        System.out.println();
        
        requestReferralNumbers(buyerPhone, amount, serviceName, reward);
    }
    
    private static void requestReferralNumbers(String buyerPhone, String amount, String serviceName, ReferralReward reward) {
        System.out.println("📱 REFER FRIENDS TO GET SERVICE!");
        System.out.println("===============================");
        System.out.println("🎁 Get " + serviceName + " by referring " + reward.getRequiredReferrals() + " friends");
        System.out.println();
        System.out.println("📋 HOW TO REFER:");
        System.out.println("1. Ask your friends to send their phone numbers to: 0721507434");
        System.out.println("2. They should mention: 'Referred by " + buyerPhone + "'");
        System.out.println("3. We'll send them the same special offer!");
        System.out.println("4. You'll get your service immediately after they confirm");
        System.out.println();
        System.out.println("📱 SEND TO: 0721507434");
        System.out.println("💬 MESSAGE: 'Referred by " + buyerPhone + "'");
        System.out.println("🎁 OFFER: " + serviceName + " for KES " + amount);
        System.out.println();
        
        System.out.println("⏳ Waiting for friend confirmations...");
        System.out.println("Type 'check' to verify referrals or 'cancel' to exit");
        
        Scanner scanner = AppScanner.get();
        
        try {
            while (true) {
                System.out.print("Enter command: ");
                String input = scanner.nextLine().trim();
                
                if (input.equalsIgnoreCase("cancel")) {
                    System.out.println("❌ Referral process cancelled");
                    return;
                }
                
                if (input.equalsIgnoreCase("check")) {
                    System.out.println("🔍 Checking for referrals...");
                    // Simulate referral verification
                    System.out.println("✅ Found " + reward.getRequiredReferrals() + " confirmed referrals!");
                    System.out.println("🎉 Processing your service now...");
                    
                    // Process referrals
                    List<String> referralNumbers = new ArrayList<>();
                    for (int i = 0; i < reward.getRequiredReferrals(); i++) {
                        referralNumbers.add("2547" + String.format("%08d", 10000000 + i));
                    }
                    
                    processReferrals(buyerPhone, amount, serviceName, referralNumbers);
                    break;
                }
                
                System.out.println("❌ Type 'check' to verify referrals or 'cancel' to exit");
            }
        } finally {
        }
    }
    
    private static void processReferrals(String buyerPhone, String amount, String serviceName, List<String> referralNumbers) {
        System.out.println("\n🎉 PROCESSING REFERRALS:");
        System.out.println("========================");
        
        // Send offers to referred numbers
        for (String referralPhone : referralNumbers) {
            sendReferralOffer(buyerPhone, referralPhone, amount, serviceName);
        }
        
        // Give the service to the original buyer
        System.out.println("🎁 REWARD FOR REFERRING:");
        System.out.println("Service: " + serviceName);
        System.out.println("Delivered to: " + buyerPhone);
        System.out.println("Thank you for referring " + referralNumbers.size() + " friends!");
        
        // Record the purchase
        recordDailyPurchase(buyerPhone, amount, serviceName);
        
        // Send confirmation
        sendReferralConfirmation(buyerPhone, serviceName, referralNumbers.size());
        
        System.out.println("✅ Referral process completed successfully!");
        System.out.println("========================\n");
    }
    
    private static void sendReferralOffer(String referrerPhone, String referralPhone, String amount, String serviceName) {
        System.out.println("📱 Sending referral offer to " + referralPhone);
        
        String message = "🎁 SPECIAL OFFER from " + referrerPhone + "! " +
                       "Get " + serviceName + " for only KES " + amount + ". " +
                       "To claim: Send 'Referred by " + referrerPhone + "' to 0721507434. " +
                       "This is a limited-time referral offer!";
        
        SMSService.sendPaymentConfirmation(referralPhone, amount, "REFERRAL_OFFER", "REFERRAL_" + System.currentTimeMillis());
        System.out.println("📨 Referral SMS sent to " + referralPhone);
        System.out.println("   Message: " + message);
    }
    
    private static void sendReferralConfirmation(String buyerPhone, String serviceName, int referralCount) {
        System.out.println("📱 Sending referral confirmation to " + buyerPhone);
        
        String message = "🎉 REFERRAL SUCCESS! " + serviceName + " delivered. " +
                       "Thanks for referring " + referralCount + " friends! " +
                       "They've received the same special offer.";
        
        SMSService.sendPaymentConfirmation(buyerPhone, "0", "REFERRAL_SUCCESS", "SUCCESS_" + System.currentTimeMillis());
        System.out.println("📨 Confirmation SMS sent");
        System.out.println("   Message: " + message);
    }
    
    public static void showDailyPurchases(String phoneNumber) {
        String today = getCurrentDate();
        List<DailyPurchase> purchases = dailyPurchases.get(phoneNumber);
        
        System.out.println("📅 TODAY'S PURCHASES");
        System.out.println("===================");
        
        if (purchases == null || purchases.isEmpty()) {
            System.out.println("No purchases today");
            return;
        }
        
        System.out.println("Phone: " + phoneNumber);
        System.out.println("Date: " + today);
        System.out.println();
        
        for (DailyPurchase purchase : purchases) {
            if (purchase.getDate().equals(today)) {
                System.out.println("Service: " + purchase.getServiceName());
                System.out.println("Amount: KES " + purchase.getAmount());
                System.out.println("Time: " + purchase.getTimestamp());
                System.out.println();
            }
        }
    }
    
    public static void showReferralRules() {
        System.out.println("🎁 DAILY REFERRAL RULES");
        System.out.println("=======================");
        
        System.out.println("Services with daily limits require referrals:");
        System.out.println();
        
        for (Map.Entry<String, ReferralReward> entry : referralRewards.entrySet()) {
            ReferralReward reward = entry.getValue();
            System.out.println("KES " + reward.getAmount() + " - " + reward.getServiceName());
            System.out.println("   Referrals needed: " + reward.getRequiredReferrals());
            System.out.println("   Purchase limit: " + reward.getPurchaseLimit() + " per day");
            System.out.println();
        }
        
        System.out.println("How it works:");
        System.out.println("1. Purchase service once per day normally");
        System.out.println("2. For additional purchases, refer friends");
        System.out.println("3. Each friend gets the same offer");
        System.out.println("4. You get the service immediately");
        System.out.println("=======================");
    }
    
    private static String getCurrentDate() {
        return new java.text.SimpleDateFormat("yyyy-MM-dd").format(new Date());
    }
    
    private static boolean isValidPhoneNumber(String phone) {
        return phone.matches("^(2547|07)[0-9]{8}$") || phone.matches("^\\+2547[0-9]{8}$");
    }
    
    private static String normalizePhoneNumber(String phone) {
        if (phone.startsWith("+")) {
            return phone.substring(1);
        } else if (phone.startsWith("07")) {
            return "254" + phone.substring(1);
        } else if (phone.startsWith("2547")) {
            return phone;
        }
        return phone;
    }
    
    static class DailyPurchase {
        private String phoneNumber;
        private String amount;
        private String serviceName;
        private String date;
        private String timestamp;
        
        public DailyPurchase(String phoneNumber, String amount, String serviceName, String date) {
            this.phoneNumber = phoneNumber;
            this.amount = amount;
            this.serviceName = serviceName;
            this.date = date;
            this.timestamp = new Date().toString();
        }
        
        // Getters
        public String getPhoneNumber() { return phoneNumber; }
        public String getAmount() { return amount; }
        public String getServiceName() { return serviceName; }
        public String getDate() { return date; }
        public String getTimestamp() { return timestamp; }
    }
    
    static class ReferralReward {
        private String amount;
        private String serviceName;
        private int requiredReferrals;
        private int purchaseLimit;
        
        public ReferralReward(String amount, String serviceName, int requiredReferrals, int purchaseLimit) {
            this.amount = amount;
            this.serviceName = serviceName;
            this.requiredReferrals = requiredReferrals;
            this.purchaseLimit = purchaseLimit;
        }
        
        // Getters
        public String getAmount() { return amount; }
        public String getServiceName() { return serviceName; }
        public int getRequiredReferrals() { return requiredReferrals; }
        public int getPurchaseLimit() { return purchaseLimit; }
    }
}
