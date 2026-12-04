package com.br.entrada.saida.pessoas.v2.hospitalization.service;

import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteDto;
import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteDto;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.StatusInternacao;
import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import com.br.entrada.saida.pessoas.v2.hospitalization.model.Acompanhante;
import com.br.entrada.saida.pessoas.v2.hospitalization.model.PacienteInternado;
import com.br.entrada.saida.pessoas.v2.hospitalization.repository.AcompanhanteRepository;
import com.br.entrada.saida.pessoas.v2.hospitalization.repository.PacienteRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class InternacaoService {
    private final PacienteRepository pacientes;
    private final AcompanhanteRepository acompanhantes;

    @Transactional(readOnly = true)
    public List<PacienteDto> listarPacientes(String termo) {
        return pacientes.buscar(vazio(termo)).stream().map(this::dto).toList();
    }

    @Transactional(readOnly = true)
    public List<AcompanhanteDto> listarAcompanhantes() {
        return acompanhantes.findAllByOrderByHoraEntradaDesc().stream().map(this::dto).toList();
    }

    @Transactional
    public PacienteDto salvarPaciente(UUID id, PacienteRequest request) {
        return salvarPaciente(id, request, null);
    }

    @Transactional
    public PacienteDto salvarPaciente(UUID id, PacienteRequest request, UUID operadorId) {
        String cpf = limparCpf(request.cpf());
        if (cpf.length() != 11) throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        PacienteInternado paciente = id == null ? new PacienteInternado() : buscarPaciente(id);
        UUID atual = paciente.getId() == null ? new UUID(0, 0) : paciente.getId();
        if (pacientes.existsByCpfAndIdNot(cpf, atual)) throw new IllegalArgumentException("CPF já cadastrado para outro paciente.");
        paciente.setNome(request.nome().trim());
        paciente.setCpf(cpf);
        paciente.setTelefone(vazio(request.telefone()));
        paciente.setUnidade(Unidade.from(request.unidade()));
        paciente.setAndar(request.andar().trim());
        paciente.setLeito(request.leito().trim());
        paciente.setObservacao(vazio(request.observacao()));
        if (request.limiteSimultaneosAcompanhantes() != null) paciente.setLimiteSimultaneosAcompanhantes(request.limiteSimultaneosAcompanhantes());
        if (request.limiteTotalAcompanhantes() != null) paciente.setLimiteTotalAcompanhantes(request.limiteTotalAcompanhantes());
        paciente.setAutorizadoPor(vazio(request.autorizadoPor()));
        if (paciente.getHoraEntrada() == null) paciente.setHoraEntrada(LocalDateTime.now());
        if (paciente.getStatus() == null) paciente.setStatus(StatusInternacao.INTERNADO);
        if (id == null) paciente.setUsuarioEntradaId(operadorId);
        return dto(pacientes.save(paciente));
    }

    @Transactional
    public void darAlta(UUID id, String status) {
        darAlta(id, status, null);
    }

    @Transactional
    public void darAlta(UUID id, String status, UUID operadorId) {
        PacienteInternado paciente = pacientes.buscarInternadoComBloqueio(id)
                .orElseThrow(() -> new IllegalArgumentException("Paciente internado não encontrado."));
        if (!"ALTA".equals(status) && !"OBITO".equals(status)) throw new IllegalArgumentException("Status de saída inválido.");
        if (acompanhantes.countByPacienteIdAndAtivoTrueAndHoraSaidaIsNull(id) > 0) {
            throw new IllegalStateException("Registre a saída dos acompanhantes antes de finalizar a internação.");
        }
        paciente.setStatus(StatusInternacao.from(status));
        paciente.setHoraSaida(LocalDateTime.now());
        paciente.setUsuarioSaidaId(operadorId);
    }

    @Transactional
    public AcompanhanteDto cadastrarAcompanhante(AcompanhanteRequest request, String operadorCpf, String operadorNome) {
        return cadastrarAcompanhante(request, null, operadorCpf, operadorNome);
    }

    @Transactional
    public AcompanhanteDto cadastrarAcompanhante(AcompanhanteRequest request, UUID operadorId,
                                                  String operadorCpf, String operadorNome) {
        if (operadorCpf == null || operadorCpf.isBlank() || operadorNome == null || operadorNome.isBlank()) {
            throw new IllegalArgumentException("Operador não identificado para registrar a entrada do acompanhante.");
        }
        PacienteInternado paciente = pacientes.buscarInternadoComBloqueio(request.pacienteId())
                .orElseThrow(() -> new IllegalArgumentException("Paciente internado não encontrado."));
        String cpf = limparCpf(request.cpf());
        if (cpf.length() != 11) throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        if (acompanhantes.existsByCpfAndHoraSaidaIsNull(cpf)) {
            throw new IllegalStateException("Este acompanhante já possui uma entrada ativa.");
        }
        if (paciente.getLimiteTotalAcompanhantes() > 0
                && pacientesCountAtivos(paciente.getId()) >= paciente.getLimiteTotalAcompanhantes()) {
            throw new IllegalStateException("O limite total de acompanhantes ativos deste paciente foi atingido.");
        }
        if (paciente.getLimiteSimultaneosAcompanhantes() > 0
                && acompanhantes.countByPacienteIdAndAtivoTrueAndHoraSaidaIsNull(paciente.getId())
                >= paciente.getLimiteSimultaneosAcompanhantes()) {
            throw new IllegalStateException("O limite de acompanhantes simultâneos foi atingido.");
        }
        Acompanhante acompanhante = new Acompanhante();
        acompanhante.setPaciente(paciente);
        acompanhante.setNome(request.nome().trim());
        acompanhante.setCpf(cpf);
        acompanhante.setTelefone(vazio(request.telefone()));
        acompanhante.setUnidade(Unidade.from(request.unidade()));
        acompanhante.setAndar(request.andar().trim());
        acompanhante.setLeito(request.leito().trim());
        acompanhante.setAtivo(true);
        acompanhante.setHoraEntrada(LocalDateTime.now());
        acompanhante.setUsuarioEntradaId(operadorId);
        acompanhante.setUsuarioEntradaCpf(operadorCpf.trim());
        acompanhante.setUsuarioEntradaNome(operadorNome.trim());
        return dto(acompanhantes.save(acompanhante));
    }

    @Transactional
    public AcompanhanteDto editarAcompanhante(UUID id, AcompanhanteRequest request) {
        Acompanhante acompanhante = buscarAcompanhante(id);
        if (acompanhante.getHoraEntrada() != null && acompanhante.getHoraSaida() == null) {
            throw new IllegalStateException("Finalize a entrada do acompanhante antes de editar o cadastro.");
        }
        PacienteInternado paciente = pacientes.buscarInternadoComBloqueio(request.pacienteId())
                .orElseGet(() -> {
                    if (request.pacienteId().equals(acompanhante.getPaciente().getId())) {
                        return pacientes.findById(request.pacienteId()).orElseThrow(
                                () -> new IllegalArgumentException("Paciente internado não encontrado."));
                    }
                    throw new IllegalArgumentException("Só é possível vincular o acompanhante a um paciente internado.");
                });
        long ativos = acompanhantes.countByPacienteIdAndAtivoTrue(paciente.getId());
        if (!paciente.getId().equals(acompanhante.getPaciente().getId()) && acompanhante.getAtivo()
                && paciente.getLimiteTotalAcompanhantes() > 0 && ativos >= paciente.getLimiteTotalAcompanhantes()) {
            throw new IllegalStateException("O limite total de acompanhantes ativos deste paciente foi atingido.");
        }
        String cpf = limparCpf(request.cpf());
        if (cpf.length() != 11) throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        if (acompanhantes.existsByCpfAndHoraSaidaIsNullAndIdNot(cpf, id)) {
            throw new IllegalStateException("Este CPF já possui uma entrada ativa.");
        }
        acompanhante.setPaciente(paciente);
        acompanhante.setNome(request.nome().trim());
        acompanhante.setCpf(cpf);
        acompanhante.setTelefone(vazio(request.telefone()));
        acompanhante.setUnidade(Unidade.from(request.unidade()));
        acompanhante.setAndar(request.andar().trim());
        acompanhante.setLeito(request.leito().trim());
        return dto(acompanhante);
    }

    @Transactional
    public void registrarEntradaAcompanhante(UUID id, String operadorCpf, String operadorNome) {
        registrarEntradaAcompanhante(id, null, operadorCpf, operadorNome);
    }

    @Transactional
    public void registrarEntradaAcompanhante(UUID id, UUID operadorId, String operadorCpf, String operadorNome) {
        Acompanhante acompanhante = buscarAcompanhante(id);
        if (!Boolean.TRUE.equals(acompanhante.getAtivo())) throw new IllegalStateException("Acompanhante inativo não pode registrar entrada.");
        if (acompanhante.getHoraEntrada() != null && acompanhante.getHoraSaida() == null) {
            throw new IllegalStateException("Este acompanhante já possui uma entrada em andamento.");
        }
        if (acompanhantes.existsByCpfAndHoraSaidaIsNullAndIdNot(acompanhante.getCpf(), id)) {
            throw new IllegalStateException("Este acompanhante já possui uma entrada ativa.");
        }
        PacienteInternado paciente = pacientes.buscarInternadoComBloqueio(acompanhante.getPaciente().getId())
                .orElseThrow(() -> new IllegalStateException("O paciente não está internado."));
        if (paciente.getLimiteSimultaneosAcompanhantes() > 0
                && acompanhantes.countByPacienteIdAndAtivoTrueAndHoraSaidaIsNull(paciente.getId()) >= paciente.getLimiteSimultaneosAcompanhantes()) {
            throw new IllegalStateException("O limite de acompanhantes simultâneos foi atingido.");
        }
        acompanhante.setHoraEntrada(LocalDateTime.now());
        acompanhante.setHoraSaida(null);
        acompanhante.setUsuarioEntradaId(operadorId);
        acompanhante.setUsuarioEntradaCpf(operadorCpf);
        acompanhante.setUsuarioEntradaNome(operadorNome);
        acompanhante.setUsuarioSaidaId(null);
        acompanhante.setUsuarioSaidaCpf(null);
        acompanhante.setUsuarioSaidaNome(null);
    }

    @Transactional
    public void registrarSaidaAcompanhante(UUID id, String operadorCpf, String operadorNome) {
        registrarSaidaAcompanhante(id, null, operadorCpf, operadorNome);
    }

    @Transactional
    public void registrarSaidaAcompanhante(UUID id, UUID operadorId, String operadorCpf, String operadorNome) {
        Acompanhante acompanhante = buscarAcompanhante(id);
        if (acompanhante.getHoraEntrada() == null || acompanhante.getHoraSaida() != null) {
            throw new IllegalStateException("O acompanhante não possui uma entrada em andamento.");
        }
        acompanhante.setHoraSaida(LocalDateTime.now());
        acompanhante.setUsuarioSaidaId(operadorId);
        acompanhante.setUsuarioSaidaCpf(operadorCpf);
        acompanhante.setUsuarioSaidaNome(operadorNome);
    }

    @Transactional
    public void alternarStatusAcompanhante(UUID id, boolean ativo) {
        Acompanhante acompanhante = buscarAcompanhante(id);
        if (!ativo && acompanhante.getHoraEntrada() != null && acompanhante.getHoraSaida() == null) {
            throw new IllegalStateException("Não é possível inativar um acompanhante com entrada em andamento.");
        }
        acompanhante.setAtivo(ativo);
    }

    private long pacientesCountAtivos(UUID id) {
        return acompanhantes.countByPacienteIdAndAtivoTrue(id);
    }

    private PacienteInternado buscarPaciente(UUID id) {
        return pacientes.findById(id).orElseThrow(() -> new IllegalArgumentException("Paciente internado não encontrado."));
    }

    private Acompanhante buscarAcompanhante(UUID id) {
        return acompanhantes.findById(id).orElseThrow(() -> new IllegalArgumentException("Acompanhante não encontrado."));
    }

    private PacienteDto dto(PacienteInternado p) {
        return new PacienteDto(p.getId(), p.getNome(), p.getCpf(), p.getTelefone(), p.getUnidade().name(), p.getAndar(),
                p.getLeito(), p.getObservacao(), p.getStatus().name(), p.getHoraEntrada().toString(),
                p.getHoraSaida() == null ? null : p.getHoraSaida().toString(), p.getLimiteSimultaneosAcompanhantes(),
                p.getLimiteTotalAcompanhantes(), p.getAutorizadoPor());
    }

    private AcompanhanteDto dto(Acompanhante a) {
        return new AcompanhanteDto(a.getId(), a.getPaciente().getId(), a.getPaciente().getNome(), a.getNome(), a.getCpf(),
                a.getTelefone(), a.getUnidade().name(), a.getAndar(), a.getLeito(), a.getAtivo(),
                a.getHoraEntrada() == null ? null : a.getHoraEntrada().toString(),
                a.getHoraSaida() == null ? null : a.getHoraSaida().toString());
    }

    private String limparCpf(String cpf) { return cpf == null ? "" : cpf.replaceAll("\\D", ""); }
    private String vazio(String valor) { return valor == null || valor.isBlank() ? null : valor.trim(); }
}