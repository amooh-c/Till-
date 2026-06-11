package com.mpesa;

public class MpesaConfig {
    private static final String CONSUMER_KEY = System.getenv("MPESA_CONSUMER_KEY");
    private static final String CONSUMER_SECRET = System.getenv("MPESA_CONSUMER_SECRET");
    private static final String PASSKEY = System.getenv("MPESA_PASSKEY");
    private static final String BUSINESS_SHORT_CODE = System.getenv("MPESA_BUSINESS_SHORT_CODE");
    private static final String CALLBACK_URL = System.getenv("MPESA_CALLBACK_URL");
    
    public static String getConsumerKey() {
        if (CONSUMER_KEY == null || CONSUMER_KEY.isEmpty()) {
            throw new IllegalStateException("MPESA_CONSUMER_KEY environment variable not set");
        }
        return CONSUMER_KEY;
    }
    
    public static String getConsumerSecret() {
        if (CONSUMER_SECRET == null || CONSUMER_SECRET.isEmpty()) {
            throw new IllegalStateException("MPESA_CONSUMER_SECRET environment variable not set");
        }
        return CONSUMER_SECRET;
    }
    
    public static String getPasskey() {
        if (PASSKEY == null || PASSKEY.isEmpty()) {
            throw new IllegalStateException("MPESA_PASSKEY environment variable not set");
        }
        return PASSKEY;
    }
    
    public static String getBusinessShortCode() {
        if (BUSINESS_SHORT_CODE == null || BUSINESS_SHORT_CODE.isEmpty()) {
            return "174379";
        }
        return BUSINESS_SHORT_CODE;
    }
    
    public static String getCallbackUrl() {
        if (CALLBACK_URL == null || CALLBACK_URL.isEmpty()) {
            // Log a clear warning — M-Pesa callbacks will fail silently without this
            System.err.println("⚠️  WARNING: MPESA_CALLBACK_URL is not set. " +
                    "M-Pesa callbacks will go to a dead URL and service delivery will not trigger. " +
                    "Set MPESA_CALLBACK_URL to your public HTTPS endpoint (e.g. use ngrok for dev).");
            return "https://please-set-MPESA_CALLBACK_URL.example.com/mpesa/callback";
        }
        return CALLBACK_URL;
    }
}
