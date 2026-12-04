package com.br.entrada.saida.pessoas.v2.identity.service;

import com.br.entrada.saida.pessoas.v2.contracts.ActorContext;
import com.br.entrada.saida.pessoas.v2.contracts.LoginRequest;
import com.br.entrada.saida.pessoas.v2.contracts.LoginResult;
import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioDto;
import com.br.entrada.saida.pessoas.v2.contracts.UsuarioRequest;
import com.br.entrada.saida.pessoas.v2.identity.model.Usuario;
import com.br.entrada.saida.pessoas.v2.identity.repository.UsuarioRepository;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class IdentityService {
    private static final Set<String> PERFIS = Set.of("ROLE_USER", "ROLE_SISTEMA", "ROLE_GERAL");
    private static final Set<String> UNIDADES = Set.of("HC1", "HC2", "HC3", "HC4", "COAD", "MP", "CPQ", "DIPAT");
    private final UsuarioRepository usuarios;
    private final TotpService totp;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Transactional(readOnly = true)
    public boolean precisaConfiguracaoInicial() {
        return usuarios.count() == 0;
    }

    @Transactional
    public UsuarioDto configurarPrimeiroAdministrador(String nome, String cpfBruto, String senha, Set<String> unidades) {
        if (usuarios.count() != 0) throw new IllegalStateException("A configuração inicial já foi concluída.");
        validarCpfSenha(cpfBruto, senha);
        Usuario admin = new Usuario();
        admin.setNomeCompleto(nome.trim());
        admin.setCpf(limparCpf(cpfBruto));
        admin.setSenha(passwordEncoder.encode(senha));
        admin.setPerfil("ROLE_GERAL");
        admin.setUnidades(validarUnidades(unidades));
        return dto(usuarios.save(admin));
    }

    @Transactional(readOnly = true)
    public LoginResult autenticar(LoginRequest request) {
        Usuario usuario = usuarios.findByCpf(limparCpf(request.cpf())).orElse(null);
        if (usuario == null || !passwordEncoder.matches(request.senha(), usuario.getSenha())) {
            throw new AuthenticationFailedException("CPF ou senha inválidos.");
        }
        if (usuario.isMfaAtivo() && !totp.validar(usuario.getSecret2fa(), request.codigoMfa())) {
            throw new MfaInvalidoException("Código de autenticação inválido.");
        }
        return new LoginResult(true, false,
                new ActorContext(usuario.getId(), usuario.getCpf(), usuario.getNomeCompleto(), usuario.getPerfil(),
                        nomesUnidades(usuario.getUnidades())),
                null);
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto> listarUsuarios() {
        return usuarios.findAll().stream().map(this::dto).toList();
    }

    @Transactional
    public UsuarioDto criarUsuario(UsuarioRequest request) {
        String cpf = limparCpf(request.cpf());
        validarCpfSenha(cpf, request.senha());
        if (usuarios.existsByCpf(cpf)) throw new IllegalArgumentException("Já existe usuário cadastrado com este CPF.");
        Usuario usuario = new Usuario();
        usuario.setNomeCompleto(request.nomeCompleto().trim());
        usuario.setCpf(cpf);
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario.setPerfil(validarPerfil(request.perfil()));
        usuario.setUnidades(validarUnidades(request.unidades()));
        return dto(usuarios.save(usuario));
    }

    @Transactional
    public UsuarioDto editarUsuario(UUID id, UsuarioRequest request) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        String cpf = limparCpf(request.cpf());
        if (cpf.length() != 11) throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        if (usuarios.existsByCpf(cpf) && !usuario.getCpf().equals(cpf)) throw new IllegalArgumentException("Já existe usuário cadastrado com este CPF.");
        usuario.setNomeCompleto(request.nomeCompleto().trim());
        usuario.setCpf(cpf);
        usuario.setPerfil(validarPerfil(request.perfil()));
        usuario.setUnidades(validarUnidades(request.unidades()));
        if (request.senha() != null && !request.senha().isBlank()) {
            if (request.senha().length() < 12) throw new IllegalArgumentException("A senha deve ter pelo menos 12 caracteres.");
            usuario.setSenha(passwordEncoder.encode(request.senha()));
        }
        return dto(usuario);
    }

    @Transactional
    public String iniciarConfiguracaoMfa(UUID id) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        String secret = totp.gerarSegredo();
        usuario.setSecret2fa(secret);
        usuario.setMfaAtivo(false);
        return secret;
    }

    @Transactional
    public void confirmarMfa(UUID id, String codigo) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        if (!totp.validar(usuario.getSecret2fa(), codigo)) throw new IllegalArgumentException("Código MFA inválido.");
        usuario.setMfaAtivo(true);
    }

    @Transactional
    public void desativarMfa(UUID id, String codigo) {
        Usuario usuario = usuarios.findById(id).orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
        if (usuario.isMfaAtivo() && !totp.validar(usuario.getSecret2fa(), codigo)) throw new IllegalArgumentException("Código MFA inválido.");
        usuario.setMfaAtivo(false);
        usuario.setSecret2fa(null);
    }

    private UsuarioDto dto(Usuario usuario) {
        return new UsuarioDto(usuario.getId(), usuario.getNomeCompleto(), usuario.getCpf(), usuario.getPerfil(),
                nomesUnidades(usuario.getUnidades()), usuario.isMfaAtivo());
    }

    private void validarCpfSenha(String cpf, String senha) {
        if (limparCpf(cpf).length() != 11) throw new IllegalArgumentException("Informe um CPF com 11 dígitos.");
        if (senha == null || senha.length() < 12 || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("A senha deve ter pelo menos 12 caracteres e no máximo 72 bytes UTF-8.");
        }
    }

    private String validarPerfil(String perfil) {
        String valor = perfil == null ? "" : perfil.trim().toUpperCase();
        if (!PERFIS.contains(valor)) throw new IllegalArgumentException("Perfil de usuário inválido.");
        return valor;
    }

    private Set<Unidade> validarUnidades(Set<String> unidades) {
        Set<String> resultado = unidades == null ? Set.of() : unidades.stream().map(String::toUpperCase).collect(Collectors.toSet());
        if (!UNIDADES.containsAll(resultado)) throw new IllegalArgumentException("Uma ou mais unidades são inválidas.");
        return resultado.stream().map(Unidade::from).collect(Collectors.toSet());
    }

    private Set<String> nomesUnidades(Set<Unidade> unidades) {
        return unidades == null ? Set.of() : unidades.stream().map(Enum::name).collect(Collectors.toSet());
    }

    private String limparCpf(String cpf) { return cpf == null ? "" : cpf.replaceAll("\\D", ""); }

    public static class MfaInvalidoException extends RuntimeException {
        public MfaInvalidoException(String message) { super(message); }
    }

    public static class AuthenticationFailedException extends RuntimeException {
        public AuthenticationFailedException(String message) { super(message); }
    }
}