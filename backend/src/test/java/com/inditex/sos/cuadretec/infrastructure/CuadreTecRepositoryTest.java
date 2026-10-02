package com.inditex.sos.cuadretec.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.cuadretec.domain.CuadreTecRow;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

class CuadreTecRepositoryTest {
    @TempDir java.nio.file.Path temp;
    private CuadreTecRepository repository;

    @BeforeEach void setUp() {
        JdbcDataSource source=new JdbcDataSource();source.setURL("jdbc:h2:file:"+temp.resolve("db")+";DB_CLOSE_ON_EXIT=FALSE;AUTO_SERVER=FALSE");source.setUser("sa");
        CuadreTecProperties properties=new CuadreTecProperties();properties.setOutputDir(temp.resolve("missing").toString());
        repository=new CuadreTecRepository(new JdbcTemplate(source),new TransactionTemplate(new DataSourceTransactionManager(source)),new CuadreTecWorkbook(),properties);repository.initialize();
    }

    @Test void supportsDuplicateOrdersSqlFiltersPaginationAndIndependentComments() {
        repository.reconcile(List.of(row("1","G1","A"),row("1","G2","B"),row("2","G3","A")),true);
        var page=repository.findPage(0,1,"1","STORE","","","",CuadreTecRepository.State.ACTIVE);
        assertThat(page.total()).isEqualTo(3);assertThat(page.filteredTotal()).isEqualTo(2);assertThat(page.items()).hasSize(1);
        long first=repository.findPage(0,10,"","","","","",CuadreTecRepository.State.ACTIVE).items().get(0).recordId();
        long second=repository.findPage(0,10,"","","","","",CuadreTecRepository.State.ACTIVE).items().get(1).recordId();
        assertThat(repository.updateComment(first,"uno",0,"test").updated()).isTrue();
        assertThat(repository.find(first).row().comentario()).isEqualTo("uno");assertThat(repository.find(second).row().comentario()).isEmpty();
        assertThat(repository.updateComment(first,"conflict",0,"test").error()).contains("otro usuario");
    }

    @Test void deletesMissingRowsWithTheirCommentsAndEventsAndProtectsEmptyRefresh() {
        repository.reconcile(List.of(row("1","G1","A")),true);long id=repository.all(CuadreTecRepository.State.ACTIVE).getFirst().recordId();
        repository.updateComment(id,"nota",0,"test");
        assertThatThrownBy(()->repository.reconcile(List.of(),false)).hasMessageContaining("0 filas");
        repository.reconcile(List.of(row("2","G2","A")),true);
        assertThat(repository.find(id)).isNull();
        assertThat(repository.events()).extracting(e->e.recordId()).doesNotContain(id);
        assertThat(repository.count(CuadreTecRepository.State.DISAPPEARED)).isZero();
    }

    @Test void preservesCommentWhenTrackingGroupAndUrlChangeForTheSameOrder() {
        CuadreTecRow original = row("1","G1","A");
        repository.reconcile(List.of(original), true);
        long id = repository.all(CuadreTecRepository.State.ACTIVE).getFirst().recordId();
        repository.updateComment(id, "persistente", 0, "test");
        CuadreTecRow changed = new CuadreTecRow("1", "", "IN_TRANSIT", "B", 1, true,
                "CON TRACKING", "OTHER STORE", "2026-10-01", "", "G2", "NEW-TRACKING",
                "", "", "", "", "", "https://example.test/new", "", 0,0,0,0,0,0,0,0,0,0,Map.of());

        repository.reconcile(List.of(changed), true);

        var stored = repository.all(CuadreTecRepository.State.ACTIVE).getFirst();
        assertThat(stored.recordId()).isEqualTo(id);
        assertThat(stored.row().comentario()).isEqualTo("persistente");
        assertThat(stored.row().trackingNumber()).isEqualTo("NEW-TRACKING");
    }

    @Test void replacesBaselineAtomicallyIncludingCommentsAndWithoutHistoricalRows() {
        repository.reconcile(List.of(row("old","G0","A")),true);
        repository.replaceBaseline(List.of(row("1","G1","A").withComment("cruzado"),row("2","G2","B")));
        assertThat(repository.countAll()).isEqualTo(2);
        assertThat(repository.all(CuadreTecRepository.State.ACTIVE)).extracting(r->r.row().comentario()).contains("cruzado");
        assertThat(repository.events()).isEmpty();
    }

    private static CuadreTecRow row(String order,String group,String caso){return new CuadreTecRow(order,"","DELIVERED",caso,caso.equals("A")?2:1,true,"TR","STORE","2026","",group,"TN"+group,"","","","","","https://example.test/"+group,"",0,0,0,0,0,0,0,0,0,0,Map.of());}
}
