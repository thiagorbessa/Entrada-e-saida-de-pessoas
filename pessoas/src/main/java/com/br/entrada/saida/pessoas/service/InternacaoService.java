package com.br.entrada.saida.pessoas.service;

import com.br.entrada.saida.pessoas.dto.AcompanhanteRecord;
import com.br.entrada.saida.pessoas.dto.PacienteInternadoRecord;
import com.br.entrada.saida.pessoas.exception.AcessoNegadoException;
import com.br.entrada.saida.pessoas.exception.RegraNegocioException;
import com.br.entrada.saida.pessoas.exception.RecursoNaoEncontradoException;
import com.br.entrada.saida.pessoas.model.*;
import com.br.entrada.saida.pessoas.repository.AcompanhanteRepository;
import com.br.entrada.saida.pessoas.repository.LogAuditoriaRepository;
import com.br.entrada.saida.pessoas.repository.PacienteInternadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InternacaoService {

    public static final String ENTIDADE_PACIENTE = "PACIENTE_INTERNADO";
    public static final String ENTIDADE_ACOMPANHANTE = "ACOMPANHANTE";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PacienteInternadoRepository pacienteRepository;
    private final AcompanhanteRepository acompanhanteRepository;
    private final AuditoriaService auditoriaService;
    private final LogAuditoriaRepository logAuditoriaRepository;
    private final FotoCadastroService fotoCadastroService;

    // ==========================================
    // CONTROLE DE PERMISSÃO POR UNIDADE
    // ==========================================
    public boolean isAdmin(Usuario usuario) {
        if (usuario == null || usuario.getPerfil() == null) return false;
        String perfil = usuario.getPerfil();
        return "ROLE_GERAL".equals(perfil) || "ROLE_ADMIN".equals(perfil);
    }

    public void validarPermissaoUnidade(Usuario operador, Unidade unidade) {
        if (isAdmin(operador)) return;
        if (operador == null || operador.getUnidades() == null || unidade == null
                || !operador.getUnidades().contains(unidade)) {
            throw new AcessoNegadoException("Você não tem permissão para visualizar ou movimentar cadastros desta unidade.");
        }
    }

    public boolean podeAlterarLimiteAcompanhantes(Usuario operador) {
        if (operador == null || operador.getPerfil() == null) return false;
        String perfil = operador.getPerfil();
        return "ROLE_GERAL".equals(perfil) || "ROLE_SISTEMA".equals(perfil)
                || "GERAL".equals(perfil) || "SISTEMA".equals(perfil);
    }

    private void aplicarConfiguracaoLimites(PacienteInternado paciente, PacienteInternadoRecord dto, Usuario operador) {
        // Configura limite simultâneo (padrão 1)
        if (podeAlterarLimiteAcompanhantes(operador)) {
            Integer novoSimultaneo = dto.limiteSimultaneosAcompanhantes();
            if (novoSimultaneo != null && novoSimultaneo >= 0) {
                paciente.setLimiteSimultaneosAcompanhantes(novoSimultaneo);
            } else {
                if (paciente.getLimiteSimultaneosAcompanhantes() == null) {
                    paciente.setLimiteSimultaneosAcompanhantes(1);
                }
            }
        } else {
            if (paciente.getLimiteSimultaneosAcompanhantes() == null) {
                paciente.setLimiteSimultaneosAcompanhantes(1);
            }
        }

        // Configura limite total de acompanhantes cadastrados (padrão 5)
        if (!podeAlterarLimiteAcompanhantes(operador)) {
            if (paciente.getLimiteTotalAcompanhantes() == null) {
                paciente.setLimiteTotalAcompanhantes(5);
            }
            return;
        }

        Integer novoLimite = dto.limiteTotalAcompanhantes();
        // Compatibilidade: se só veio limiteDiarioAcompanhantes (legacy), usa esse valor
        if (novoLimite == null && dto.limiteDiarioAcompanhantes() != null) {
            novoLimite = dto.limiteDiarioAcompanhantes();
        }
        if (novoLimite == null) {
            if (paciente.getLimiteTotalAcompanhantes() == null) {
                paciente.setLimiteTotalAcompanhantes(5);
            }
            return;
        }

        if (novoLimite < 0) {
            throw new RegraNegocioException("Dados inválidos", "O limite total de acompanhantes não pode ser negativo.");
        }

        if (novoLimite != 5) {
            if (dto.autorizadoPor() == null || dto.autorizadoPor().trim().isBlank()) {
                throw new RegraNegocioException("Autorização obrigatória", "Informe o nome e o cargo de quem autorizou a alteração do limite total de acompanhantes.");
            }
            paciente.setLimiteTotalAcompanhantes(novoLimite);
            paciente.setAutorizadoPor(dto.autorizadoPor().trim());
        } else {
            paciente.setLimiteTotalAcompanhantes(5);
            paciente.setAutorizadoPor(null);
        }
    }

    private String formatarDescricaoLimite(PacienteInternado paciente) {
        int lim = paciente.getLimiteTotalEfetivo();
        if (lim == 5) return "";
        String cap = (lim == 0) ? "Ilimitado (00)" : lim + " total";
        String aut = (paciente.getAutorizadoPor() != null && !paciente.getAutorizadoPor().isBlank())
                ? " | Autorizado por: " + paciente.getAutorizadoPor()
                : "";
        return " | Limite total de acompanhantes: " + cap + aut;
    }

    @Transactional(readOnly = true)
    public List<PacienteInternado> listarPacientesPorUsuario(Usuario usuario) {
        if (isAdmin(usuario)) {
            return pacienteRepository.findByHoraSaidaIsNullOrderByNomeAsc();
        }
        if (usuario == null || usuario.getUnidades() == null || usuario.getUnidades().isEmpty()) {
            return List.of();
        }
        return pacienteRepository.findByUnidadeInAndHoraSaidaIsNullOrderByNomeAsc(usuario.getUnidades());
    }

    @Transactional(readOnly = true)
    public Page<PacienteInternado> listarPacientesPaginado(Usuario usuario, String termo, boolean todos, boolean historico, Pageable pageable) {
        boolean temTermo = termo != null && !termo.isBlank();
        if (isAdmin(usuario)) {
            return temTermo
                    ? pacienteRepository.buscarPorTermoPaginado(termo.trim(), todos, historico, pageable)
                    : pacienteRepository.buscarTodosPaginado(todos, historico, pageable);
        }
        if (usuario == null || usuario.getUnidades() == null || usuario.getUnidades().isEmpty()) {
            return Page.empty(pageable);
        }
        return temTermo
                ? pacienteRepository.buscarPorTermoEUnidadesPaginado(termo.trim(), usuario.getUnidades(), todos, historico, pageable)
                : pacienteRepository.buscarPorUnidadesPaginado(usuario.getUnidades(), todos, historico, pageable);
    }

    @Transactional(readOnly = true)
    public List<PacienteInternado> listarPacientesAtivosPorUsuario(Usuario usuario) {
        if (isAdmin(usuario)) {
            return pacienteRepository.findByHoraSaidaIsNullOrderByNomeAsc();
        }
        if (usuario == null || usuario.getUnidades() == null || usuario.getUnidades().isEmpty()) {
            return List.of();
        }
        return pacienteRepository.findByUnidadeInAndHoraSaidaIsNullOrderByNomeAsc(usuario.getUnidades());
    }

    @Transactional(readOnly = true)
    public List<Acompanhante> listarAcompanhantesPorUsuario(Usuario usuario) {
        if (isAdmin(usuario)) {
            return acompanhanteRepository.findByHoraSaidaIsNullOrderByHoraEntradaDesc();
        }
        if (usuario == null || usuario.getUnidades() == null || usuario.getUnidades().isEmpty()) {
            return List.of();
        }
        return acompanhanteRepository.findByUnidadeInAndHoraSaidaIsNullOrderByHoraEntradaDesc(usuario.getUnidades());
    }

    @Transactional(readOnly = true)
    public Page<Acompanhante> listarAcompanhantesPaginado(Usuario usuario, String termo, boolean todos, boolean historico, Pageable pageable) {
        boolean temTermo = termo != null && !termo.isBlank();
        if (isAdmin(usuario)) {
            return temTermo
                    ? acompanhanteRepository.buscarPorTermoPaginado(termo.trim(), todos, historico, pageable)
                    : acompanhanteRepository.buscarTodosPaginado(todos, historico, pageable);
        }
        if (usuario == null || usuario.getUnidades() == null || usuario.getUnidades().isEmpty()) {
            return Page.empty(pageable);
        }
        return temTermo
                ? acompanhanteRepository.buscarPorTermoEUnidadesPaginado(termo.trim(), usuario.getUnidades(), todos, historico, pageable)
                : acompanhanteRepository.buscarPorUnidadesPaginado(usuario.getUnidades(), todos, historico, pageable);
    }

    private void validarLimitesAcompanhante(PacienteInternado paciente) {
        if (paciente == null || !paciente.isInternadoAtivo()) {
            throw new RegraNegocioException("Paciente não internado", "Acesso bloqueado: O paciente vinculado já recebeu Alta ou Óbito e não está internado.");
        }

        // Máximo de acompanhantes simultâneos conforme configuração do paciente (padrão 1)
        int limiteSimultaneos = paciente.getLimiteSimultaneosEfetivo();
        if (limiteSimultaneos > 0) {
            long simultaneos = acompanhanteRepository.countByPacienteAndHoraSaidaIsNull(paciente);
            if (simultaneos >= limiteSimultaneos) {
                throw new RegraNegocioException("Limite simultâneo atingido", "Acesso bloqueado: O paciente já possui " + limiteSimultaneos + " acompanhante(s) ativo(s) no momento. Registre uma saída antes de liberar nova entrada.");
            }
        }

        // Limite total de acompanhantes ativos cadastrados para este paciente (0 = ilimitado, padrão = 5)
        // Acompanhantes inativos não contam no limite
        int limiteTotal = paciente.getLimiteTotalEfetivo();
        if (limiteTotal > 0) {
            long totalAtivos = acompanhanteRepository.countByPacienteAndAtivoTrue(paciente);

            if (totalAtivos >= limiteTotal) {
                throw new RegraNegocioException("Limite de acompanhantes atingido",
                        "Acesso bloqueado: Limite total de " + limiteTotal
                        + " acompanhantes ativos cadastrados atingido para este paciente.");
            }
        }
    }

    // ==========================================
    // PACIENTE INTERNADO
    // ==========================================
    @Transactional
    public PacienteInternado registrarEntradaPaciente(PacienteInternadoRecord dto, Usuario operador) {
        return registrarEntradaPaciente(dto, operador, null);
    }

    @Transactional
    public PacienteInternado registrarEntradaPaciente(PacienteInternadoRecord dto, Usuario operador, MultipartFile foto) {
        validarPermissaoUnidade(operador, dto.unidade());

        String cpfLimpo = dto.cpf() != null ? dto.cpf().replaceAll("\\D", "") : null;

        Optional<PacienteInternado> existenteOpt = pacienteRepository.buscarPorCpfComBloqueio(cpfLimpo);
        if (existenteOpt.isPresent()) {
            PacienteInternado existente = existenteOpt.get();
            String cpfAnterior = existente.getCpf();

            validarPermissaoUnidade(operador, existente.getUnidade());

            if (existente.isObito()) {
                throw new RegraNegocioException("Registro finalizado", "Operação bloqueada: Este paciente possui registro finalizado por Óbito.");
            }
            if (existente.isInternadoAtivo()) {
                throw new RegraNegocioException("Paciente já internado", "Este paciente já possui uma internação ativa (sem registro de saída).");
            }

            existente.setNome(dto.nome());
            existente.setTelefone(dto.telefone());
            existente.setUnidade(dto.unidade());
            existente.setAndar(dto.andar());
            existente.setLeito(dto.leito());
            existente.setObservacao(dto.observacao());
            aplicarConfiguracaoLimites(existente, dto, operador);
            existente.setStatus(StatusInternacao.INTERNADO);
            existente.setHoraEntrada(LocalDateTime.now());
            existente.setHoraSaida(null);
            existente.setUsuarioEntrada(operador);
            existente.setUsuarioSaida(null);

            PacienteInternado salvo = pacienteRepository.save(existente);
            fotoCadastroService.atualizarFoto(TipoFotoCadastro.PACIENTE, cpfAnterior, cpfLimpo, foto);

            auditoriaService.registrar(operador, "ENTRADA", ENTIDADE_PACIENTE, salvo.getId(), salvo.getNome(),
                    "Nova entrada de internação | Unidade: " + salvo.getUnidade()
                            + " | Andar: " + salvo.getAndar()
                            + " | Leito: " + salvo.getLeito()
                            + formatarDescricaoLimite(salvo));
            return salvo;
        }

        PacienteInternado paciente = new PacienteInternado();
        paciente.setNome(dto.nome());
        paciente.setCpf(cpfLimpo);
        paciente.setTelefone(dto.telefone());
        paciente.setUnidade(dto.unidade());
        paciente.setAndar(dto.andar());
        paciente.setLeito(dto.leito());
        paciente.setObservacao(dto.observacao());
        aplicarConfiguracaoLimites(paciente, dto, operador);
        paciente.setStatus(StatusInternacao.INTERNADO);
        paciente.setHoraEntrada(LocalDateTime.now());
        paciente.setUsuarioEntrada(operador);

        PacienteInternado salvo;
        try {
            salvo = pacienteRepository.saveAndFlush(paciente);
        } catch (DataIntegrityViolationException ex) {
            if (ehDuplicidadeCpf(ex)) {
                throw new com.br.entrada.saida.pessoas.exception.CpfDuplicadoException(
                        "Já existe um paciente internado cadastrado com este CPF.");
            }
            throw ex;
        }
        fotoCadastroService.atualizarFoto(TipoFotoCadastro.PACIENTE, null, cpfLimpo, foto);

        auditoriaService.registrar(operador, "ENTRADA", ENTIDADE_PACIENTE, salvo.getId(), salvo.getNome(),
                "Entrada de internação | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito()
                        + formatarDescricaoLimite(salvo));
        return salvo;
    }

    private boolean ehDuplicidadeCpf(DataIntegrityViolationException ex) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof SQLException sqlException
                    && (sqlException.getErrorCode() == 1062 || "23505".equals(sqlException.getSQLState()))) {
                return true;
            }
            String mensagem = causa.getMessage();
            if (mensagem != null && (mensagem.toLowerCase().contains("duplicate")
                    || mensagem.toLowerCase().contains("unique constraint"))) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public PacienteInternado registrarNovaEntradaPaciente(UUID idPaciente, Usuario operador) {
        PacienteInternado paciente = pacienteRepository.buscarPorIdComBloqueio(idPaciente)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        validarPermissaoUnidade(operador, paciente.getUnidade());

        if (paciente.isObito()) {
            throw new RegraNegocioException("Registro finalizado", "Operação bloqueada: Registro finalizado por Óbito não permite nova entrada.");
        }
        if (paciente.isInternadoAtivo()) {
            throw new RegraNegocioException("Paciente já internado", "Este paciente já está internado no momento.");
        }

        paciente.setStatus(StatusInternacao.INTERNADO);
        paciente.setHoraEntrada(LocalDateTime.now());
        paciente.setHoraSaida(null);
        paciente.setUsuarioEntrada(operador);
        paciente.setUsuarioSaida(null);

        PacienteInternado salvo = pacienteRepository.save(paciente);

        auditoriaService.registrar(operador, "ENTRADA", ENTIDADE_PACIENTE, salvo.getId(), salvo.getNome(),
                "Nova entrada após Alta | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito());
        return salvo;
    }

    @Transactional
    public PacienteInternado registrarSaidaPaciente(UUID idPaciente, StatusInternacao statusSaida, Usuario operador) {
        PacienteInternado paciente = pacienteRepository.buscarPorIdComBloqueio(idPaciente)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        validarPermissaoUnidade(operador, paciente.getUnidade());

        if (!paciente.isInternadoAtivo()) {
            throw new RegraNegocioException("Saída já registrada", "Este paciente já possui registro de saída.");
        }
        if (statusSaida == null || statusSaida == StatusInternacao.INTERNADO) {
            throw new RegraNegocioException("Dados inválidos", "Selecione um motivo de saída válido (Alta ou Óbito).");
        }

        LocalDateTime agora = LocalDateTime.now();

        if (paciente.getAcompanhantes() != null) {
            for (Acompanhante acomp : paciente.getAcompanhantes()) {
                if (acomp.getHoraSaida() == null) {
                    acomp.setHoraSaida(agora);
                    acomp.setUsuarioSaida(operador);
                    acompanhanteRepository.save(acomp);

                    auditoriaService.registrar(operador, "SAIDA", ENTIDADE_ACOMPANHANTE, acomp.getId(), acomp.getNome(),
                            "Saída automática por " + statusSaida.getDescricao() + " do paciente " + paciente.getNome()
                                    + " | Entrada: " + (acomp.getHoraEntrada() != null ? acomp.getHoraEntrada().format(FMT) : "-")
                                    + " | Saída: " + agora.format(FMT));
                }
            }
        }

        paciente.setStatus(statusSaida);
        paciente.setHoraSaida(agora);
        paciente.setUsuarioSaida(operador);

        PacienteInternado salvo = pacienteRepository.save(paciente);

        auditoriaService.registrar(operador, "SAIDA (" + statusSaida.getDescricao().toUpperCase() + ")",
                ENTIDADE_PACIENTE, salvo.getId(), salvo.getNome(),
                "Motivo: " + statusSaida.getDescricao()
                        + " | Entrada: " + (salvo.getHoraEntrada() != null ? salvo.getHoraEntrada().format(FMT) : "-")
                        + " | Saída: " + agora.format(FMT)
                        + " | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito());
        return salvo;
    }

    // ==========================================
    // ACOMPANHANTE
    // ==========================================
    @Transactional
    public Acompanhante registrarEntradaAcompanhante(AcompanhanteRecord dto, Usuario operador) {
        return registrarEntradaAcompanhante(dto, operador, null);
    }

    @Transactional
    public Acompanhante registrarEntradaAcompanhante(AcompanhanteRecord dto, Usuario operador, MultipartFile foto) {
        if (dto.pacienteId() == null) {
            throw new RegraNegocioException("Dados obrigatórios", "É obrigatório informar o paciente vinculado ao acompanhante.");
        }

        validarPermissaoUnidade(operador, dto.unidade());

        PacienteInternado paciente = pacienteRepository.buscarPorIdComBloqueio(dto.pacienteId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        validarPermissaoUnidade(operador, paciente.getUnidade());
        validarLimitesAcompanhante(paciente);

        String cpfLimpo = dto.cpf() != null ? dto.cpf().replaceAll("\\D", "") : null;
        if (acompanhanteRepository.existsByCpfAndHoraSaidaIsNull(cpfLimpo)) {
            throw new RegraNegocioException("Entrada já ativa", "Este acompanhante já possui uma entrada ativa sem registro de saída.");
        }

        Acompanhante acompanhante = acompanhanteRepository
                .findFirstByCpfAndPacienteIdOrderByHoraEntradaDesc(cpfLimpo, paciente.getId())
                .orElseGet(Acompanhante::new);
        String cpfAnterior = acompanhante.getCpf();

        // Verifica se o acompanhante está ativo
        if (acompanhante.getId() != null && Boolean.FALSE.equals(acompanhante.getAtivo())) {
            throw new RegraNegocioException("Acompanhante desativado", "Acesso bloqueado: Este acompanhante está desativado e não pode registrar entrada.");
        }

        acompanhante.setNome(dto.nome());
        acompanhante.setCpf(cpfLimpo);
        acompanhante.setTelefone(dto.telefone());
        acompanhante.setUnidade(dto.unidade());
        acompanhante.setAndar(dto.andar());
        acompanhante.setLeito(dto.leito());
        acompanhante.setPaciente(paciente);
        acompanhante.setHoraEntrada(LocalDateTime.now());
        acompanhante.setHoraSaida(null);
        acompanhante.setUsuarioEntrada(operador);
        acompanhante.setUsuarioSaida(null);
        acompanhante.setUsuarioEntradaCpf(operador.getCpf());
        acompanhante.setUsuarioEntradaNome(operador.getNomeCompleto());
        acompanhante.setUsuarioSaidaCpf(null);
        acompanhante.setUsuarioSaidaNome(null);

        Acompanhante salvo = acompanhanteRepository.save(acompanhante);
        fotoCadastroService.atualizarFoto(TipoFotoCadastro.ACOMPANHANTE, cpfAnterior, cpfLimpo, foto);

        auditoriaService.registrar(operador, "ENTRADA", ENTIDADE_ACOMPANHANTE, salvo.getId(), salvo.getNome(),
                "Paciente vinculado: " + paciente.getNome()
                        + " | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito());
        return salvo;
    }

    @Transactional
    public Acompanhante registrarNovaEntradaAcompanhante(UUID idAcompanhante, Usuario operador) {
        Acompanhante referencia = acompanhanteRepository.findById(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        PacienteInternado paciente = pacienteRepository.buscarPorIdComBloqueio(referencia.getPaciente().getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));
        Acompanhante acompanhante = acompanhanteRepository.buscarPorIdComBloqueio(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        validarPermissaoUnidade(operador, acompanhante.getUnidade());

        if (acompanhante.getHoraSaida() == null) {
            throw new RegraNegocioException("Entrada já ativa", "Este acompanhante já possui uma entrada ativa.");
        }

        // Verifica se o acompanhante está ativo
        if (Boolean.FALSE.equals(acompanhante.getAtivo())) {
            throw new RegraNegocioException("Acompanhante desativado", "Acesso bloqueado: Este acompanhante está desativado e não pode registrar entrada.");
        }

        paciente = acompanhante.getPaciente();
        validarPermissaoUnidade(operador, paciente.getUnidade());
        validarLimitesAcompanhante(paciente);

        if (acompanhanteRepository.existsByCpfAndHoraSaidaIsNull(acompanhante.getCpf())) {
            throw new RegraNegocioException("Entrada já ativa", "Este acompanhante já possui uma entrada ativa em outro vínculo.");
        }

        acompanhante.setUnidade(paciente.getUnidade());
        acompanhante.setAndar(paciente.getAndar());
        acompanhante.setLeito(paciente.getLeito());
        acompanhante.setHoraEntrada(LocalDateTime.now());
        acompanhante.setHoraSaida(null);
        acompanhante.setUsuarioEntrada(operador);
        acompanhante.setUsuarioSaida(null);
        acompanhante.setUsuarioEntradaCpf(operador.getCpf());
        acompanhante.setUsuarioEntradaNome(operador.getNomeCompleto());
        acompanhante.setUsuarioSaidaCpf(null);
        acompanhante.setUsuarioSaidaNome(null);

        Acompanhante salvo = acompanhanteRepository.save(acompanhante);

        auditoriaService.registrar(operador, "ENTRADA", ENTIDADE_ACOMPANHANTE, salvo.getId(), salvo.getNome(),
                "Nova entrada | Paciente vinculado: " + paciente.getNome()
                        + " | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito());
        return salvo;
    }

    @Transactional
    public Acompanhante registrarSaidaAcompanhante(UUID idAcompanhante, Usuario operador) {
        Acompanhante referencia = acompanhanteRepository.findById(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        PacienteInternado paciente = pacienteRepository.buscarPorIdComBloqueio(referencia.getPaciente().getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));
        Acompanhante acompanhante = acompanhanteRepository.buscarPorIdComBloqueio(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        validarPermissaoUnidade(operador, acompanhante.getUnidade());

        if (acompanhante.getHoraSaida() != null) {
            throw new RegraNegocioException("Saída já registrada", "Este acompanhante já possui registro de saída.");
        }

        // Verifica se o acompanhante está ativo
        if (Boolean.FALSE.equals(acompanhante.getAtivo())) {
            throw new RegraNegocioException("Acompanhante desativado", "Acesso bloqueado: Este acompanhante está desativado e não pode registrar saída.");
        }

        LocalDateTime agora = LocalDateTime.now();
        acompanhante.setHoraSaida(agora);
        acompanhante.setUsuarioSaida(operador);
        acompanhante.setUsuarioSaidaCpf(operador.getCpf());
        acompanhante.setUsuarioSaidaNome(operador.getNomeCompleto());
        Acompanhante salvo = acompanhanteRepository.save(acompanhante);

        auditoriaService.registrar(operador, "SAIDA", ENTIDADE_ACOMPANHANTE, salvo.getId(), salvo.getNome(),
                "Paciente vinculado: " + (salvo.getPaciente() != null ? salvo.getPaciente().getNome() : "-")
                        + " | Entrada: " + (salvo.getHoraEntrada() != null ? salvo.getHoraEntrada().format(FMT) : "-")
                        + " | Saída: " + agora.format(FMT)
                        + " | Unidade: " + salvo.getUnidade()
                        + " | Andar: " + salvo.getAndar()
                        + " | Leito: " + salvo.getLeito());
        return salvo;
    }

    // ==========================================
    // CONSULTA DE HISTÓRICO VIA LOG DE AUDITORIA
    // ==========================================
    @Transactional(readOnly = true)
    public List<LogAuditoria> buscarLogsPaciente(UUID pacienteId) {
        return logAuditoriaRepository.findByEntidadeIdAndEntidadeOrderByDataHoraDesc(pacienteId, ENTIDADE_PACIENTE);
    }

    @Transactional(readOnly = true)
    public List<LogAuditoria> buscarLogsAcompanhante(UUID acompanhanteId) {
        return logAuditoriaRepository.findByEntidadeIdAndEntidadeOrderByDataHoraDesc(acompanhanteId, ENTIDADE_ACOMPANHANTE);
    }

    private boolean podeExcluir(Usuario operador) {
        if (operador == null || operador.getPerfil() == null) return false;
        String perfil = operador.getPerfil();
        return "ROLE_SISTEMA".equals(perfil) || "ROLE_GERAL".equals(perfil)
                || "SISTEMA".equals(perfil) || "GERAL".equals(perfil);
    }

    // ==========================================
    // EDITAR E EXCLUIR PACIENTE INTERNADO
    // ==========================================
    @Transactional
    public PacienteInternado editarPaciente(UUID id, PacienteInternadoRecord dto, Usuario operador) {
        return editarPaciente(id, dto, operador, null);
    }

    @Transactional
    public PacienteInternado editarPaciente(UUID id, PacienteInternadoRecord dto, Usuario operador, MultipartFile foto) {
        PacienteInternado paciente = pacienteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        validarPermissaoUnidade(operador, paciente.getUnidade());
        validarPermissaoUnidade(operador, dto.unidade());

        String cpfLimpo = dto.cpf() != null ? dto.cpf().replaceAll("\\D", "") : null;
        if (cpfLimpo != null && !cpfLimpo.equals(paciente.getCpf())) {
            pacienteRepository.findByCpf(cpfLimpo).ifPresent(outro -> {
                if (!outro.getId().equals(id)) {
                    throw new RegraNegocioException("CPF duplicado", "Já existe outro paciente cadastrado com este CPF.");
                }
            });
        }

        String cpfAnterior = paciente.getCpf();
        int limiteAnterior = paciente.getLimiteTotalEfetivo();
        String autorizacaoAnterior = paciente.getAutorizadoPor();

        paciente.setNome(dto.nome());
        paciente.setCpf(cpfLimpo);
        paciente.setTelefone(dto.telefone());
        paciente.setUnidade(dto.unidade());
        paciente.setAndar(dto.andar());
        paciente.setLeito(dto.leito());
        paciente.setObservacao(dto.observacao());
        aplicarConfiguracaoLimites(paciente, dto, operador);

        StringBuilder detalhes = new StringBuilder(String.format(
                "Edição | Nome: '%s' -> '%s' | CPF: '%s' -> '%s' | Unidade: %s -> %s | Andar: '%s' -> '%s' | Leito: '%s' -> '%s'",
                paciente.getNome(), dto.nome(),
                paciente.getCpf(), cpfLimpo,
                paciente.getUnidade(), dto.unidade(),
                paciente.getAndar(), dto.andar(),
                paciente.getLeito(), dto.leito()
        ));

        if (limiteAnterior != paciente.getLimiteTotalEfetivo()
                || (paciente.getAutorizadoPor() != null && !paciente.getAutorizadoPor().equals(autorizacaoAnterior))) {
            detalhes.append(formatarDescricaoLimite(paciente));
        }

        PacienteInternado salvo = pacienteRepository.save(paciente);
        fotoCadastroService.atualizarFoto(TipoFotoCadastro.PACIENTE, cpfAnterior, cpfLimpo, foto);
        auditoriaService.registrar(operador, "EDICAO", ENTIDADE_PACIENTE, salvo.getId(), salvo.getNome(), detalhes.toString());
        return salvo;
    }

    @Transactional
    public void excluirPaciente(UUID id, Usuario operador) {
        if (!podeExcluir(operador)) {
            throw new AcessoNegadoException("Apenas Administrador do Sistema ou Administrador Geral pode apagar registros.");
        }

        PacienteInternado paciente = pacienteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));

        validarPermissaoUnidade(operador, paciente.getUnidade());

        String nome = paciente.getNome();
        String cpf = paciente.getCpf();
        pacienteRepository.delete(paciente);

        auditoriaService.registrar(operador, "EXCLUSAO", ENTIDADE_PACIENTE, id, nome,
                "Paciente internado excluído (CPF: " + cpf + ")");
    }

    // ==========================================
    // ATIVAR / DESATIVAR ACOMPANHANTE
    // ==========================================
    @Transactional
    public Acompanhante alternarStatusAcompanhante(UUID idAcompanhante, Usuario operador) {
        Acompanhante referencia = acompanhanteRepository.findById(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        pacienteRepository.buscarPorIdComBloqueio(referencia.getPaciente().getId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente internado não encontrado."));
        Acompanhante acompanhante = acompanhanteRepository.buscarPorIdComBloqueio(idAcompanhante)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        validarPermissaoUnidade(operador, acompanhante.getUnidade());

        boolean novoStatus = !Boolean.TRUE.equals(acompanhante.getAtivo());
        PacienteInternado paciente = acompanhante.getPaciente();

        if (novoStatus) {
            // Ao reativar, garante que o paciente não ultrapasse o limite total de acompanhantes ativos
            if (paciente != null) {
                int limiteTotal = paciente.getLimiteTotalEfetivo();
                if (limiteTotal > 0) {
                    long totalAtivos = acompanhanteRepository.countByPacienteAndAtivoTrue(paciente);
                    if (totalAtivos >= limiteTotal) {
                        throw new RegraNegocioException("Limite de acompanhantes atingido",
                                "Não é possível reativar: O paciente já atingiu o limite de " + limiteTotal
                                        + " acompanhantes ativos cadastrados.");
                    }
                }
            }
        } else {
            // Ao desativar, se ainda estiver com entrada em aberto (horaSaida == null), registra a saída automaticamente
            if (acompanhante.getHoraSaida() == null) {
                LocalDateTime agora = LocalDateTime.now();
                acompanhante.setHoraSaida(agora);
                acompanhante.setUsuarioSaida(operador);

                auditoriaService.registrar(operador, "SAIDA", ENTIDADE_ACOMPANHANTE, acompanhante.getId(), acompanhante.getNome(),
                        "Saída automática por desativação | Paciente vinculado: "
                                + (paciente != null ? paciente.getNome() : "-")
                                + " | Entrada: " + (acompanhante.getHoraEntrada() != null ? acompanhante.getHoraEntrada().format(FMT) : "-")
                                + " | Saída: " + agora.format(FMT));
            }
        }

        acompanhante.setAtivo(novoStatus);
        Acompanhante salvo = acompanhanteRepository.save(acompanhante);

        auditoriaService.registrar(operador, "ALTERACAO_STATUS", ENTIDADE_ACOMPANHANTE, salvo.getId(), salvo.getNome(),
                "Status alterado para: " + (novoStatus ? "Ativo" : "Inativo"));
        return salvo;
    }

    // ==========================================
    // EDITAR E EXCLUIR ACOMPANHANTE
    // ==========================================
    @Transactional
    public Acompanhante editarAcompanhante(UUID id, AcompanhanteRecord dto, Usuario operador) {
        return editarAcompanhante(id, dto, operador, null);
    }

    @Transactional
    public Acompanhante editarAcompanhante(UUID id, AcompanhanteRecord dto, Usuario operador, MultipartFile foto) {
        Acompanhante acompanhante = acompanhanteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        validarPermissaoUnidade(operador, acompanhante.getUnidade());
        validarPermissaoUnidade(operador, dto.unidade());

        String cpfLimpo = dto.cpf() != null ? dto.cpf().replaceAll("\\D", "") : null;
        String cpfAnterior = acompanhante.getCpf();

        PacienteInternado paciente = acompanhante.getPaciente();
        if (dto.pacienteId() != null && (paciente == null || !paciente.getId().equals(dto.pacienteId()))) {
            paciente = pacienteRepository.findById(dto.pacienteId())
                    .orElseThrow(() -> new RecursoNaoEncontradoException("Paciente vinculado não encontrado."));
            validarPermissaoUnidade(operador, paciente.getUnidade());
            acompanhante.setPaciente(paciente);
        }

        String detalhes = String.format(
                "Edição | Nome: '%s' -> '%s' | CPF: '%s' -> '%s' | Unidade: %s -> %s | Andar: '%s' -> '%s' | Leito: '%s' -> '%s'",
                acompanhante.getNome(), dto.nome(),
                acompanhante.getCpf(), cpfLimpo,
                acompanhante.getUnidade(), dto.unidade(),
                acompanhante.getAndar(), dto.andar(),
                acompanhante.getLeito(), dto.leito()
        );

        acompanhante.setNome(dto.nome());
        acompanhante.setCpf(cpfLimpo);
        acompanhante.setTelefone(dto.telefone());
        acompanhante.setUnidade(dto.unidade());
        acompanhante.setAndar(dto.andar());
        acompanhante.setLeito(dto.leito());

        Acompanhante salvo = acompanhanteRepository.save(acompanhante);
        fotoCadastroService.atualizarFoto(TipoFotoCadastro.ACOMPANHANTE, cpfAnterior, cpfLimpo, foto);
        auditoriaService.registrar(operador, "EDICAO", ENTIDADE_ACOMPANHANTE, salvo.getId(), salvo.getNome(), detalhes);
        return salvo;
    }

    @Transactional
    public void excluirAcompanhante(UUID id, Usuario operador) {
        if (!podeExcluir(operador)) {
            throw new AcessoNegadoException("Apenas Administrador do Sistema ou Administrador Geral pode apagar registros.");
        }

        Acompanhante acompanhante = acompanhanteRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Acompanhante não encontrado."));

        validarPermissaoUnidade(operador, acompanhante.getUnidade());

        String nome = acompanhante.getNome();
        String cpf = acompanhante.getCpf();
        acompanhanteRepository.delete(acompanhante);

        auditoriaService.registrar(operador, "EXCLUSAO", ENTIDADE_ACOMPANHANTE, id, nome,
                "Acompanhante excluído (CPF: " + cpf + ")");
    }
}