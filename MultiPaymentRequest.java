package com.mpesa;

public class MultiPaymentRequest {
    private String amount;
    private String phoneNumber;
    private String accountNumber;
    private String product;
    private PaymentMethod paymentMethod;
    private String methodDetails;

    public MultiPaymentRequest(String amount, String phoneNumber, String accountNumber, 
                              String product, PaymentMethod paymentMethod, String methodDetails) {
        this.amount = amount;
        this.phoneNumber = phoneNumber;
        this.accountNumber = accountNumber;
        this.product = product;
        this.paymentMethod = paymentMethod;
        this.methodDetails = methodDetails;
    }

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getProduct() {
        return product;
    }

    public void setProduct(String product) {
        this.product = product;
    }

    public PaymentMethod getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getMethodDetails() {
        return methodDetails;
    }

    public void setMethodDetails(String methodDetails) {
        this.methodDetails = methodDetails;
    }
}
