package com.br.entrada.saida.pessoas.repository;

import com.br.entrada.saida.pessoas.model.Acompanhante;
import com.br.entrada.saida.pessoas.model.PacienteInternado;
import com.br.entrada.saida.pessoas.model.Pessoa;
import com.br.entrada.saida.pessoas.model.Registro;
import com.br.entrada.saida.pessoas.model.Unidade;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class InternacaoPaginacaoRepositoryTests {

    @Autowired
    private PacienteInternadoRepository pacienteRepository;

    @Autowired
    private AcompanhanteRepository acompanhanteRepository;

    @Autowired
    private PessoaRepository pessoaRepository;

    @Autowired
    private RegistroRepository registroRepository;

    @Test
    void paginaEFiltraPacientesESeusAcompanhantesNoBanco() {
        PacienteInternado pacienteHc1 = criarPaciente("Paciente Alpha", "11111111111", Unidade.HC1);
        PacienteInternado pacienteHc2 = criarPaciente("Paciente Beta", "22222222222", Unidade.HC2);
        PacienteInternado pacienteAlta = criarPaciente("Paciente Alta", "55555555555", Unidade.HC1);
        pacienteAlta.setHoraSaida(LocalDateTime.now());
        pacienteRepository.saveAll(List.of(pacienteHc1, pacienteHc2, pacienteAlta));

        Acompanhante acompanhanteHc1 = criarAcompanhante("Acompanhante Um", "33333333333", pacienteHc1);
        acompanhanteHc1.setAtivo(false);
        Acompanhante acompanhanteHc2 = criarAcompanhante("Acompanhante Dois", "44444444444", pacienteHc2);
        Acompanhante acompanhanteHistorico = criarAcompanhante("Acompanhante Antigo", "66666666666", pacienteHc1);
        acompanhanteHistorico.setHoraSaida(LocalDateTime.now());
        acompanhanteRepository.saveAll(List.of(acompanhanteHc1, acompanhanteHc2, acompanhanteHistorico));
        acompanhanteRepository.flush();

        Page<PacienteInternado> pacientes = pacienteRepository.buscarTodosPaginado(
                false, false, PageRequest.of(0, 1, Sort.by("nome").ascending()));
        Page<PacienteInternado> pacientesFiltrados = pacienteRepository.buscarPorTermoPaginado(
                "HC1", false, false, PageRequest.of(0, 10));
        Page<PacienteInternado> pacientesDaUnidade = pacienteRepository.buscarPorUnidadesPaginado(
                Set.of(Unidade.HC1), false, false, PageRequest.of(0, 10));
        Page<PacienteInternado> pacientesComTermoNaUnidade = pacienteRepository.buscarPorTermoEUnidadesPaginado(
                "HC1", Set.of(Unidade.HC1), false, false, PageRequest.of(0, 10));
        Page<PacienteInternado> pacientesHistoricos = pacienteRepository.buscarTodosPaginado(
                false, true, PageRequest.of(0, 10));
        Page<PacienteInternado> todosPacientes = pacienteRepository.buscarTodosPaginado(
                true, false, PageRequest.of(0, 10));

        Page<Acompanhante> acompanhantes = acompanhanteRepository.buscarTodosPaginado(
                false, false, PageRequest.of(0, 1, Sort.by("horaEntrada").descending()));
        Page<Acompanhante> acompanhantesPresentes = acompanhanteRepository.buscarTodosPaginado(
                false, false, PageRequest.of(0, 10));
        Page<Acompanhante> acompanhantesFiltrados = acompanhanteRepository.buscarPorTermoPaginado(
                "Alpha", false, false, PageRequest.of(0, 10));
        Page<Acompanhante> acompanhantesDaUnidade = acompanhanteRepository.buscarPorUnidadesPaginado(
                Set.of(Unidade.HC1), false, false, PageRequest.of(0, 10));
        Page<Acompanhante> acompanhantesComTermoNaUnidade = acompanhanteRepository.buscarPorTermoEUnidadesPaginado(
                "Alpha", Set.of(Unidade.HC1), false, false, PageRequest.of(0, 10));
        Page<Acompanhante> acompanhantesHistoricos = acompanhanteRepository.buscarTodosPaginado(
                false, true, PageRequest.of(0, 10));
        Page<Acompanhante> todosAcompanhantes = acompanhanteRepository.buscarTodosPaginado(
                true, false, PageRequest.of(0, 10));

        assertThat(pacientes.getTotalElements()).isEqualTo(2);
        assertThat(pacientes.getContent()).extracting(PacienteInternado::getNome).containsExactly("Paciente Alpha");
        assertThat(pacientesFiltrados.getContent()).extracting(PacienteInternado::getUnidade).containsExactly(Unidade.HC1);
        assertThat(pacientesDaUnidade.getTotalElements()).isEqualTo(1);
        assertThat(pacientesComTermoNaUnidade.getTotalElements()).isEqualTo(1);
        assertThat(pacientesHistoricos.getTotalElements()).isEqualTo(1);
        assertThat(todosPacientes.getTotalElements()).isEqualTo(3);
        assertThat(acompanhantes.getTotalElements()).isEqualTo(2);
        assertThat(acompanhantesPresentes.getContent()).anySatisfy(acompanhante ->
                assertThat(acompanhante.getAtivo()).isFalse());
        assertThat(acompanhantes.getContent()).allSatisfy(acompanhante ->
                assertThat(acompanhante.getPaciente().getNome()).isNotBlank());
        assertThat(acompanhantesFiltrados.getContent()).extracting(acompanhante -> acompanhante.getPaciente().getNome())
                .containsExactly("Paciente Alpha");
        assertThat(acompanhantesDaUnidade.getTotalElements()).isEqualTo(1);
        assertThat(acompanhantesComTermoNaUnidade.getTotalElements()).isEqualTo(1);
        assertThat(acompanhantesHistoricos.getTotalElements()).isEqualTo(1);
        assertThat(todosAcompanhantes.getTotalElements()).isEqualTo(3);
    }

    @Test
    void incrementaVersaoAoAlterarEntidadesDeMovimentacao() {
        PacienteInternado paciente = pacienteRepository.saveAndFlush(
                criarPaciente("Paciente Versão", "77777777777", Unidade.HC1));
        assertThat(paciente.getVersion()).isZero();
        paciente.setNome("Paciente atualizado");
        assertThat(pacienteRepository.saveAndFlush(paciente).getVersion()).isEqualTo(1L);

        Acompanhante acompanhante = criarAcompanhante("Acompanhante Versão", "88888888888", paciente);
        acompanhante = acompanhanteRepository.saveAndFlush(acompanhante);
        assertThat(acompanhante.getVersion()).isZero();
        acompanhante.setNome("Acompanhante atualizado");
        assertThat(acompanhanteRepository.saveAndFlush(acompanhante).getVersion()).isEqualTo(1L);

        Pessoa pessoa = new Pessoa();
        pessoa.setNome("Pessoa teste");
        pessoa.setCpf("99999999999");
        pessoa.setUnidade(Unidade.HC1);
        pessoa = pessoaRepository.saveAndFlush(pessoa);

        Registro registro = new Registro();
        registro.setPessoa(pessoa);
        registro.setHoraEntrada(LocalDateTime.now());
        registro = registroRepository.saveAndFlush(registro);
        assertThat(registro.getVersion()).isZero();
        registro.setHoraSaida(LocalDateTime.now());
        assertThat(registroRepository.saveAndFlush(registro).getVersion()).isEqualTo(1L);
    }

    private PacienteInternado criarPaciente(String nome, String cpf, Unidade unidade) {
        PacienteInternado paciente = new PacienteInternado();
        paciente.setNome(nome);
        paciente.setCpf(cpf);
        paciente.setUnidade(unidade);
        paciente.setAndar("1");
        paciente.setLeito("10");
        paciente.setHoraEntrada(LocalDateTime.now());
        return paciente;
    }

    private Acompanhante criarAcompanhante(String nome, String cpf, PacienteInternado paciente) {
        Acompanhante acompanhante = new Acompanhante();
        acompanhante.setNome(nome);
        acompanhante.setCpf(cpf);
        acompanhante.setUnidade(paciente.getUnidade());
        acompanhante.setAndar(paciente.getAndar());
        acompanhante.setLeito(paciente.getLeito());
        acompanhante.setPaciente(paciente);
        acompanhante.setHoraEntrada(LocalDateTime.now());
        return acompanhante;
    }
}