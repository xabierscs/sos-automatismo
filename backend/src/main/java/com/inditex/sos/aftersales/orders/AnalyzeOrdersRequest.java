package com.inditex.sos.aftersales.orders;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AnalyzeOrdersRequest(
        @NotEmpty(message = "Debe indicar al menos un pedido")
        @Size(max = 100, message = "No se pueden consultar mas de 100 pedidos a la vez")
        List<@Pattern(regexp = "[0-9]+", message = "Los pedidos deben contener solo numeros") String> lista_pedidos) {
}
