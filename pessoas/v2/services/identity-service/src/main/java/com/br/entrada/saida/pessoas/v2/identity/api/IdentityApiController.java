package com.br.entrada.saida.pessoas.v2.identity.api;

import com.br.entrada.saida.pessoas.v2.contracts.LoginRequest;
import com.br.entrada.saida.pessoas.v2.contracts.LoginResult;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioDto;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioRequest;
import com.br.entrada.saida.pessoas.v2.identity.service.IdentityService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/identity")
@RequiredArgsConstructor
@Validated
public class IdentityApiController {
    private final IdentityService service;

    @GetMapping("/bootstrap-status")
    public boolean bootstrapStatus() { return service.precisaConfiguracaoInicial(); }

    @PostMapping("/bootstrap")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto bootstrap(@Valid @RequestBody BootstrapRequest request) {
        return service.configurarPrimeiroAdministrador(request.nomeCompleto(), request.cpf(), request.senha(), request.unidades());
    }

    @PostMapping("/login")
    public LoginResult login(@Valid @RequestBody LoginRequest request) {
        return service.autenticar(request);
    }

    @GetMapping("/users")
    public List<UsuarioDto> usuarios() { return service.listarUsuarios(); }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto criarUsuario(@Valid @RequestBody UsuarioRequest request) { return service.criarUsuario(request); }

    @PutMapping("/users/{id}")
    public UsuarioDto editarUsuario(@PathVariable UUID id, @Valid @RequestBody UsuarioRequest request) {
        return service.editarUsuario(id, request);
    }

    @PostMapping("/users/{id}/mfa/setup")
    public MfaSecret iniciarMfa(@PathVariable UUID id) { return new MfaSecret(service.iniciarConfiguracaoMfa(id)); }

    @PostMapping("/users/{id}/mfa/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmarMfa(@PathVariable UUID id, @Valid @RequestBody MfaCode request) {
        service.confirmarMfa(id, request.codigo());
    }

    @PostMapping("/users/{id}/mfa/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desativarMfa(@PathVariable UUID id, @Valid @RequestBody MfaCode request) {
        service.desativarMfa(id, request.codigo());
    }

    public record BootstrapRequest(@NotBlank String nomeCompleto, @NotBlank String cpf,
                                  @Size(min = 12, max = 100) String senha, Set<String> unidades) { }
    public record MfaCode(@NotBlank String codigo) { }
    public record MfaSecret(String segredo, String otpauthUri) {
        public MfaSecret(String segredo) {
            this(segredo, "otpauth://totp/Pessoas%20V2?secret=" + segredo + "&issuer=Pessoas%20V2&digits=6&period=30");
        }
    }
}