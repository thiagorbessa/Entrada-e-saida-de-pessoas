package com.br.entrada.saida.pessoas.v2.portal;

import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteDto;
import com.br.entrada.saida.pessoas.v2.contracts.AcompanhanteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.AuditEvent;
import com.br.entrada.saida.pessoas.v2.contracts.LoginRequest;
import com.br.entrada.saida.pessoas.v2.contracts.LoginResult;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteDto;
import com.br.entrada.saida.pessoas.v2.contracts.PacienteRequest;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaDto;
import com.br.entrada.saida.pessoas.v2.contracts.PessoaRequest;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioDto;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

@Component
public class PortalApiClient {
    private static final ParameterizedTypeReference<List<PessoaDto>> PESSOAS = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<PacienteDto>> PACIENTES = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<AcompanhanteDto>> ACOMPANHANTES = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<UsuarioDto>> USUARIOS = new ParameterizedTypeReference<>() { };

    private final RestClient identity;
    private final RestClient people;
    private final RestClient hospitalization;
    private final RestClient audit;
    private final RestClient photos;

    public PortalApiClient(
            @Value("${services.identity-url:http://identity-service:8080}") String identityUrl,
            @Value("${services.people-url:http://people-service:8080}") String peopleUrl,
            @Value("${services.hospitalization-url:http://hospitalization-service:8080}") String hospitalizationUrl,
            @Value("${services.audit-url:http://audit-service:8080}") String auditUrl,
            @Value("${services.photos-url:http://photo-service:8080}") String photosUrl,
            @Value("${services.internal-api-token:local-dev-internal-token-change-before-sharing-2026}") String internalToken) {
        identity = internalClient(identityUrl, internalToken);
        people = internalClient(peopleUrl, internalToken);
        hospitalization = internalClient(hospitalizationUrl, internalToken);
        audit = internalClient(auditUrl, internalToken);
        photos = internalClient(photosUrl, internalToken);
    }

    private RestClient internalClient(String baseUrl, String token) {
        return RestClient.builder().baseUrl(baseUrl).defaultHeader("X-Internal-Token", token).build();
    }

    public boolean bootstrapNecessario() {
        return Boolean.TRUE.equals(identity.get().uri("/api/identity/bootstrap-status").retrieve().body(Boolean.class));
    }

    public UsuarioDto bootstrap(Object request) {
        return identity.post().uri("/api/identity/bootstrap").contentType(MediaType.APPLICATION_JSON)
                .body(request).retrieve().body(UsuarioDto.class);
    }

    public LoginResult login(LoginRequest request) {
        return identity.post().uri("/api/identity/login").contentType(MediaType.APPLICATION_JSON)
                .body(request).retrieve().body(LoginResult.class);
    }

    public List<PessoaDto> pessoas(String termo) {
        return people.get().uri(builder -> builder.path("/api/pessoas").queryParamIfPresent("termo", java.util.Optional.ofNullable(termo)).build())
                .retrieve().body(PESSOAS);
    }

    public PessoaDto salvarPessoa(UUID id, PessoaRequest request, UUID actorId, String actorCpf, String actorName) {
        var call = id == null ? people.post().uri("/api/pessoas") : people.put().uri("/api/pessoas/{id}", id);
        return call.header("X-Actor-Id", actorId.toString()).header("X-Actor-Cpf", actorCpf)
                .header("X-Actor-Name", actorName).contentType(MediaType.APPLICATION_JSON)
                .body(request).retrieve().body(PessoaDto.class);
    }

    public List<PessoaDto> historicoPessoa(UUID id) {
        return people.get().uri("/api/pessoas/{id}/historico", id).retrieve().body(PESSOAS);
    }

    public void entradaPessoa(UUID id, UUID actorId, String cpf, String nome) {
        people.post().uri("/api/pessoas/{id}/entrada", id).header("X-Actor-Id", actorId.toString())
                .header("X-Actor-Cpf", cpf)
                .header("X-Actor-Name", nome).retrieve().toBodilessEntity();
    }

    public void saidaPessoa(UUID movimentoId, UUID actorId, String cpf, String nome) {
        people.post().uri("/api/pessoas/registros/{id}/saida", movimentoId).header("X-Actor-Id", actorId.toString())
                .header("X-Actor-Cpf", cpf)
                .header("X-Actor-Name", nome).retrieve().toBodilessEntity();
    }

    public void excluirPessoa(UUID id) {
        people.delete().uri("/api/pessoas/{id}", id).retrieve().toBodilessEntity();
    }

    public List<PacienteDto> pacientes(String termo) {
        return hospitalization.get().uri(builder -> builder.path("/api/pacientes-internados")
                        .queryParamIfPresent("termo", java.util.Optional.ofNullable(termo)).build())
                .retrieve().body(PACIENTES);
    }

