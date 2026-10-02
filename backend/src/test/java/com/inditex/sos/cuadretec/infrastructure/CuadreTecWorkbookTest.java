package com.inditex.sos.cuadretec.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import com.inditex.sos.cuadretec.domain.CuadreTecStoredRow;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CuadreTecWorkbookTest {
    @TempDir Path temp;

    @Test void exportsOnlyOperationalSheets() throws Exception {
        Instant now = Instant.now();
        CuadreTecRow row = new CuadreTecRow("1", "nota", "DELIVERED", "OK", 99, false, "", "STORE",
                "2026", "", "G1", "TN1", "", "", "", "", "", "", "", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                Map.of());
        CuadreTecStoredRow stored = new CuadreTecStoredRow(1, row, 1, true, now, now, null);
        Path target = temp.resolve("cuadre.xlsx");
        new CuadreTecWorkbook().write(new CuadreTecRepository.Snapshot(List.of(stored), List.of(), List.of(), Map.of()), target);

        try (XSSFWorkbook workbook = new XSSFWorkbook(target.toFile())) {
            assertThat(workbook.sheetIterator()).toIterable().extracting(sheet -> sheet.getSheetName())
                    .containsExactly("PEDIDOS", "HISTORICO", "RESUMEN", "METADATA");
        }
    }
}
