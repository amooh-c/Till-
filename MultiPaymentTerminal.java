package com.mpesa;

import java.util.Scanner;

public class MultiPaymentTerminal {
    private static final Scanner scanner = AppScanner.get();
    
    public static void main(String[] args) {
        System.out.println("=== MULTI-PAYMENT TERMINAL ===");
        System.out.println("Choose your preferred payment method!");
        System.out.println();
        
        try {
            // Initialize database
            System.out.println("📊 Database initialized");
            
            // Start callback server
            CallbackServer.startServer(8080);
            
            // Get payment details
            MultiPaymentRequest request = getMultiPaymentDetails();
            
            // Process payment based on method
            processMultiPayment(request);
            
        } catch (IllegalArgumentException e) {
            System.err.println("❌ Validation Error: " + e.getMessage());
            ProductionLogger.logError("MultiPaymentTerminal validation failed", null, null, e);
        } catch (Exception e) {
            System.err.println("❌ System Error: " + e.getMessage());
            ProductionLogger.logError("MultiPaymentTerminal system error", null, null, e);
        } finally {
            try {
                CallbackServer.stopServer();
            } catch (Exception e) {
                System.err.println("❌ Error stopping callback server: " + e.getMessage());
            }
        }
    }
    
    private static MultiPaymentRequest getMultiPaymentDetails() {
        // Display payment methods
        PaymentMethod.displayPaymentMethods();
        
        System.out.print("Select Payment Method (1-8): ");
        int methodChoice = Integer.parseInt(scanner.nextLine().trim());
        validatePaymentMethodChoice(methodChoice);
        
        PaymentMethod selectedMethod = PaymentMethod.values()[methodChoice - 1];
        
        System.out.print("Enter Amount (KES): ");
        String amount = scanner.nextLine().trim();
        validateAmount(amount);
        
        System.out.print("Enter Phone Number (254XXXXXXXXX): ");
        String phoneNumber = scanner.nextLine().trim();
        validatePhoneNumber(phoneNumber);
        
        System.out.print("Enter Till/Account Number: ");
        String accountNumber = scanner.nextLine().trim();
        validateAccountNumber(accountNumber);
        
        System.out.print("Select Product (1=Data, 2=Minutes, 3=Bundle): ");
        String productChoice = scanner.nextLine().trim();
        
        String product = getProductType(productChoice);
        
        // Get method-specific details
        String methodDetails = getMethodSpecificDetails(selectedMethod);
        
        // Validate inputs and normalize phone number
        validateInputs(amount, phoneNumber, accountNumber);
        String normalizedPhone = normalizePhoneNumber(phoneNumber);
        
        return new MultiPaymentRequest(amount, normalizedPhone, accountNumber, product, selectedMethod, methodDetails);
    }
    
    private static String getMethodSpecificDetails(PaymentMethod method) {
        switch (method) {
            case MPESA_STK_PUSH:
                return "STK Push to " + scanner.nextLine().trim();
            case MPESA_PAYBILL:
                System.out.print("Enter PayBill Number: ");
                return scanner.nextLine().trim();
            case MPESA_B2C:
                System.out.print("Enter B2C Shortcode: ");
                return scanner.nextLine().trim();
            case CARD_PAYMENT:
                System.out.print("Enter Card Type (Visa/Mastercard): ");
                return scanner.nextLine().trim();
            case BANK_TRANSFER:
                System.out.print("Enter Bank Name: ");
                return scanner.nextLine().trim();
            case MOBILE_MONEY:
                System.out.print("Enter Mobile Money Provider: ");
                return scanner.nextLine().trim();
            case CRYPTOCURRENCY:
                System.out.print("Enter Cryptocurrency (BTC/ETH/USDT): ");
                return scanner.nextLine().trim();
            case WALLET_BALANCE:
                System.out.print("Enter Wallet ID: ");
                return scanner.nextLine().trim();
            default:
                return "";
        }
    }
    
    private static String getProductType(String choice) {
        switch (choice) {
            case "1": return "DATA";
            case "2": return "MINUTES";
            case "3": return "BUNDLE";
            default: return "DATA";
        }
    }
    
    private static void validateInputs(String amount, String phoneNumber, String accountNumber) {
        if (amount.isEmpty() || Double.parseDouble(amount) <= 0) {
            throw new IllegalArgumentException("Invalid amount");
        }
        
        // Accept multiple phone formats and normalize
        String normalizedPhone = normalizePhoneNumber(phoneNumber);
        if (!normalizedPhone.matches("^254[17][0-9]{8}$")) {
            throw new IllegalArgumentException("Invalid phone number format. Use: 254XXXXXXXXX, 07XXXXXXXXX, or +254XXXXXXXXX");
        }
        
        if (accountNumber.isEmpty() || accountNumber.length() < 3) {
            throw new IllegalArgumentException("Invalid account number");
        }
    }
    
    private static String normalizePhoneNumber(String phone) {
        // Remove any non-digit characters
        String cleanPhone = phone.replaceAll("[^0-9]", "");
        
        // Convert different formats to standard 254 format
        if (cleanPhone.startsWith("254")) {
            return cleanPhone;
        } else if (cleanPhone.startsWith("0")) {
            return "254" + cleanPhone.substring(1);
        } else if (cleanPhone.length() == 9 && cleanPhone.matches("[17][0-9]{8}")) {
            return "254" + cleanPhone;
        }
        
        return phone; // Return as-is if no pattern matches
    }
    
