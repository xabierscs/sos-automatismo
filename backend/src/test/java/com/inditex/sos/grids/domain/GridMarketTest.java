package com.inditex.sos.grids.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class GridMarketTest {
    @Test
    void mapsSupportedMerchantsOnly() {
        assertEquals(10706, GridMarket.externalStoreIdForMerchant(600));
        assertEquals(10701, GridMarket.externalStoreIdForMerchant(700));
        assertEquals(11719, GridMarket.externalStoreIdForMerchant(853));
        assertThrows(IllegalArgumentException.class,
                () -> GridMarket.externalStoreIdForMerchant(999));
    }
}
