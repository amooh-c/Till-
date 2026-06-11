package com.mpesa;

import com.fasterxml.jackson.annotation.JsonProperty;

public class RefundRequest {
    @JsonProperty("Initiator")
    private String initiator;
    
    @JsonProperty("SecurityCredential")
    private String securityCredential;
    
    @JsonProperty("CommandID")
    private String commandID = "TransactionReversal";
    
    @JsonProperty("TransactionID")
    private String transactionID;
    
    @JsonProperty("Amount")
    private String amount;
    
    @JsonProperty("ReceiverParty")
    private String receiverParty;
    
    @JsonProperty("RecieverIdentifierType")
    private String recieverIdentifierType = "4"; // 4 = MSISDN
    
    @JsonProperty("ResultURL")
    private String resultURL;
    
    @JsonProperty("QueueTimeOutURL")
    private String queueTimeOutURL;
    
    @JsonProperty("Remarks")
    private String remarks;
    
    @JsonProperty("Occasion")
    private String occasion;

    public RefundRequest(String initiator, String securityCredential, String transactionID, 
                        String amount, String receiverParty, String resultURL, String queueTimeOutURL, 
                        String remarks, String occasion) {
        this.initiator = initiator;
        this.securityCredential = securityCredential;
        this.transactionID = transactionID;
        this.amount = amount;
        this.receiverParty = receiverParty;
        this.resultURL = resultURL;
        this.queueTimeOutURL = queueTimeOutURL;
        this.remarks = remarks;
        this.occasion = occasion;
    }

    // Getters and setters
    public String getInitiator() { return initiator; }
    public void setInitiator(String initiator) { this.initiator = initiator; }
    
    public String getSecurityCredential() { return securityCredential; }
    public void setSecurityCredential(String securityCredential) { this.securityCredential = securityCredential; }
    
    public String getCommandID() { return commandID; }
    public void setCommandID(String commandID) { this.commandID = commandID; }
    
    public String getTransactionID() { return transactionID; }
    public void setTransactionID(String transactionID) { this.transactionID = transactionID; }
    
    public String getAmount() { return amount; }
    public void setAmount(String amount) { this.amount = amount; }
    
    public String getReceiverParty() { return receiverParty; }
    public void setReceiverParty(String receiverParty) { this.receiverParty = receiverParty; }
    
    public String getRecieverIdentifierType() { return recieverIdentifierType; }
    public void setRecieverIdentifierType(String recieverIdentifierType) { this.recieverIdentifierType = recieverIdentifierType; }
    
    public String getResultURL() { return resultURL; }
    public void setResultURL(String resultURL) { this.resultURL = resultURL; }
    
    public String getQueueTimeOutURL() { return queueTimeOutURL; }
    public void setQueueTimeOutURL(String queueTimeOutURL) { this.queueTimeOutURL = queueTimeOutURL; }
    
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    
    public String getOccasion() { return occasion; }
    public void setOccasion(String occasion) { this.occasion = occasion; }
}