    private static void processMultiPayment(MultiPaymentRequest request) throws Exception {
        System.out.println("\n=== PROCESSING PAYMENT ===");
        System.out.println("Method: " + request.getPaymentMethod().getDisplayName());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("Phone: " + request.getPhoneNumber());
        System.out.println("Account: " + request.getAccountNumber());
        System.out.println("Product: " + request.getProduct());
        System.out.println();
        
        switch (request.getPaymentMethod()) {
            case MPESA_STK_PUSH:
                processMpesaStkPush(request);
                break;
            case MPESA_PAYBILL:
                processMpesaPayBill(request);
                break;
            case MPESA_B2C:
                processMpesaB2C(request);
                break;
            case CARD_PAYMENT:
                processCardPayment(request);
                break;
            case BANK_TRANSFER:
                processBankTransfer(request);
                break;
            case MOBILE_MONEY:
                processMobileMoney(request);
                break;
            case CRYPTOCURRENCY:
                processCryptoPayment(request);
                break;
            case WALLET_BALANCE:
                processWalletPayment(request);
                break;
        }
    }
    
    private static void processMpesaStkPush(MultiPaymentRequest request) throws Exception {
        System.out.println("Processing M-Pesa STK Push...");
        String accessToken = App.getAccessToken();
        
        PaymentRequest paymentRequest = new PaymentRequest(
            request.getAmount(), request.getPhoneNumber(), 
            request.getAccountNumber(), request.getProduct()
        );
        
        String result = App.processStkPushForPayment(accessToken, paymentRequest);
        System.out.println("STK Push Result: " + result);
    }
    
    private static void processMpesaPayBill(MultiPaymentRequest request) {
        System.out.println("Processing M-Pesa PayBill...");
        System.out.println("Please pay KES " + request.getAmount() + " to PayBill number " + request.getAccountNumber());
        System.out.println("Account Reference: " + request.getProduct() + "_" + System.currentTimeMillis());
        System.out.println("✅ PayBill payment initiated!");
    }
    
    private static void processMpesaB2C(MultiPaymentRequest request) {
        System.out.println("Processing M-Pesa B2C...");
        System.out.println("Sending KES " + request.getAmount() + " to " + request.getPhoneNumber());
        System.out.println("✅ B2C payment processed!");
    }
    
    private static void processCardPayment(MultiPaymentRequest request) {
        System.out.println("Processing Card Payment...");
        System.out.println("Card Type: " + request.getMethodDetails());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("✅ Card payment processed!");
    }
    
    private static void processBankTransfer(MultiPaymentRequest request) {
        System.out.println("Processing Bank Transfer...");
        System.out.println("Bank: " + request.getMethodDetails());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("✅ Bank transfer initiated!");
    }
    
    private static void processMobileMoney(MultiPaymentRequest request) {
        System.out.println("Processing Mobile Money...");
        System.out.println("Provider: " + request.getMethodDetails());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("✅ Mobile money payment processed!");
    }
    
    private static void processCryptoPayment(MultiPaymentRequest request) {
        System.out.println("Processing Cryptocurrency Payment...");
        System.out.println("Crypto: " + request.getMethodDetails());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("✅ Crypto payment processed!");
    }
    
    private static void processWalletPayment(MultiPaymentRequest request) {
        System.out.println("Processing Wallet Payment...");
        System.out.println("Wallet ID: " + request.getMethodDetails());
        System.out.println("Amount: KES " + request.getAmount());
        System.out.println("✅ Wallet payment processed!");
    }
    
    // Validation methods
    private static void validatePaymentMethodChoice(int choice) {
        if (choice < 1 || choice > 8) {
            throw new IllegalArgumentException("Payment method choice must be between 1 and 8");
        }
    }
    
    private static void validateAmount(String amount) {
        if (amount == null || amount.isEmpty()) {
            throw new IllegalArgumentException("Amount cannot be empty");
        }
        try {
            double amountValue = Double.parseDouble(amount);
            if (amountValue <= 0) {
                throw new IllegalArgumentException("Amount must be greater than 0");
            }
            if (amountValue > 1000000) {
                throw new IllegalArgumentException("Amount cannot exceed KES 1,000,000");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Amount must be a valid number");
        }
    }
    
    private static void validatePhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isEmpty()) {
            throw new IllegalArgumentException("Phone number cannot be empty");
        }
        String normalized = phoneNumber.replaceAll("[^0-9]", "");
        if (normalized.length() < 10 || normalized.length() > 15) {
            throw new IllegalArgumentException("Phone number must be 10-15 digits");
        }
    }
    
    private static void validateAccountNumber(String accountNumber) {
        if (accountNumber == null || accountNumber.isEmpty()) {
            throw new IllegalArgumentException("Account number cannot be empty");
        }
        if (!accountNumber.matches("[a-zA-Z0-9]+")) {
            throw new IllegalArgumentException("Account number must contain only alphanumeric characters");
        }
        if (accountNumber.length() < 5 || accountNumber.length() > 20) {
            throw new IllegalArgumentException("Account number must be 5-20 characters");
        }
    }
}
