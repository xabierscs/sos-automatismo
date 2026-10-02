package com.inditex.sos.aftersales.orders;

interface ReviveOrderRemoteClient {
    void updateTracking(String orderId, String sessionCookie, boolean synchronize) throws Exception;
    void revive(String orderId, int storeId) throws Exception;
}
