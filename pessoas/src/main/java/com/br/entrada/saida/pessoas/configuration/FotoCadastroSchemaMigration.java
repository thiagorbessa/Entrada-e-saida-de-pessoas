package com.br.entrada.saida.pessoas.configuration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.Statement;

@Component
@RequiredArgsConstructor
@Slf4j
public class FotoCadastroSchemaMigration implements ApplicationRunner {

    private static final long TAMANHO_MINIMO = 5L * 1024 * 1024;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
            String banco = connection.getMetaData().getDatabaseProductName();
            if (!banco.toLowerCase().contains("mysql") && !banco.toLowerCase().contains("mariadb")) {
                return null;
            }

            try (ResultSet colunas = connection.getMetaData().getColumns(
                    connection.getCatalog(), null, "fotos_cadastro", "conteudo")) {
                if (colunas.next() && colunas.getLong("COLUMN_SIZE") < TAMANHO_MINIMO) {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute("ALTER TABLE fotos_cadastro MODIFY COLUMN conteudo LONGBLOB NOT NULL");
                    }
                    log.info("Coluna fotos_cadastro.conteudo ampliada para LONGBLOB.");
                }
            }
            return null;
        });
    }
}