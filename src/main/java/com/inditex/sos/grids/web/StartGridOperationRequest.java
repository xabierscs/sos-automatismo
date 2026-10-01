package com.inditex.sos.grids.web;

import com.inditex.sos.grids.domain.GridMarket;
import com.inditex.sos.grids.domain.GridTaskSession.Operation;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record StartGridOperationRequest(@NotNull(message = "La operacion es obligatoria") Operation operation,
                                        List<GridMarket> markets) {
    public List<GridMarket> safeMarkets() { return markets == null ? List.of() : markets; }
}
