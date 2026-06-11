package com.mpesa;

import java.util.*;

public class OkoaProtectionService {
    
    public static boolean checkOkoaBalance(String phoneNumber) {
        // Simulate checking if customer has Okoa balance
        // In real implementation, this would query Safaricom's API
        
        System.out.println("🔍 Checking Okoa balance for " + phoneNumber);
        
        // Simulate random Okoa balance check (40% have Okoa debt)
        boolean hasOkoaBalance = Math.random() < 0.4;
        
        if (hasOkoaBalance) {
            double okoaDebt = 50 + (Math.random() * 500); // Random debt between 50-550
            System.out.println("⚠️  Customer has Okoa debt: KES " + String.format("%.2f", okoaDebt));
            System.out.println("🚨 RISK: Safaricom may deduct from your service!");
        } else {
            System.out.println("✅ No Okoa balance detected");
        }
        
        return hasOkoaBalance;
    }
    
    public static boolean isServiceAtRisk(String phoneNumber, String serviceAmount) {
        // Check if service amount is at risk of being taken by Safaricom
        
        if (!checkOkoaBalance(phoneNumber)) {
            return false; // No risk if no Okoa balance
        }
        
        double amount = Double.parseDouble(serviceAmount);
        
        // Services under KES 20 are high risk (Safaricom prioritizes small amounts)
        if (amount < 20) {
            System.out.println("🚨 HIGH RISK: Small amount (KES " + amount + ") likely to be seized by Safaricom");
            return true;
        }
        
        // Services between KES 20-50 are medium risk
        if (amount <= 50) {
            System.out.println("⚠️  MEDIUM RISK: Amount (KES " + amount + ") may be partially seized");
            return true;
        }
        
        // Services over KES 50 are lower risk
        System.out.println("💡 LOWER RISK: Large amount (KES " + amount + ") less likely to be fully seized");
        return false;
    }
    
    public static void processProtectedService(String phoneNumber, String amount, String serviceType) {
        System.out.println("\n🛡️  PROCESSING PROTECTED SERVICE:");
        System.out.println("=================================");
        System.out.println("Phone: " + phoneNumber);
        System.out.println("Service: " + serviceType);
        System.out.println("Amount: KES " + amount);
        System.out.println();
        
        // Check Okoa balance
        boolean hasOkoaBalance = checkOkoaBalance(phoneNumber);
        
        if (!hasOkoaBalance) {
            // No Okoa balance - deliver service normally
            System.out.println("✅ No Okoa balance - Delivering service normally");
            deliverServiceSafely(phoneNumber, amount, serviceType);
            return;
        }
        
        // Check if service is at risk
        boolean atRisk = isServiceAtRisk(phoneNumber, amount);
        
        if (atRisk) {
            // Service at risk - offer protection options
            handleAtRiskService(phoneNumber, amount, serviceType);
        } else {
            // Lower risk - deliver with warning
            System.out.println("⚠️  Delivering with Okoa protection monitoring");
            deliverServiceWithProtection(phoneNumber, amount, serviceType);
        }
        
        System.out.println("=================================\n");
    }
    
    private static void handleAtRiskService(String phoneNumber, String amount, String serviceType) {
        System.out.println("🚨 SERVICE PROTECTION OPTIONS:");
        System.out.println("1. Upgrade to larger package (KES 50+) - Lower risk");
        System.out.println("2. Split into multiple small services");
        System.out.println("3. Add to wallet balance instead");
        System.out.println("4. Proceed with risk (not recommended)");
        System.out.println();
        
        // For demo purposes, we'll auto-choose the safest option
        double serviceAmount = Double.parseDouble(amount);
        
        if (serviceAmount < 20) {
            // Recommend upgrading to KES 20 package
            System.out.println("💡 RECOMMENDATION: Upgrade to KES 20 package for better protection");
            String upgradedAmount = "20";
            
            // Find corresponding service
            ServiceManager.ServicePackage service = findServiceByAmount(upgradedAmount, serviceType);
            if (service != null) {
                System.out.println("✅ Upgrading to: " + service.getDescription());
                deliverServiceWithProtection(phoneNumber, upgradedAmount, serviceType);
            } else {
                // Add to wallet as fallback
                System.out.println("💰 Adding to wallet balance instead for protection");
                CustomerBalance.topUpBalance(phoneNumber, serviceAmount);
            }
        } else {
            // Add to wallet for maximum protection
            System.out.println("💰 Adding to wallet balance for maximum protection");
            CustomerBalance.topUpBalance(phoneNumber, serviceAmount);
        }
    }
    