    public PacienteDto salvarPaciente(UUID id, PacienteRequest request, UUID actorId) {
        var call = id == null ? hospitalization.post().uri("/api/pacientes-internados")
                : hospitalization.put().uri("/api/pacientes-internados/{id}", id);
        if (actorId != null) call.header("X-Actor-Id", actorId.toString());
        return call.contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(PacienteDto.class);
    }

    public void saidaPaciente(UUID id, String status, UUID actorId) {
        hospitalization.post().uri(builder -> builder.path("/api/pacientes-internados/{id}/saida")
                        .queryParam("status", status).build(id)).header("X-Actor-Id", actorId.toString())
                .retrieve().toBodilessEntity();
    }

    public List<AcompanhanteDto> acompanhantes() {
        return hospitalization.get().uri("/api/acompanhantes").retrieve().body(ACOMPANHANTES);
    }

    public AcompanhanteDto salvarAcompanhante(UUID id, AcompanhanteRequest request, UUID actorId,
                                               String cpfOperador, String nomeOperador) {
        var call = id == null ? hospitalization.post().uri("/api/acompanhantes")
                : hospitalization.put().uri("/api/acompanhantes/{id}", id);
        return call.header("X-Actor-Id", actorId.toString()).header("X-Actor-Cpf", cpfOperador)
                .header("X-Actor-Name", nomeOperador)
                .contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(AcompanhanteDto.class);
    }

    public void entradaAcompanhante(UUID id, UUID actorId, String cpf, String nome) {
        hospitalization.post().uri("/api/acompanhantes/{id}/entrada", id).header("X-Actor-Id", actorId.toString())
                .header("X-Actor-Cpf", cpf)
                .header("X-Actor-Name", nome).retrieve().toBodilessEntity();
    }

    public void saidaAcompanhante(UUID id, UUID actorId, String cpf, String nome) {
        hospitalization.post().uri("/api/acompanhantes/{id}/saida", id).header("X-Actor-Id", actorId.toString())
                .header("X-Actor-Cpf", cpf)
                .header("X-Actor-Name", nome).retrieve().toBodilessEntity();
    }

    public void statusAcompanhante(UUID id, boolean ativo) {
        hospitalization.patch().uri(builder -> builder.path("/api/acompanhantes/{id}/status")
                        .queryParam("ativo", ativo).build(id)).retrieve().toBodilessEntity();
    }

    public List<UsuarioDto> usuarios() {
        return identity.get().uri("/api/identity/users").retrieve().body(USUARIOS);
    }

    public UsuarioDto criarUsuario(UsuarioRequest request) {
        return identity.post().uri("/api/identity/users").contentType(MediaType.APPLICATION_JSON)
                .body(request).retrieve().body(UsuarioDto.class);
    }

    public void registrarAuditoria(AuditEvent event) {
        audit.post().uri("/api/auditoria").contentType(MediaType.APPLICATION_JSON).body(event)
                .retrieve().toBodilessEntity();
    }

    public List<AuditEvent> auditoria() {
        return audit.get().uri("/api/auditoria").retrieve()
                .body(new ParameterizedTypeReference<>() { });
    }

    public String configurarMfa(UUID id) {
        return identity.post().uri("/api/identity/users/{id}/mfa/setup", id).retrieve()
                .body(new ParameterizedTypeReference<java.util.Map<String, String>>() { }).get("segredo");
    }

    public void confirmarMfa(UUID id, String codigo) {
        identity.post().uri("/api/identity/users/{id}/mfa/confirm", id).contentType(MediaType.APPLICATION_JSON)
                .body(java.util.Map.of("codigo", codigo)).retrieve().toBodilessEntity();
    }

    public void desativarMfa(UUID id, String codigo) {
        identity.post().uri("/api/identity/users/{id}/mfa/disable", id).contentType(MediaType.APPLICATION_JSON)
                .body(java.util.Map.of("codigo", codigo)).retrieve().toBodilessEntity();
    }

    public void salvarFoto(String tipo, String cpf, MultipartFile file) throws java.io.IOException {
        ByteArrayResource resource = new ByteArrayResource(file.getBytes()) {
            @Override
            public String getFilename() { return file.getOriginalFilename() == null ? "foto" : file.getOriginalFilename(); }
        };
        LinkedMultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("arquivo", new HttpEntity<>(resource));
        photos.post().uri("/api/fotos/{tipo}/{cpf}", tipo, cpf).contentType(MediaType.MULTIPART_FORM_DATA)
                .body(parts).retrieve().toBodilessEntity();
    }

    public byte[] foto(String tipo, String cpf) {
        return photos.get().uri("/api/fotos/{tipo}/{cpf}.jpeg", tipo, cpf).retrieve().body(byte[].class);
    }
}