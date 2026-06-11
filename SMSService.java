package com.mpesa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * SMS notification service.
 * Routes through ProductionSmsGateway when credentials are configured,
 * otherwise logs to stdout (simulation mode).
 */
public class SMSService {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public static void sendPaymentConfirmation(String phoneNumber, String amount,
                                               String product, String checkoutRequestID) {
        String ref = checkoutRequestID != null && checkoutRequestID.length() >= 8
                ? checkoutRequestID.substring(checkoutRequestID.length() - 8)
                : checkoutRequestID;
        String message = "✅ Payment KES " + amount + " for " + product +
                " received. Ref: " + ref + ". Thank you!";
        send(phoneNumber, "PAYMENT CONFIRMATION", message);
    }

    public static void sendDeliveryNotification(String phoneNumber, String service) {
        String message = "🚀 " + service + " has been activated on your line. Enjoy!";
        send(phoneNumber, "SERVICE DELIVERY", message);
    }

    /** Legacy overload — called from old code with only checkoutRequestID */
    public static void sendDeliveryNotification(String checkoutRequestID) {
        // Look up phone from pending store if possible
        PendingTransaction pt = PendingTransactionStore.find(checkoutRequestID);
        if (pt != null) {
            sendDeliveryNotification(pt.getPhoneNumber(), pt.getServiceDescription());
        } else {
            System.out.println("[SMS] Delivery notification — no phone found for: " + checkoutRequestID);
        }
    }

    public static void sendRefundConfirmation(String phoneNumber, String amount, String refundID) {
        String ref = refundID != null && refundID.length() >= 8
                ? refundID.substring(refundID.length() - 8) : refundID;
        String message = "💰 Refund KES " + amount + " processed. Ref: " + ref +
                ". Funds will be in your account shortly.";
        send(phoneNumber, "REFUND PROCESSED", message);
    }

    public static void sendFailedPaymentNotification(String phoneNumber, String amount, String reason) {
        String message = "❌ Payment KES " + amount + " failed. Reason: " + reason +
                ". Please try again or contact support.";
        send(phoneNumber, "PAYMENT FAILED", message);
    }

    public static void sendPromotionalMessage(String phoneNumber, String promotion) {
        String message = "🎁 Special Offer: " + promotion +
                ". Reply YES to purchase or call our support line.";
        send(phoneNumber, "PROMOTIONAL OFFER", message);
    }

    public static void sendBalanceUpdate(String phoneNumber, String newBalance) {
        String message = "💳 Your wallet balance is now KES " + newBalance +
                ". Thank you for using our service!";
        send(phoneNumber, "BALANCE UPDATE", message);
    }

    public static void sendLoyaltyUpdate(String phoneNumber, int points, String tier) {
        String message = "⭐ You earned loyalty points! Total: " + points +
                " pts. Tier: " + tier + ". Keep earning for more rewards!";
        send(phoneNumber, "LOYALTY UPDATE", message);
    }

    // ── Internal router ───────────────────────────────────────────────────────

    private static void send(String phoneNumber, String type, String message) {
        // Always log
        System.out.println("\n=== SMS: " + type + " ===");
        System.out.println("To      : " + phoneNumber);
        System.out.println("Message : " + message);
        System.out.println("Time    : " + LocalDateTime.now().format(FMT));

        // Route through gateway if in production mode
        String result = ProductionSmsGateway.sendSms(
                normalizeForGateway(phoneNumber), message, type);

        if (result != null && !result.startsWith("TEST_")) {
            System.out.println("Gateway : ✅ Sent (ID: " + result + ")");
        } else if (result != null) {
            System.out.println("Gateway : 🔵 Simulation");
        } else {
            System.out.println("Gateway : ❌ Failed");
        }
        System.out.println("=========================\n");
    }

    /** Africa's Talking and Twilio expect +254 format */
    private static String normalizeForGateway(String phone) {
        if (phone == null) return phone;
        String clean = phone.replaceAll("[^0-9]", "");
        if (clean.startsWith("254")) return "+" + clean;
        if (clean.startsWith("0"))   return "+254" + clean.substring(1);
        return "+" + clean;
    }
}
