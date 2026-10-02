package com.inditex.sos;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "sos.connections.auto-start=false",
        "spring.datasource.url=jdbc:h2:mem:application-context;DB_CLOSE_DELAY=-1",
        "sos.cuadre-tec.output-dir=target/test-data/application-context"
})
class SosAutomatismoApplicationTest {
    @Test
    void applicationContextStarts() { }
}
