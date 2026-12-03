package br.com.ponto.servidor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.ZoneId;
import java.util.TimeZone;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class PontoServidorApplication {

    /** Toda hora do sistema é a hora de Brasília, onde a loja está. */
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(FUSO));
        SpringApplication.run(PontoServidorApplication.class, args);
    }
}
