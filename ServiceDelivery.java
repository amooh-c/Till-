package com.mpesa;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import org.json.JSONObject;
import org.json.JSONArray;

/**
 * Delivers purchased services to customers.
 *
 * Data / Minutes / Bundles are provisioned via the Africa's Talking Airtime API.
 * Set environment variables:
 *   AFRICASTALKING_USERNAME
 *   AFRICASTALKING_API_KEY
 *
 * If those are not set, delivery falls back to simulation mode (logs only).
 */
public class ServiceDelivery {

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String AT_USERNAME = System.getenv("AFRICASTALKING_USERNAME");
    private static final String AT_API_KEY  = System.getenv("AFRICASTALKING_API_KEY");
    private static final boolean SIMULATION =
            (AT_USERNAME == null || AT_USERNAME.isEmpty() ||
             AT_API_KEY  == null || AT_API_KEY.isEmpty());

    // ── Entry points called from CallbackServer ───────────────────────────────

    /**
     * Called when a payment callback arrives.
     * Looks up the pending transaction and delivers the correct service.
     */
    public static void deliverFromCallback(String checkoutRequestId,
                                           String mpesaReceipt,
                                           double amountPaid) {
        System.out.println("\n=== SERVICE DELIVERY ===");
        System.out.println("CheckoutRequestID : " + checkoutRequestId);
        System.out.println("M-Pesa Receipt    : " + mpesaReceipt);
        System.out.printf ("Amount Paid       : KES %.2f%n", amountPaid);
        System.out.println("Timestamp         : " + LocalDateTime.now().format(FMT));

        PendingTransaction pt = PendingTransactionStore.find(checkoutRequestId);
        if (pt == null) {
            System.err.println("⚠️  No pending transaction found for: " + checkoutRequestId);
            System.err.println("   Payment received but cannot determine what to deliver.");
            System.err.println("   Manual review required — receipt: " + mpesaReceipt);
            return;
        }

        System.out.println("Phone             : " + pt.getPhoneNumber());
        System.out.println("Service           : " + pt.getServiceDescription());
        System.out.println("Category          : " + pt.getServiceCategory());

        boolean delivered = false;
        switch (pt.getServiceCategory().toUpperCase()) {
            case "DATA":
                delivered = deliverData(pt.getPhoneNumber(), pt.getAmount(), pt.getServiceDescription());
                break;
            case "MINUTES":
                delivered = deliverMinutes(pt.getPhoneNumber(), pt.getAmount(), pt.getServiceDescription());
                break;
            case "SMS":
                delivered = deliverSms(pt.getPhoneNumber(), pt.getAmount(), pt.getServiceDescription());
                break;
            case "BUNDLE":
                delivered = deliverBundle(pt.getPhoneNumber(), pt.getAmount(), pt.getServiceDescription());
                break;
            case "WALLET":
                delivered = deliverWallet(pt.getPhoneNumber(), pt.getAmount());
                break;
            default:
                System.err.println("⚠️  Unknown service category: " + pt.getServiceCategory());
        }

        // Save to transactions table
        String status = delivered ? "COMPLETED" : "DELIVERY_FAILED";
        String txId = mpesaReceipt != null ? mpesaReceipt : "CB_" + checkoutRequestId;
        ProductionDatabase.saveTransaction(txId, pt.getPhoneNumber(),
                Double.parseDouble(pt.getAmount()),
                pt.getServiceDescription(), pt.getServiceCategory(), status);

        // Remove from pending
        PendingTransactionStore.delete(checkoutRequestId);

        // Notify customer
        if (delivered) {
            SMSService.sendPaymentConfirmation(
                    pt.getPhoneNumber(), pt.getAmount(),
                    pt.getServiceDescription(), txId);
            System.out.println("✅ Service delivered and customer notified.");
        } else {
            SMSService.sendFailedPaymentNotification(
                    pt.getPhoneNumber(), pt.getAmount(),
                    "Delivery failed — our team will contact you");
            System.err.println("❌ Delivery failed. Customer notified. Manual review needed.");
        }
        System.out.println("========================\n");
    }

    // ── Delivery methods ──────────────────────────────────────────────────────

    public static boolean deliverData(String phoneNumber, String amount, String description) {
        System.out.println("📶 Delivering DATA: " + description + " → " + phoneNumber);
        return sendAirtime(phoneNumber, amount, "DATA: " + description);
    }

