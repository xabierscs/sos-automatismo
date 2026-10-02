package com.inditex.sos.cuadretec.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.inditex.sos.config.CuadreTecProperties;
import java.io.OutputStream;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CuadreTecInitialMigrationTest {
    @TempDir java.nio.file.Path temp;
    @Test void importsPedidosNotesAndDuplicatesOnlyWhenDatabaseIsEmpty() throws Exception {
        java.nio.file.Path output=temp.resolve("output");java.nio.file.Files.createDirectories(output);
        try(XSSFWorkbook book=new XSSFWorkbook()){var sheet=book.createSheet("Cuadre TEC");var header=sheet.createRow(0);header.createCell(0).setCellValue("ORDER_ID");header.createCell(1).setCellValue("NOTAS");header.createCell(2).setCellValue("GROUP_ORDER_ID");for(int i=1;i<=2;i++){var row=sheet.createRow(i);row.createCell(0).setCellValue("duplicate");row.createCell(1).setCellValue("nota "+i);row.createCell(2).setCellValue("G"+i);}try(OutputStream out=java.nio.file.Files.newOutputStream(output.resolve("cuadre-tec-pedidos.xlsx"))){book.write(out);}}
        JdbcDataSource ds=new JdbcDataSource();ds.setURL("jdbc:h2:file:"+temp.resolve("db"));ds.setUser("sa");CuadreTecProperties properties=new CuadreTecProperties();properties.setOutputDir(output.toString());
        CuadreTecRepository repository=new CuadreTecRepository(new JdbcTemplate(ds),new TransactionTemplate(new DataSourceTransactionManager(ds)),new CuadreTecWorkbook(),properties);repository.initialize();
        assertThat(repository.countAll()).isEqualTo(2);assertThat(repository.all(CuadreTecRepository.State.ACTIVE)).extracting(row->row.row().comentario()).containsExactly("nota 1","nota 2");
        repository.initialize();assertThat(repository.countAll()).isEqualTo(2);
    }
}
