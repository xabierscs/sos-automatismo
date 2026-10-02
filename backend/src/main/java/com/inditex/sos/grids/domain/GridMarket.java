package com.inditex.sos.grids.domain;

public enum GridMarket {
    GB(10706, "ZARA UK"),
    EK(10701, "ZARA EK"),
    US(11719, "ZARA US");

    private final int externalStoreId;
    private final String storeName;

    GridMarket(int externalStoreId, String storeName) {
        this.externalStoreId = externalStoreId;
        this.storeName = storeName;
    }

    public int externalStoreId() { return externalStoreId; }
    public String storeName() { return storeName; }

    public static int externalStoreIdForMerchant(long merchantId) {
        return switch ((int) merchantId) {
            case 600 -> GB.externalStoreId;
            case 700 -> EK.externalStoreId;
            case 853 -> US.externalStoreId;
            default -> throw new IllegalArgumentException("Merchant no soportado para grids: " + merchantId);
        };
    }
}
