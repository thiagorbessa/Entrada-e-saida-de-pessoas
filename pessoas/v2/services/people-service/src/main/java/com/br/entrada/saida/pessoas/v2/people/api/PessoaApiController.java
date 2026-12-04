package com.br.entrada.saida.pessoas.v2.people.api;

import com.br.entrada.saida.pessoas.v2.contracts.PessoaDto;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaRequest;
import com.br.entrada.saida.pessoas.v2.people.service.PessoaService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/pessoas")
@RequiredArgsConstructor
public class PessoaApiController {
    private final PessoaService service;

    @GetMapping
    public List<PessoaDto> listar(@RequestParam(required = false) String termo) {
        return service.listar(termo);
    }

    @GetMapping("/{id}")
    public PessoaDto buscar(@PathVariable UUID id) {
        return service.buscar(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PessoaDto criar(@Valid @RequestBody PessoaRequest request,
                           @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                           @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                           @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        return service.salvar(null, request, operadorId, cpf, nome);
    }

    @PutMapping("/{id}")
    public PessoaDto editar(@PathVariable UUID id, @Valid @RequestBody PessoaRequest request,
                            @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                            @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                            @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        return service.salvar(id, request, operadorId, cpf, nome);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @GetMapping("/{id}/historico")
    public List<PessoaDto> historico(@PathVariable UUID id) {
        return service.historico(id);
    }

    @PostMapping("/{id}/entrada")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void entrada(@PathVariable UUID id,
                        @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                        @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                        @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        service.registrarEntrada(id, operadorId, cpf, nome);
    }

    @PostMapping("/registros/{registroId}/saida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void saida(@PathVariable UUID registroId,
                      @RequestHeader(value = "X-Actor-Id", required = false) UUID operadorId,
                      @RequestHeader(value = "X-Actor-Cpf", defaultValue = "") String cpf,
                      @RequestHeader(value = "X-Actor-Name", defaultValue = "Portal V2") String nome) {
        service.registrarSaida(registroId, operadorId, cpf, nome);
    }
}