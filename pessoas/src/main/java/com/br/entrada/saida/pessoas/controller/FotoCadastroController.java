package com.br.entrada.saida.pessoas.controller;

import com.br.entrada.saida.pessoas.configuration.UsuarioLogadoContexto;
import com.br.entrada.saida.pessoas.model.TipoFotoCadastro;
import com.br.entrada.saida.pessoas.model.Unidade;
import com.br.entrada.saida.pessoas.model.Usuario;
import com.br.entrada.saida.pessoas.repository.AcompanhanteRepository;
import com.br.entrada.saida.pessoas.repository.PacienteInternadoRepository;
import com.br.entrada.saida.pessoas.repository.PessoaRepository;
import com.br.entrada.saida.pessoas.service.FotoCadastroService;
import com.br.entrada.saida.pessoas.service.PessoaService;
import com.br.entrada.saida.pessoas.service.InternacaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class FotoCadastroController {

    private final FotoCadastroService fotoCadastroService;
    private final PessoaRepository pessoaRepository;
    private final PacienteInternadoRepository pacienteRepository;
    private final AcompanhanteRepository acompanhanteRepository;
    private final PessoaService pessoaService;
    private final InternacaoService internacaoService;
    private final UsuarioLogadoContexto usuarioLogadoContexto;

    @GetMapping("/fotos/{tipo}/{cpf}")
    @ResponseBody
    public ResponseEntity<byte[]> buscarFoto(@PathVariable TipoFotoCadastro tipo, @PathVariable String cpf) {
        String cpfLimpo = FotoCadastroService.normalizarCpf(cpf);
        Usuario usuario = usuarioLogadoContexto.obterAtual();
        if (cpfLimpo == null || cpfLimpo.length() != 11 || !temAcessoAoCadastro(tipo, cpfLimpo, usuario)) {
            return ResponseEntity.notFound().build();
        }

        Optional<FotoCadastroService.FotoArquivo> foto = fotoCadastroService.buscarFoto(tipo, cpfLimpo);
        if (foto.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        FotoCadastroService.FotoArquivo arquivo = foto.get();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.inline()
                                .filename(arquivo.nomeArquivo(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noCache())
                .body(arquivo.conteudo());
    }

    private boolean temAcessoAoCadastro(TipoFotoCadastro tipo, String cpf, Usuario usuario) {
        if (usuario == null) {
            return false;
        }

        return switch (tipo) {
            case PESSOA -> pessoaRepository.findByCpf(cpf)
                    .map(pessoa -> temAcesso(pessoa.getUnidade(), usuario, pessoaService.isAdmin(usuario)))
                    .orElse(false);
            case PACIENTE -> pacienteRepository.findByCpf(cpf)
                    .map(paciente -> temAcesso(paciente.getUnidade(), usuario, internacaoService.isAdmin(usuario)))
                    .orElse(false);
            case ACOMPANHANTE -> acompanhanteRepository.findAllByCpf(cpf).stream()
                    .anyMatch(acompanhante -> temAcesso(acompanhante.getUnidade(), usuario, internacaoService.isAdmin(usuario)));
        };
    }

    private boolean temAcesso(Unidade unidade, Usuario usuario, boolean administrador) {
        return administrador || (usuario.getUnidades() != null && usuario.getUnidades().contains(unidade));
    }
}