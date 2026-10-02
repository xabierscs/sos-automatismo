package com.inditex.sos;

import com.inditex.sos.config.ConnectionProperties;
import com.inditex.sos.config.AftersalesProperties;
import com.inditex.sos.config.PostSalesReconciliationProperties;
import com.inditex.sos.config.StripeProperties;
import com.inditex.sos.config.CuadreTecProperties;
import com.inditex.sos.config.DonateCancellationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({ConnectionProperties.class, AftersalesProperties.class,
        PostSalesReconciliationProperties.class, StripeProperties.class, CuadreTecProperties.class,
        DonateCancellationProperties.class})
public class SosAutomatismoApplication {
    public static void main(String[] args) {
        SpringApplication.run(SosAutomatismoApplication.class, args);
    }
}
