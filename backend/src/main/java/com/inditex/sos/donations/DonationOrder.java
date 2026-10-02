package com.inditex.sos.donations;

public record DonationOrder(String orderId, String storeId, String status, String creditId,
                            String createdDate, String updatedDate, String marketIso,
                            String donationType, String customerName, Long amountValue,
                            String currency, Integer exponent,
                            DonationCancellationRecord cancellation) { }
