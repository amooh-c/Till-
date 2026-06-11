package com.mpesa;

import com.fasterxml.jackson.annotation.JsonProperty;

public class TransactionCallback {
    @JsonProperty("Body")
    private CallbackBody body;
    
    public static class CallbackBody {
        @JsonProperty("stkCallback")
        private StkCallback stkCallback;
        
        public StkCallback getStkCallback() { return stkCallback; }
        public void setStkCallback(StkCallback stkCallback) { this.stkCallback = stkCallback; }
    }
    
    public static class StkCallback {
        @JsonProperty("MerchantRequestID")
        private String merchantRequestID;
        
        @JsonProperty("CheckoutRequestID")
        private String checkoutRequestID;
        
        @JsonProperty("ResultCode")
        private int resultCode;
        
        @JsonProperty("ResultDesc")
        private String resultDesc;
        
        @JsonProperty("CallbackMetadata")
        private CallbackMetadata callbackMetadata;
        
        // Getters and setters
        public String getMerchantRequestID() { return merchantRequestID; }
        public void setMerchantRequestID(String merchantRequestID) { this.merchantRequestID = merchantRequestID; }
        
        public String getCheckoutRequestID() { return checkoutRequestID; }
        public void setCheckoutRequestID(String checkoutRequestID) { this.checkoutRequestID = checkoutRequestID; }
        
        public int getResultCode() { return resultCode; }
        public void setResultCode(int resultCode) { this.resultCode = resultCode; }
        
        public String getResultDesc() { return resultDesc; }
        public void setResultDesc(String resultDesc) { this.resultDesc = resultDesc; }
        
        public CallbackMetadata getCallbackMetadata() { return callbackMetadata; }
        public void setCallbackMetadata(CallbackMetadata callbackMetadata) { this.callbackMetadata = callbackMetadata; }
    }
    
    public static class CallbackMetadata {
        @JsonProperty("Item")
        private CallbackItem[] items;
        
        public CallbackItem[] getItems() { return items; }
        public void setItems(CallbackItem[] items) { this.items = items; }
    }
    
    public static class CallbackItem {
        @JsonProperty("Name")
        private String name;
        
        @JsonProperty("Value")
        private String value;
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getValue() { return value; }
        public void setValue(String value) { this.value = value; }
    }
    
    public CallbackBody getBody() { return body; }
    public void setBody(CallbackBody body) { this.body = body; }
}
