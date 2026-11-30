package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Pessoa;
import com.br.entrada.saida.pessoas.model.Registro;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RegistroRepositoryTests {

    @Autowired
    private PessoaRepository pessoaRepository;

    @Autowired
    private RegistroRepository registroRepository;

    @Test
    void buscaUltimoRegistroDeCadaPessoaEmLote() {
        Pessoa pessoaComHistorico = criarPessoa("Pessoa A");
        Pessoa pessoaComUmRegistro = criarPessoa("Pessoa B");
        Pessoa pessoaSemRegistro = criarPessoa("Pessoa C");
        pessoaRepository.saveAll(List.of(pessoaComHistorico, pessoaComUmRegistro, pessoaSemRegistro));

        LocalDateTime horarioAntigo = LocalDateTime.of(2026, 1, 1, 8, 0);
        LocalDateTime horarioRecente = horarioAntigo.plusHours(2);
        Registro registroAntigo = criarRegistro(pessoaComHistorico, horarioAntigo);
        Registro registroRecente = criarRegistro(pessoaComHistorico, horarioRecente);
        Registro registroUnico = criarRegistro(pessoaComUmRegistro, horarioAntigo.plusHours(1));
        registroRepository.saveAll(List.of(registroAntigo, registroRecente, registroUnico));
        registroRepository.flush();

        List<Registro> ultimos = registroRepository.buscarUltimosRegistrosPorPessoas(
                List.of(pessoaComHistorico.getId(), pessoaComUmRegistro.getId(), pessoaSemRegistro.getId()));

        Map<UUID, LocalDateTime> horariosPorPessoa = ultimos.stream()
                .collect(Collectors.toMap(registro -> registro.getPessoa().getId(), Registro::getHoraEntrada));

        assertThat(horariosPorPessoa)
                .containsEntry(pessoaComHistorico.getId(), horarioRecente)
                .containsEntry(pessoaComUmRegistro.getId(), horarioAntigo.plusHours(1))
                .doesNotContainKey(pessoaSemRegistro.getId());
    }

    private Pessoa criarPessoa(String nome) {
        Pessoa pessoa = new Pessoa();
        pessoa.setNome(nome);
        return pessoa;
    }

    private Registro criarRegistro(Pessoa pessoa, LocalDateTime horaEntrada) {
        Registro registro = new Registro();
        registro.setPessoa(pessoa);
        registro.setHoraEntrada(horaEntrada);
        return registro;
    }
}