package com.mpesa;

/**
 * Represents a payment that has been initiated (STK push sent)
 * but not yet confirmed by M-Pesa callback.
 */
public class PendingTransaction {
    private final String checkoutRequestId;
    private final String merchantRequestId;
    private final String phoneNumber;
    private final String amount;
    private final String serviceDescription;
    private final String serviceCategory;
    private final long initiatedAt;

    public PendingTransaction(String checkoutRequestId, String merchantRequestId,
                              String phoneNumber, String amount,
                              String serviceDescription, String serviceCategory) {
        this.checkoutRequestId  = checkoutRequestId;
        this.merchantRequestId  = merchantRequestId;
        this.phoneNumber        = phoneNumber;
        this.amount             = amount;
        this.serviceDescription = serviceDescription;
        this.serviceCategory    = serviceCategory;
        this.initiatedAt        = System.currentTimeMillis();
    }

    public String getCheckoutRequestId()  { return checkoutRequestId; }
    public String getMerchantRequestId()  { return merchantRequestId; }
    public String getPhoneNumber()        { return phoneNumber; }
    public String getAmount()             { return amount; }
    public String getServiceDescription() { return serviceDescription; }
    public String getServiceCategory()    { return serviceCategory; }
    public long   getInitiatedAt()        { return initiatedAt; }
}
