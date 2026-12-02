package com.br.entrada.saida.pessoas.configuration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class AcompanhanteStatusMigration implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        int atualizados = jdbcTemplate.update(
                "UPDATE acompanhantes SET ativo = TRUE WHERE ativo = FALSE AND hora_saida IS NULL");
        if (atualizados > 0) {
            log.info("{} acompanhantes presentes tiveram o status ativo corrigido.", atualizados);
        }
    }
}