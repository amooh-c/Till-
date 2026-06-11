package com.mpesa;

public class PaymentRequest {
    private String amount;
    private String phoneNumber;
    private String accountNumber;
    private String product;
    private String tillNumber;
    private String accountReference;

    public PaymentRequest(String amount, String phoneNumber, String accountNumber, String product) {
        this.amount = amount;
        this.phoneNumber = phoneNumber;
        this.accountNumber = accountNumber;
        this.product = product;
        this.tillNumber = accountNumber; // Using accountNumber as tillNumber
        this.accountReference = product;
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

    public String getProduct() {
        return product;
    }

    public void setProduct(String product) {
        this.product = product;
    }

    public String getTillNumber() {
        return tillNumber;
    }

    public void setTillNumber(String tillNumber) {
        this.tillNumber = tillNumber;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getAccountReference() {
        return accountReference;
    }

    public void setAccountReference(String accountReference) {
        this.accountReference = accountReference;
    }
}
