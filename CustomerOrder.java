package com.mpesa;

public class CustomerOrder {
    private String tillNumber;
    private String amount;
    private String phoneNumber;
    private String service;

    public CustomerOrder(String tillNumber, String amount, String phoneNumber, String service) {
        this.tillNumber = tillNumber;
        this.amount = amount;
        this.phoneNumber = phoneNumber;
        this.service = service;
    }

    public String getTillNumber() {
        return tillNumber;
    }

    public void setTillNumber(String tillNumber) {
        this.tillNumber = tillNumber;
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

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }
}
