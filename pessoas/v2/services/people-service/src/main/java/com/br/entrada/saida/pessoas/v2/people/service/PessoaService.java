package com.br.entrada.saida.pessoas.v2.people.service;

import com.br.entrada.saida.pessoas.v2.contracts.PessoaDto;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaRequest;
import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import com.br.entrada.saida.pessoas.v2.people.model.MovimentoPessoa;
import com.br.entrada.saida.pessoas.v2.people.model.Pessoa;
import com.br.entrada.saida.pessoas.v2.people.repository.MovimentoPessoaRepository;
import com.br.entrada.saida.pessoas.v2.people.repository.PessoaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PessoaService {
    private final PessoaRepository pessoas;
    private final MovimentoPessoaRepository movimentos;

    @Transactional(readOnly = true)
    public List<PessoaDto> listar(String termo) {
        var movimentosAbertos = movimentos.findByHoraSaidaIsNull().stream()
                .collect(java.util.stream.Collectors.toMap(m -> m.getPessoa().getId(), m -> m, (a, b) -> a));
        return pessoas.buscar(termo == null || termo.isBlank() ? null : termo.trim()).stream()
                .map(p -> dto(p, movimentosAbertos.get(p.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public PessoaDto buscar(UUID id) {
        return dto(obter(id), null);
    }

    @Transactional
    public PessoaDto salvar(UUID id, PessoaRequest request, UUID operadorId, String operadorCpf, String operadorNome) {
        String cpf = limparCpf(request.cpf());
        if (cpf.length() != 11) {
            throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        }
        Pessoa pessoa = id == null ? new Pessoa() : obter(id);
        if (pessoas.existsByCpfAndIdNot(cpf, pessoa.getId() == null ? new UUID(0, 0) : pessoa.getId())) {
            throw new IllegalArgumentException("Já existe uma pessoa cadastrada com este CPF.");
        }
        pessoa.setCpf(cpf);
        pessoa.setNome(request.nome().trim());
        pessoa.setIdentidade(vazioParaNull(request.identidade()));
        pessoa.setTelefone(vazioParaNull(request.telefone()));
        pessoa.setUnidade(Unidade.from(request.unidade()));
        pessoa.setSetor(request.setor().trim());
        pessoa.setAndar(request.andar().trim());
        pessoa.setPaciente(request.paciente().trim());
        pessoa.setObservacao(vazioParaNull(request.observacao()));
        pessoa.setUsuarioResponsavelId(operadorId);
        pessoa.setUsuarioResponsavelCpf(vazioParaNull(operadorCpf));
        pessoa.setUsuarioResponsavelNome(vazioParaNull(operadorNome));
        return dto(pessoas.save(pessoa), null);
    }

    @Transactional
    public void excluir(UUID id) {
        Pessoa pessoa = obter(id);
        if (movimentos.existsByPessoaIdAndHoraSaidaIsNull(id)) {
            throw new IllegalStateException("Finalize a entrada em andamento antes de excluir a pessoa.");
        }
        movimentos.excluirPorPessoaId(id);
        pessoas.delete(pessoa);
    }

    @Transactional(readOnly = true)
    public List<PessoaDto> historico(UUID id) {
        Pessoa pessoa = obter(id);
        return movimentos.findByPessoaIdOrderByHoraEntradaDesc(id).stream()
                .map(m -> dto(pessoa, m)).toList();
    }

    @Transactional
    public void registrarEntrada(UUID pessoaId, UUID operadorId, String operadorCpf, String operadorNome) {
        Pessoa pessoa = pessoas.buscarComBloqueio(pessoaId)
                .orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada."));
        if (movimentos.existsByPessoaIdAndHoraSaidaIsNull(pessoaId)) {
            throw new IllegalStateException("Esta pessoa já possui uma entrada em andamento.");
        }
        MovimentoPessoa movimento = new MovimentoPessoa();
        movimento.setPessoa(pessoa);
        movimento.setHoraEntrada(LocalDateTime.now());
        movimento.setUnidade(pessoa.getUnidade());
        movimento.setSetor(pessoa.getSetor());
        movimento.setAndar(pessoa.getAndar());
        movimento.setPaciente(pessoa.getPaciente());
        movimento.setUsuarioEntradaId(operadorId);
        movimento.setUsuarioEntradaCpf(operadorCpf);
        movimento.setUsuarioEntradaNome(operadorNome);
        movimentos.save(movimento);
    }

    @Transactional
    public void registrarSaida(UUID movimentoId, UUID operadorId, String operadorCpf, String operadorNome) {
        MovimentoPessoa movimento = movimentos.buscarComBloqueio(movimentoId)
                .orElseThrow(() -> new IllegalArgumentException("Registro de entrada não encontrado."));
        if (movimento.getHoraSaida() != null) {
            throw new IllegalStateException("Este registro já foi finalizado.");
        }
        movimento.setHoraSaida(LocalDateTime.now());
        movimento.setUsuarioSaidaId(operadorId);
        movimento.setUsuarioSaidaCpf(operadorCpf);
        movimento.setUsuarioSaidaNome(operadorNome);
    }

    private Pessoa obter(UUID id) {
        return pessoas.findById(id).orElseThrow(() -> new IllegalArgumentException("Pessoa não encontrada."));
    }

    private PessoaDto dto(Pessoa pessoa, MovimentoPessoa movimento) {
        return new PessoaDto(pessoa.getId(), movimento == null ? null : movimento.getId(), pessoa.getCpf(),
                pessoa.getIdentidade(), pessoa.getNome(), pessoa.getTelefone(),
                movimento == null ? pessoa.getUnidade().name() : movimento.getUnidade().name(),
                movimento == null ? pessoa.getSetor() : movimento.getSetor(),
                movimento == null ? pessoa.getAndar() : movimento.getAndar(),
                movimento == null ? pessoa.getPaciente() : movimento.getPaciente(),
                pessoa.getObservacao(), movimento == null ? null : movimento.getHoraEntrada().toString(),
                movimento == null || movimento.getHoraSaida() == null ? null : movimento.getHoraSaida().toString());
    }

    private String limparCpf(String cpf) {
        return cpf == null ? "" : cpf.replaceAll("\\D", "");
    }

    private String vazioParaNull(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}