package br.edu.faesa.condominio.config;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Relógio usado por todas as regras de data e hora (RN06, RN07). No perfil demo ele começa na data
 * definida em app.demo.data-hora-inicial e avança em tempo real; nos demais perfis é o relógio do sistema.
 */
@Configuration
public class RelogioConfig {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Bean
    public Clock clock(@Value("${app.demo.data-hora-inicial:}") String dataHoraInicial) {
        Clock sistema = Clock.system(FUSO);
        if (dataHoraInicial == null || dataHoraInicial.isBlank()) {
            return sistema;
        }
        LocalDateTime inicio = LocalDateTime.parse(dataHoraInicial);
        return Clock.offset(sistema, Duration.between(LocalDateTime.now(sistema), inicio));
    }
}
