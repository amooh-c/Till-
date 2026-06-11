
package com.mpesa;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class App {
    private static final OkHttpClient client = new OkHttpClient();
    private static final ObjectMapper objectMapper = new ObjectMapper();

    // Use production URL when MPESA_ENV=production, sandbox otherwise
    static final String BASE_URL = "production".equalsIgnoreCase(System.getenv("MPESA_ENV"))
            ? "https://api.safaricom.co.ke"
            : "https://sandbox.safaricom.co.ke";
    
    public static void main(String[] args) {
        try {
            String accessToken = getAccessToken();
            String phoneNumber = getPhoneNumberFromArgs(args);
            processStkPush(accessToken, phoneNumber);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    static String getAccessToken() throws IOException, MpesaException {
        String consumerKey = MpesaConfig.getConsumerKey();
        String consumerSecret = MpesaConfig.getConsumerSecret();
        String appKeySecret = consumerKey + ":" + consumerSecret;
        String encodedCredentials = Base64.getEncoder().encodeToString(appKeySecret.getBytes());

        Request authRequest = new Request.Builder()
            .url(BASE_URL + "/oauth/v1/generate?grant_type=client_credentials")
            .get()
            .addHeader("Authorization", "Basic " + encodedCredentials)
            .build();

        try (Response authResponse = client.newCall(authRequest).execute()) {
            if (!authResponse.isSuccessful()) {
                throw new MpesaException("Authentication failed: " + authResponse.code());
            }
            
            String authResult = authResponse.body().string();
            return extractAccessToken(authResult);
        }
    }
    
    private static String extractAccessToken(String authResult) throws MpesaException {
        try {
            // Use Jackson to parse JSON properly
            JsonNode jsonNode = objectMapper.readTree(authResult);
            JsonNode tokenNode = jsonNode.get("access_token");
            
            if (tokenNode == null || tokenNode.asText().isEmpty()) {
                throw new MpesaException("Could not find access_token in response: " + authResult);
            }
            
            String token = tokenNode.asText().trim();
            System.out.println("Token secured successfully!");
            return token;
        } catch (JsonProcessingException e) {
            throw new MpesaException("Failed to parse authentication response: " + authResult, e);
        }
    }

    static String checkTransactionStatus(String accessToken, String checkoutRequestID, String businessShortCode) throws IOException, MpesaException, JsonProcessingException {
        String passkey = MpesaConfig.getPasskey();
        String timestamp = generateTimestamp();
        String password = Base64.getEncoder().encodeToString((businessShortCode + passkey + timestamp).getBytes());
        
        TransactionStatusRequest statusRequest = new TransactionStatusRequest(
            businessShortCode, password, timestamp, checkoutRequestID
        );
        
        String jsonPayload = objectMapper.writeValueAsString(statusRequest);
        RequestBody body = RequestBody.create(jsonPayload, MediaType.parse("application/json; charset=utf-8"));

        Request statusRequestHttp = new Request.Builder()
            .url(BASE_URL + "/mpesa/transactionstatus/v1/query")
            .post(body)
            .addHeader("Authorization", "Bearer " + accessToken)
            .addHeader("Content-Type", "application/json")
            .build();

        try (Response statusResponse = client.newCall(statusRequestHttp).execute()) {
            String result = statusResponse.body().string();
            
            if (!statusResponse.isSuccessful()) {
                System.err.println("Transaction Status Error Response: " + result);
                throw new MpesaException("Transaction Status check failed: " + statusResponse.code() + " - " + result);
            }
            
            return result;
        }
    }
    
    static String processStkPushForPayment(String accessToken, PaymentRequest request) throws IOException, MpesaException, JsonProcessingException {
        String businessShortCode = request.getTillNumber();
        String passkey = MpesaConfig.getPasskey();
        String timestamp = generateTimestamp();
        String password = Base64.getEncoder().encodeToString((businessShortCode + passkey + timestamp).getBytes());
        
        StkPushRequest stkRequest = new StkPushRequest(
            businessShortCode,
            password,
            timestamp,
            request.getAmount(),
            request.getPhoneNumber(),
            MpesaConfig.getCallbackUrl(),
            request.getAccountReference(),
            "Payment for " + request.getProduct()
        );
        
        String jsonPayload = objectMapper.writeValueAsString(stkRequest);
        RequestBody body = RequestBody.create(jsonPayload, MediaType.parse("application/json; charset=utf-8"));

        Request stkRequestHttp = new Request.Builder()
            .url(BASE_URL + "/mpesa/stkpush/v1/processrequest")
            .post(body)
            .addHeader("Authorization", "Bearer " + accessToken)
            .addHeader("Content-Type", "application/json")
            .build();

        try (Response stkResponse = client.newCall(stkRequestHttp).execute()) {
            String result = stkResponse.body().string();
            
            if (!stkResponse.isSuccessful()) {
                System.err.println("STK Push Error Response: " + result);
                throw new MpesaException("STK Push failed: " + stkResponse.code() + " - " + result);
            }
            
            System.out.println("STK Push Result: " + result);
            return result;
        }
    }

    private static void processStkPush(String accessToken, String phoneNumber) throws IOException, MpesaException, JsonProcessingException {
        String businessShortCode = MpesaConfig.getBusinessShortCode();
        String passkey = MpesaConfig.getPasskey();
        String timestamp = generateTimestamp();
        String password = Base64.getEncoder().encodeToString((businessShortCode + passkey + timestamp).getBytes());

        StkPushRequest stkRequest = new StkPushRequest(
            businessShortCode, password, timestamp,
            "1", phoneNumber,
            MpesaConfig.getCallbackUrl(),
            "BUNDLEBOLT", "Payment"
        );

        String jsonPayload = objectMapper.writeValueAsString(stkRequest);
        RequestBody body = RequestBody.create(jsonPayload, MediaType.parse("application/json; charset=utf-8"));

        Request stkRequestHttp = new Request.Builder()
            .url(BASE_URL + "/mpesa/stkpush/v1/processrequest")
            .post(body)
            .addHeader("Authorization", "Bearer " + accessToken)
            .addHeader("Content-Type", "application/json")
            .build();

        try (Response stkResponse = client.newCall(stkRequestHttp).execute()) {
            String result = stkResponse.body().string();
            if (!stkResponse.isSuccessful()) {
                System.err.println("STK Push Error Response: " + result);
                throw new MpesaException("STK Push failed: " + stkResponse.code() + " - " + result);
            }
            System.out.println("STK Push Result: " + result);
        }
    }
    
    private static String generateTimestamp() {
        return DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .format(Instant.now().atZone(ZoneId.systemDefault()));
    }
    
    private static String getPhoneNumberFromArgs(String[] args) {
        if (args.length > 0 && !args[0].trim().isEmpty()) {
            String phone = args[0].trim();
            if (!phone.matches("^254[17][0-9]{8}$")) {
                throw new IllegalArgumentException("Invalid phone number format. Use format: 254XXXXXXXXX");
            }
            return phone;
        }
        throw new IllegalArgumentException("Phone number required as first argument. Use format: 254XXXXXXXXX");
    }
}

class MpesaException extends Exception {
    public MpesaException(String message) {
        super(message);
    }
    
    public MpesaException(String message, Throwable cause) {
        super(message, cause);
    }
}