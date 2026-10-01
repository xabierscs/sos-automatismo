package com.inditex.sos.aftersales.orders;

public record OrderAnalysis(
        String orderId,
        String status,
        String error,
        String groupId,
        String market,
        Integer storeId,
        String externalStatus,
        String fechaCreacion,
        String fechaCancelacion,
        String cancelacionReason,
        boolean enviarCorreo,
        String totalExpedicion,
        Amount totalExpedicionRaw,
        String tracking) {

    public record Amount(long value, String currency, int exponent) { }

    public static OrderAnalysis error(String orderId, String message) {
        return new OrderAnalysis(orderId, "ERROR", message, null, null, null,
                null, null, null, null, false, null, null, null);
    }
}
