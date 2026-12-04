package com.br.entrada.saida.pessoas.v2.audit;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;
import com.br.entrada.saida.pessoas.v2.contracts.InternalApiSecurityConfiguration;

@SpringBootApplication
@Import(InternalApiSecurityConfiguration.class)
public class AuditServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuditServiceApplication.class, args);
    }
}