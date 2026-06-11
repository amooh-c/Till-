package com.mpesa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public class ReceiptGenerator {
    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    public static String generatePaymentReceipt(PaymentRequest request, String checkoutRequestID, String mpesaReceipt) {
        StringBuilder receipt = new StringBuilder();
        
        receipt.append("\n");
        receipt.append("=====================================\n");
        receipt.append("        PAYMENT RECEIPT           \n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        receipt.append("Receipt ID: ").append(generateReceiptID()).append("\n");
        receipt.append("Transaction ID: ").append(checkoutRequestID).append("\n");
        receipt.append("M-Pesa Receipt: ").append(mpesaReceipt != null ? mpesaReceipt : "Pending").append("\n");
        receipt.append("\n");
        receipt.append("Date: ").append(LocalDateTime.now().format(formatter)).append("\n");
        receipt.append("\n");
        receipt.append("CUSTOMER DETAILS:\n");
        receipt.append("Phone: ").append(request.getPhoneNumber()).append("\n");
        receipt.append("\n");
        receipt.append("PAYMENT DETAILS:\n");
        receipt.append("Amount: KES ").append(request.getAmount()).append("\n");
        receipt.append("Product: ").append(request.getProduct()).append("\n");
        receipt.append("Till Number: ").append(request.getTillNumber()).append("\n");
        receipt.append("Payment Method: M-Pesa STK Push\n");
        receipt.append("\n");
        receipt.append("STATUS: COMPLETED\n");
        receipt.append("\n");
        receipt.append("Thank you for your purchase!\n");
        receipt.append("For support, call: 0800-123-456\n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        
        return receipt.toString();
    }
    
    public static String generateRefundReceipt(String refundID, String originalTransactionID, 
                                            String amount, String phoneNumber, String reason) {
        StringBuilder receipt = new StringBuilder();
        
        receipt.append("\n");
        receipt.append("=====================================\n");
        receipt.append("         REFUND RECEIPT            \n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        receipt.append("Refund ID: ").append(refundID).append("\n");
        receipt.append("Original Transaction: ").append(originalTransactionID).append("\n");
        receipt.append("\n");
        receipt.append("Date: ").append(LocalDateTime.now().format(formatter)).append("\n");
        receipt.append("\n");
        receipt.append("CUSTOMER DETAILS:\n");
        receipt.append("Phone: ").append(phoneNumber).append("\n");
        receipt.append("\n");
        receipt.append("REFUND DETAILS:\n");
        receipt.append("Amount: KES ").append(amount).append("\n");
        receipt.append("Reason: ").append(reason).append("\n");
        receipt.append("Processing Time: 24-48 hours\n");
        receipt.append("\n");
        receipt.append("STATUS: PROCESSED\n");
        receipt.append("\n");
        receipt.append("Refund will be credited to your M-Pesa account.\n");
        receipt.append("For inquiries, call: 0800-123-456\n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        
        return receipt.toString();
    }
    
    public static String generateServiceReceipt(String phoneNumber, String product, String amount, String serviceDetails) {
        StringBuilder receipt = new StringBuilder();
        
        receipt.append("\n");
        receipt.append("=====================================\n");
        receipt.append("        SERVICE RECEIPT           \n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        receipt.append("Service ID: ").append(generateServiceID()).append("\n");
        receipt.append("\n");
        receipt.append("Date: ").append(LocalDateTime.now().format(formatter)).append("\n");
        receipt.append("\n");
        receipt.append("CUSTOMER DETAILS:\n");
        receipt.append("Phone: ").append(phoneNumber).append("\n");
        receipt.append("\n");
        receipt.append("SERVICE DETAILS:\n");
        receipt.append("Product: ").append(product).append("\n");
        receipt.append("Amount: KES ").append(amount).append("\n");
        receipt.append("Details: ").append(serviceDetails).append("\n");
        receipt.append("\n");
        receipt.append("STATUS: DELIVERED\n");
        receipt.append("\n");
        receipt.append("Service is now active on your account.\n");
        receipt.append("For support, call: 0800-123-456\n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        
        return receipt.toString();
    }
    
    public static String generateSummaryReceipt(String phoneNumber, java.util.List<String> transactions) {
        StringBuilder receipt = new StringBuilder();
        
        receipt.append("\n");
        receipt.append("=====================================\n");
        receipt.append("      TRANSACTION SUMMARY           \n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        receipt.append("Phone: ").append(phoneNumber).append("\n");
        receipt.append("Generated: ").append(LocalDateTime.now().format(formatter)).append("\n");
        receipt.append("\n");
        receipt.append("RECENT TRANSACTIONS:\n");
        receipt.append("------------------------\n");
        
        for (int i = 0; i < Math.min(transactions.size(), 10); i++) {
            receipt.append((i + 1)).append(". ").append(transactions.get(i)).append("\n");
        }
        
        if (transactions.size() > 10) {
            receipt.append("... and ").append(transactions.size() - 10).append(" more\n");
        }
        
        receipt.append("\n");
        receipt.append("For detailed history, visit our website.\n");
        receipt.append("=====================================\n");
        receipt.append("\n");
        
        return receipt.toString();
    }
    
    public static void saveReceiptToFile(String receipt, String filename) {
        try {
            java.io.FileWriter writer = new java.io.FileWriter(filename + ".txt");
            writer.write(receipt);
            writer.close();
            System.out.println("Receipt saved to: " + filename + ".txt");
        } catch (Exception e) {
            System.err.println("Failed to save receipt: " + e.getMessage());
        }
    }
    
    public static void emailReceipt(String receipt, String emailAddress) {
        System.out.println("\n=== EMAIL RECEIPT ===");
        System.out.println("To: " + emailAddress);
        System.out.println("Subject: Your Payment Receipt");
        System.out.println("Receipt attached/sent successfully!");
        System.out.println("====================\n");
        
        // In a real implementation, you would use JavaMail API or an email service
        /*
        // Example with JavaMail
        Properties props = new Properties();
        props.put("mail.smtp.host", "smtp.gmail.com");
        props.put("mail.smtp.port", "587");
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", "true");
        
        Session session = Session.getInstance(props, new Authenticator() {
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication("your-email@gmail.com", "your-password");
            }
        });
        
        try {
            Message message = new MimeMessage(session);
            message.setFrom(new InternetAddress("your-email@gmail.com"));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(emailAddress));
            message.setSubject("Your Payment Receipt");
            message.setText(receipt);
            
            Transport.send(message);
            System.out.println("Email sent successfully!");
        } catch (MessagingException e) {
            System.err.println("Failed to send email: " + e.getMessage());
        }
        */
    }
    
    private static String generateReceiptID() {
        return "RCP_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
    
    private static String generateServiceID() {
        return "SVC_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
