package com.inditex.sos.postsales.domain;

public record PostSalesRow(String orderId, String sqlGroupOrderId, String sqlCreatedAt, String sqlStatus,
        String storeCode, String mongoOrderId, String mongoGroupOrderId, String mongoPlacedAt,
        String mongoStatus, String result, String caseName) {
}
