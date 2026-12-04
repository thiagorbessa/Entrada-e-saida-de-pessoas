package com.br.entrada.saida.pessoas.v2.hospitalization.service;

import static org.junit.jupiter.api.Assertions.assertThrows;

import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteRequest;
import com.br.entrada.saida.pessoas.v2.hospitalization.repository.AcompanhanteRepository;
import com.br.entrada.saida.pessoas.v2.hospitalization.repository.PacienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:hospitalization-tests;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class InternacaoServiceTests {
    @Autowired private InternacaoService service;
    @Autowired private PacienteRepository pacientes;
    @Autowired private AcompanhanteRepository acompanhantes;

    @BeforeEach
    void limparDados() {
        acompanhantes.deleteAll();
        pacientes.deleteAll();
    }

    @Test
    void respeitaLimiteSimultaneoEPermiteNovaEntradaAposSaida() {
        var paciente = service.salvarPaciente(null, new PacienteRequest("Paciente", "12345678901", null,
                "HC1", "1", "101", null, 1, 5, null));
        var primeiro = service.cadastrarAcompanhante(new AcompanhanteRequest("Acompanhante 1", "11111111111",
                null, "HC1", "1", "101", paciente.id()), "99999999999", "Operador");
        org.junit.jupiter.api.Assertions.assertNotNull(primeiro.horaEntrada());
        assertThrows(IllegalStateException.class, () -> service.cadastrarAcompanhante(new AcompanhanteRequest(
                "Acompanhante 2", "22222222222", null, "HC1", "1", "101", paciente.id()),
                "99999999999", "Operador"));

        service.registrarSaidaAcompanhante(primeiro.id(), "99999999999", "Operador");
        var segundo = service.cadastrarAcompanhante(new AcompanhanteRequest("Acompanhante 2", "22222222222",
                null, "HC1", "1", "101", paciente.id()), "99999999999", "Operador");
        org.junit.jupiter.api.Assertions.assertNotNull(segundo.horaEntrada());
    }

    @Test
    void acompanhanteInativoNaoConsomeLimiteTotalEContinuaSemPermissaoDeEntrada() {
        var paciente = service.salvarPaciente(null, new PacienteRequest("Paciente", "12345678901", null,
                "HC1", "1", "101", null, 1, 1, null));
        var inativo = service.cadastrarAcompanhante(new AcompanhanteRequest("Acompanhante 1", "11111111111",
                null, "HC1", "1", "101", paciente.id()), "99999999999", "Operador");
        service.registrarSaidaAcompanhante(inativo.id(), "99999999999", "Operador");
        service.alternarStatusAcompanhante(inativo.id(), false);
        var novo = service.cadastrarAcompanhante(new AcompanhanteRequest("Acompanhante 2", "22222222222",
                null, "HC1", "1", "101", paciente.id()), "99999999999", "Operador");
        assertThrows(IllegalStateException.class,
                () -> service.registrarEntradaAcompanhante(inativo.id(), "99999999999", "Operador"));
        service.registrarSaidaAcompanhante(novo.id(), "99999999999", "Operador");
    }
}