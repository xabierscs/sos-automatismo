package com.inditex.sos.aftersales.orders;

interface StripeRepaymentClient {
    String createProduct(String orderId, String token, String idempotencyKey) throws Exception;
    String createPrice(String productId, long amount, String currency, String token, String idempotencyKey) throws Exception;
    void setDefaultPrice(String productId, String priceId, String token, String idempotencyKey) throws Exception;
    String createPaymentLink(String priceId, boolean disableAutomaticTax, String token, String idempotencyKey)
            throws Exception;
}
