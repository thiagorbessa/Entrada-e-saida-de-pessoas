package com.br.entrada.saida.pessoas.v2.hospitalization.api;

import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteDto;
import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteDto;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteRequest;
import com.br.entrada.saida.pessoas.v2.hospitalization.service.InternacaoService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class InternacaoApiController {
    private final InternacaoService service;

    @GetMapping("/pacientes-internados")
    public List<PacienteDto> pacientes(@RequestParam(required = false) String termo) {
        return service.listarPacientes(termo);
    }

    @PostMapping("/pacientes-internados")
    @ResponseStatus(HttpStatus.CREATED)
    public PacienteDto criarPaciente(@Valid @RequestBody PacienteRequest request,
                                     @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId) {
        return service.salvarPaciente(null, request, operadorId);
    }

    @PutMapping("/pacientes-internados/{id}")
    public PacienteDto editarPaciente(@PathVariable UUID id, @Valid @RequestBody PacienteRequest request) {
        return service.salvarPaciente(id, request, null);
    }

    @PostMapping("/pacientes-internados/{id}/saida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void darSaidaPaciente(@PathVariable UUID id, @RequestParam String status,
                                 @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId) {
        service.darAlta(id, status, operadorId);
    }

    @GetMapping("/acompanhantes")
    public List<AcompanhanteDto> acompanhantes() {
        return service.listarAcompanhantes();
    }

    @PostMapping("/acompanhantes")
    @ResponseStatus(HttpStatus.CREATED)
    public AcompanhanteDto criarAcompanhante(@Valid @RequestBody AcompanhanteRequest request,
                                              @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                                              @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                                              @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        return service.cadastrarAcompanhante(request, operadorId, cpf, nome);
    }

    @PutMapping("/acompanhantes/{id}")
    public AcompanhanteDto editarAcompanhante(@PathVariable UUID id, @Valid @RequestBody AcompanhanteRequest request) {
        return service.editarAcompanhante(id, request);
    }

    @PostMapping("/acompanhantes/{id}/entrada")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void entradaAcompanhante(@PathVariable UUID id,
                                    @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                                    @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                                    @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        service.registrarEntradaAcompanhante(id, operadorId, cpf, nome);
    }

    @PostMapping("/acompanhantes/{id}/saida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saidaAcompanhante(@PathVariable UUID id,
                                  @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                                  @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                                  @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        service.registrarSaidaAcompanhante(id, operadorId, cpf, nome);
    }

    @PatchMapping("/acompanhantes/{id}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void statusAcompanhante(@PathVariable UUID id, @RequestParam boolean ativo) {
        service.alternarStatusAcompanhante(id, ativo);
    }
}