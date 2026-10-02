package com.inditex.sos.aftersales.orders;

import java.util.List;

public record AnalyzeOrdersResponse(int count, boolean sessionRenewed, List<OrderAnalysis> orders) {
    public AnalyzeOrdersResponse {
        orders = List.copyOf(orders);
    }
}
