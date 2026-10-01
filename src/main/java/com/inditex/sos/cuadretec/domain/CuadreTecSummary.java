package com.inditex.sos.cuadretec.domain;

import java.util.Map;

public record CuadreTecSummary(long total, long ok, long mismatched, Map<String, Long> cases) {
    public CuadreTecSummary { cases = Map.copyOf(cases); }
}
