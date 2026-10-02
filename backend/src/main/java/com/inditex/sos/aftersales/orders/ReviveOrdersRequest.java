package com.inditex.sos.aftersales.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ReviveOrdersRequest(
        @NotEmpty(message = "Introduce al menos un pedido")
        @Size(max = 100, message = "No se pueden procesar mas de 100 pedidos")
        List<@Valid Order> orders) {

    public record Order(
            @NotNull @Pattern(regexp = "[0-9]+", message = "El pedido debe contener solo numeros") String orderId,
            @NotNull Integer storeId) {

        @AssertTrue(message = "El store debe pertenecer a EK, US o UK")
        public boolean isSupportedStore() {
            return storeId == null || storeId == 10701 || storeId == 11719 || storeId == 10706;
        }
    }
}
