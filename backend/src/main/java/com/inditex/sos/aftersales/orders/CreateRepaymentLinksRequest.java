package com.inditex.sos.aftersales.orders;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateRepaymentLinksRequest(
        @NotEmpty(message = "Introduce al menos un pedido")
        @Size(max = 100, message = "No se pueden procesar mas de 100 pedidos")
        List<@Valid Order> orders) {

    public record Order(
            @NotNull @Pattern(regexp = "[0-9]+", message = "El pedido debe contener solo numeros") String order,
            @NotNull Integer store,
            @NotNull @Valid PriceData price_data) {

        @AssertTrue(message = "El store no pertenece a un mercado Stripe soportado")
        public boolean isSupportedStore() {
            return store == null || store == 10701 || store == 10703 || store == 11708
                    || store == 11719 || store == 10706;
        }
    }

    public record PriceData(@Positive long value,
                            @NotNull @Pattern(regexp = "[A-Za-z]{3}") String currency,
                            int exponent) {
        @AssertTrue(message = "El exponente del importe no es valido")
        public boolean isValidExponent() { return exponent >= 0 && exponent <= 3; }
    }
}
