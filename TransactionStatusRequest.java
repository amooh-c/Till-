package com.mpesa;

import com.fasterxml.jackson.annotation.JsonProperty;

public class TransactionStatusRequest {
    @JsonProperty("BusinessShortCode")
    private String businessShortCode;
    
    @JsonProperty("Password")
    private String password;
    
    @JsonProperty("Timestamp")
    private String timestamp;
    
    @JsonProperty("CheckoutRequestID")
    private String checkoutRequestID;
    
    @JsonProperty("TransactionType")
    private String transactionType = "CustomerPayBillOnline";

    public TransactionStatusRequest(String businessShortCode, String password, String timestamp, String checkoutRequestID) {
        this.businessShortCode = businessShortCode;
        this.password = password;
        this.timestamp = timestamp;
        this.checkoutRequestID = checkoutRequestID;
    }

    // Getters and setters
    public String getBusinessShortCode() { return businessShortCode; }
    public void setBusinessShortCode(String businessShortCode) { this.businessShortCode = businessShortCode; }
    
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    
    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
    
    public String getCheckoutRequestID() { return checkoutRequestID; }
    public void setCheckoutRequestID(String checkoutRequestID) { this.checkoutRequestID = checkoutRequestID; }
    
    public String getTransactionType() { return transactionType; }
    public void setTransactionType(String transactionType) { this.transactionType = transactionType; }
}