    private static void deliverServiceSafely(String phoneNumber, String amount, String serviceType) {
        System.out.println("🚀 Delivering service safely to " + phoneNumber);
        
        // Find and deliver the service
        ServiceManager.ServicePackage service = findServiceByAmount(amount, serviceType);
        if (service != null) {
            deliverActualService(phoneNumber, service);
            sendProtectedServiceConfirmation(phoneNumber, service, "DELIVERED_SAFELY");
        }
    }
    
    private static void deliverServiceWithProtection(String phoneNumber, String amount, String serviceType) {
        System.out.println("🛡️  Delivering service with Okoa protection");
        
        ServiceManager.ServicePackage service = findServiceByAmount(amount, serviceType);
        if (service != null) {
            deliverActualService(phoneNumber, service);
            sendProtectedServiceConfirmation(phoneNumber, service, "DELIVERED_WITH_PROTECTION");
            
            // Monitor for potential Safaricom deduction
            scheduleOkoaMonitoring(phoneNumber, service);
        }
    }
    
    private static void deliverActualService(String phoneNumber, ServiceManager.ServicePackage service) {
        System.out.println("🚀 Delivering: " + service.getDescription());
        
        switch (service.getCategory()) {
            case "DATA":
                ServiceDelivery.deliverData(phoneNumber, service.getAmount());
                break;
            case "MINUTES":
                ServiceDelivery.deliverMinutes(phoneNumber, service.getAmount());
                break;
            case "SMS":
                System.out.println("📨 Delivering SMS bundle: " + service.getDescription());
                break;
            case "BUNDLE":
                ServiceDelivery.deliverBundle(phoneNumber, service.getAmount());
                break;
            case "WALLET":
                CustomerBalance.topUpBalance(phoneNumber, Double.parseDouble(service.getAmount()));
                break;
        }
    }
    
    private static ServiceManager.ServicePackage findServiceByAmount(String amount, String serviceType) {
        Map<String, ServiceManager.ServicePackage> services = ServiceManager.getAllServices();
        
        for (ServiceManager.ServicePackage service : services.values()) {
            if (service.getAmount().equals(amount) && 
                (service.getType().equalsIgnoreCase(serviceType) || 
                 service.getCategory().equalsIgnoreCase(serviceType))) {
                return service;
            }
        }
        
        // If exact match not found, return any service with that amount
        return services.get(amount);
    }
    
    private static void sendProtectedServiceConfirmation(String phoneNumber, ServiceManager.ServicePackage service, String status) {
        System.out.println("📱 Sending protected service confirmation to " + phoneNumber);
        
        String message = "❌ Requested KES " + service.getAmount() + " exceeds your Okoa limit of KES " + 50 + 
                       ". Enter the exact amount of the service you wish to purchase. Thank you!";
        
        SMSService.sendPaymentConfirmation(phoneNumber, service.getAmount(), service.getType(), "PROTECTED_" + System.currentTimeMillis());
        System.out.println("📨 Protection SMS sent: " + message);
    }
    
    private static void scheduleOkoaMonitoring(String phoneNumber, ServiceManager.ServicePackage service) {
        System.out.println("🔍 Scheduling Okoa monitoring for " + phoneNumber);
        System.out.println("   Will monitor for 24 hours to prevent Safaricom deductions");
        System.out.println("   Service: " + service.getDescription());
        
        // In a real implementation, this would schedule background monitoring
        // For demo, we just log it
        System.out.println("💾 Protection monitoring activated");
    }
    
    public static void displayProtectionStatus() {
        System.out.println("🛡️  OKOA PROTECTION STATUS");
        System.out.println("========================");
        System.out.println("✅ Services under KES 20: HIGH PROTECTION");
        System.out.println("⚠️  Services KES 20-50: MEDIUM PROTECTION");
        System.out.println("💡 Services over KES 50: STANDARD PROTECTION");
        System.out.println();
        System.out.println("🚨 Safaricom prioritizes seizing:");
        System.out.println("   1. Small amounts (< KES 20)");
        System.out.println("   2. Data services");
        System.out.println("   3. Voice minutes");
        System.out.println();
        System.out.println("🛡️  Our protection strategies:");
        System.out.println("   1. Check Okoa balances first");
        System.out.println("   2. Upgrade at-risk services");
        System.out.println("   3. Use wallet balance for protection");
        System.out.println("   4. Monitor for deductions");
        System.out.println("========================\n");
    }
}
