package com.br.entrada.saida.pessoas.service;

import com.br.entrada.saida.pessoas.exception.RegraNegocioException;
import com.br.entrada.saida.pessoas.model.FotoCadastro;
import com.br.entrada.saida.pessoas.model.TipoFotoCadastro;
import com.br.entrada.saida.pessoas.repository.FotoCadastroRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FotoCadastroServiceTests {

    @Mock
    private FotoCadastroRepository fotoCadastroRepository;

    private FotoCadastroService fotoCadastroService;

    @BeforeEach
    void setUp() {
        fotoCadastroService = new FotoCadastroService(fotoCadastroRepository);
    }

    @Test
    void salvaJpegComNomeBaseadoNoCpf() throws IOException {
        byte[] conteudo = criarJpeg();
        MockMultipartFile arquivo = new MockMultipartFile("foto", "captura.jpeg", "image/jpeg", conteudo);
        when(fotoCadastroRepository.findByTipoAndCpf(TipoFotoCadastro.PESSOA, "12345678901"))
                .thenReturn(Optional.empty());

        fotoCadastroService.atualizarFoto(TipoFotoCadastro.PESSOA, null, "123.456.789-01", arquivo);

        ArgumentCaptor<FotoCadastro> fotoSalva = ArgumentCaptor.forClass(FotoCadastro.class);
        verify(fotoCadastroRepository).save(fotoSalva.capture());
        assertThat(fotoSalva.getValue().getCpf()).isEqualTo("12345678901");
        assertThat(fotoSalva.getValue().getNomeArquivo()).isEqualTo("12345678901.jpeg");
        assertThat(fotoSalva.getValue().getConteudo()).isEqualTo(conteudo);
    }

    @Test
    void convertePngParaJpegAoSalvar() throws IOException {
        MockMultipartFile arquivo = new MockMultipartFile("foto", "imagem.png", "image/png", criarPng());
        when(fotoCadastroRepository.findByTipoAndCpf(TipoFotoCadastro.PACIENTE, "12345678901"))
                .thenReturn(Optional.empty());

        fotoCadastroService.atualizarFoto(TipoFotoCadastro.PACIENTE, null, "12345678901", arquivo);

        ArgumentCaptor<FotoCadastro> fotoSalva = ArgumentCaptor.forClass(FotoCadastro.class);
        verify(fotoCadastroRepository).save(fotoSalva.capture());
        assertThat(fotoSalva.getValue().getContentType()).isEqualTo("image/jpeg");
        assertThat(fotoSalva.getValue().getNomeArquivo()).isEqualTo("12345678901.jpeg");
        assertThat(fotoSalva.getValue().getConteudo()).startsWith((byte) 0xFF, (byte) 0xD8);
    }

    @Test
    void rejeitaArquivoQueNaoSejaUmaImagemSuportada() {
        MockMultipartFile arquivo = new MockMultipartFile("foto", "imagem.png", "image/png", new byte[]{1, 2, 3, 4});

        assertThatThrownBy(() -> fotoCadastroService.atualizarFoto(
                TipoFotoCadastro.PACIENTE, null, "12345678901", arquivo))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessageContaining("JPEG ou PNG");
        verify(fotoCadastroRepository, never()).save(any(FotoCadastro.class));
    }

    @Test
    void naoAlteraFotoQuandoArquivoOpcionalNaoFoiEnviado() {
        fotoCadastroService.atualizarFoto(TipoFotoCadastro.ACOMPANHANTE, "12345678901", "12345678901", null);

        verify(fotoCadastroRepository, never()).findByTipoAndCpf(any(), any());
        verify(fotoCadastroRepository, never()).save(any(FotoCadastro.class));
    }

    private byte[] criarJpeg() throws IOException {
        BufferedImage imagem = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(imagem, "jpeg", saida);
        return saida.toByteArray();
    }

    private byte[] criarPng() throws IOException {
        BufferedImage imagem = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(imagem, "png", saida);
        return saida.toByteArray();
    }
}