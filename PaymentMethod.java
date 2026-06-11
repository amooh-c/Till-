package com.mpesa;

public enum PaymentMethod {
    MPESA_STK_PUSH("M-Pesa STK Push"),
    MPESA_PAYBILL("M-Pesa PayBill"),
    MPESA_B2C("M-Pesa B2C"),
    CARD_PAYMENT("Card Payment"),
    BANK_TRANSFER("Bank Transfer"),
    MOBILE_MONEY("Mobile Money"),
    CRYPTOCURRENCY("Cryptocurrency"),
    WALLET_BALANCE("Wallet Balance");

    private final String displayName;

    PaymentMethod(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static void displayPaymentMethods() {
        System.out.println("=== PAYMENT METHODS ===");
        int i = 1;
        for (PaymentMethod method : values()) {
            System.out.println(i + ". " + method.getDisplayName());
            i++;
        }
        System.out.println("========================");
    }
}