    public static boolean deliverMinutes(String phoneNumber, String amount, String description) {
        System.out.println("📞 Delivering MINUTES: " + description + " → " + phoneNumber);
        return sendAirtime(phoneNumber, amount, "MINUTES: " + description);
    }

    public static boolean deliverSms(String phoneNumber, String amount, String description) {
        System.out.println("💬 Delivering SMS bundle: " + description + " → " + phoneNumber);
        return sendAirtime(phoneNumber, amount, "SMS: " + description);
    }

    public static boolean deliverBundle(String phoneNumber, String amount, String description) {
        System.out.println("📦 Delivering BUNDLE: " + description + " → " + phoneNumber);
        return sendAirtime(phoneNumber, amount, "BUNDLE: " + description);
    }

    public static boolean deliverWallet(String phoneNumber, String amount) {
        System.out.println("💰 Topping up wallet: KES " + amount + " → " + phoneNumber);
        CustomerBalance.topUpBalance(phoneNumber, Double.parseDouble(amount));
        return true;
    }

    // ── Legacy single-arg methods (kept for backward compat) ─────────────────

    public static void deliverService(String checkoutRequestID) {
        deliverFromCallback(checkoutRequestID, null, 0);
    }

    public static void deliverData(String phoneNumber, String amount) {
        deliverData(phoneNumber, amount, "Data bundle");
    }

    public static void deliverMinutes(String phoneNumber, String amount) {
        deliverMinutes(phoneNumber, amount, "Voice minutes");
    }

    public static void deliverBundle(String phoneNumber, String amount) {
        deliverBundle(phoneNumber, amount, "Bundle");
    }

    // ── Africa's Talking Airtime API ──────────────────────────────────────────

    /**
     * Sends airtime via Africa's Talking.
     * In simulation mode (no credentials), logs and returns true.
     */
    private static boolean sendAirtime(String phoneNumber, String amount, String description) {
        if (SIMULATION) {
            System.out.println("🔵 [SIMULATION] Airtime sent: KES " + amount +
                    " to " + phoneNumber + " (" + description + ")");
            System.out.println("   Set AFRICASTALKING_USERNAME + AFRICASTALKING_API_KEY for real delivery.");
            return true;
        }

        try {
            // Normalize phone to +254 format required by AT
            String normalizedPhone = normalizeForAt(phoneNumber);
            String url = "https://api.africastalking.com/version1/airtime/send";

            // Build recipients JSON: [{"phoneNumber":"+254...","amount":"KES X"}]
            org.json.JSONArray recipients = new org.json.JSONArray();
            org.json.JSONObject recipient = new org.json.JSONObject();
            recipient.put("phoneNumber", normalizedPhone);
            recipient.put("amount", "KES " + amount);
            recipients.put(recipient);

            String postData = "username=" + URLEncoder.encode(AT_USERNAME, "UTF-8") +
                    "&recipients=" + URLEncoder.encode(recipients.toString(), "UTF-8");

            HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("apiKey", AT_API_KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(15_000);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(postData.getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            InputStream is = code == 200 ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
            }

            if (code == 200) {
                // Africa's Talking response structure:
                // {"SMSMessageData":{"Recipients":[{"status":"Success","messageId":"..."}]}}
                // For airtime: {"responses":[{"phoneNumber":...,"amount":...,"status":"Success",...}]}
                JSONObject resp = new JSONObject(sb.toString());

                // Try airtime response format first
                JSONArray responses = resp.optJSONArray("responses");
                if (responses != null && responses.length() > 0) {
                    String status = responses.getJSONObject(0).optString("status", "");
                    if ("Success".equalsIgnoreCase(status)) {
                        System.out.println("✅ Airtime delivered via Africa's Talking: " + normalizedPhone);
                        return true;
                    }
                    System.err.println("⚠️  AT airtime status: " + status + " | Full response: " + sb);
                    return false;
                }

                System.err.println("⚠️  Unexpected AT response: " + sb);
                return false;
            } else {
                System.err.println("❌ AT API error " + code + ": " + sb);
                return false;
            }

        } catch (Exception e) {
            System.err.println("❌ Airtime delivery exception: " + e.getMessage());
            return false;
        }
    }

    private static String normalizeForAt(String phone) {
        String clean = phone.replaceAll("[^0-9]", "");
        if (clean.startsWith("254")) return "+" + clean;
        if (clean.startsWith("0"))   return "+254" + clean.substring(1);
        return "+" + clean;
    }
}
