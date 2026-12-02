package com.br.entrada.saida.pessoas.service;

import com.br.entrada.saida.pessoas.exception.RegraNegocioException;
import com.br.entrada.saida.pessoas.model.FotoCadastro;
import com.br.entrada.saida.pessoas.model.TipoFotoCadastro;
import com.br.entrada.saida.pessoas.repository.FotoCadastroRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class FotoCadastroService {

    private static final long TAMANHO_MAXIMO = 5 * 1024 * 1024;
    private static final int DIMENSAO_MAXIMA = 6000;
    private static final long PIXELS_MAXIMOS = 16_000_000;

    private final FotoCadastroRepository fotoCadastroRepository;

    @Transactional
    public void atualizarFoto(TipoFotoCadastro tipo, String cpfAnterior, String cpfAtual, MultipartFile arquivo) {
        String cpfNovo = normalizarCpf(cpfAtual);
        String cpfAntigo = normalizarCpf(cpfAnterior);
        boolean arquivoEnviado = arquivo != null && !arquivo.isEmpty();

        if (arquivoEnviado) {
            if (cpfNovo == null || cpfNovo.length() != 11) {
                throw new RegraNegocioException("CPF inválido", "Informe um CPF válido antes de adicionar uma foto.");
            }
            salvarFoto(tipo, cpfNovo, arquivo);
            return;
        }

        if (cpfAntigo != null && cpfNovo != null && !cpfAntigo.equals(cpfNovo)) {
            fotoCadastroRepository.findByTipoAndCpf(tipo, cpfAntigo).ifPresent(fotoAntiga ->
                    fotoCadastroRepository.findByTipoAndCpf(tipo, cpfNovo).orElseGet(() -> {
                        FotoCadastro fotoAtualizada = new FotoCadastro();
                        fotoAtualizada.setTipo(tipo);
                        fotoAtualizada.setCpf(cpfNovo);
                        fotoAtualizada.setNomeArquivo(cpfNovo + ".jpeg");
                        fotoAtualizada.setContentType(fotoAntiga.getContentType());
                        fotoAtualizada.setConteudo(fotoAntiga.getConteudo());
                        return fotoCadastroRepository.save(fotoAtualizada);
                    }));
        }
    }

    private void salvarFoto(TipoFotoCadastro tipo, String cpf, MultipartFile arquivo) {
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new RegraNegocioException("Foto muito grande", "A foto deve ter no máximo 5 MB.");
        }
        byte[] conteudo;
        try {
            conteudo = converterParaJpeg(arquivo.getBytes());
        } catch (IOException e) {
            throw new RegraNegocioException("Foto inválida", "Não foi possível ler a foto enviada. Selecione uma imagem JPEG ou PNG válida.");
        }

        FotoCadastro foto = fotoCadastroRepository.findByTipoAndCpf(tipo, cpf).orElseGet(FotoCadastro::new);
        foto.setTipo(tipo);
        foto.setCpf(cpf);
        foto.setNomeArquivo(cpf + ".jpeg");
        foto.setContentType("image/jpeg");
        foto.setConteudo(conteudo);
        fotoCadastroRepository.save(foto);
    }

    private byte[] converterParaJpeg(byte[] conteudo) throws IOException {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(conteudo))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(entrada);
            if (!leitores.hasNext()) {
                throw new RegraNegocioException("Foto inválida", "O arquivo enviado não é uma imagem JPEG ou PNG válida.");
            }

            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(entrada, true, true);
                String formato = leitor.getFormatName();
                if (!"JPEG".equalsIgnoreCase(formato) && !"PNG".equalsIgnoreCase(formato)) {
                    throw new RegraNegocioException("Formato de foto inválido", "Envie uma imagem no formato JPEG ou PNG.");
                }
                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);
                if (largura <= 0 || altura <= 0 || largura > DIMENSAO_MAXIMA || altura > DIMENSAO_MAXIMA
                        || (long) largura * altura > PIXELS_MAXIMOS) {
                    throw new RegraNegocioException("Foto inválida", "A imagem excede as dimensões permitidas ou está danificada.");
                }
                BufferedImage imagem = leitor.read(0);
                if (imagem == null) {
                    throw new RegraNegocioException("Foto inválida", "O arquivo enviado contém uma imagem danificada.");
                }
                if ("JPEG".equalsIgnoreCase(formato)) {
                    return conteudo;
                }

                BufferedImage imagemRgb = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
                Graphics2D grafico = imagemRgb.createGraphics();
                try {
                    grafico.drawImage(imagem, 0, 0, java.awt.Color.WHITE, null);
                } finally {
                    grafico.dispose();
                }
                try (ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
                    if (!ImageIO.write(imagemRgb, "JPEG", saida)) {
                        throw new RegraNegocioException("Foto inválida", "Não foi possível converter a imagem para JPEG.");
                    }
                    byte[] jpeg = saida.toByteArray();
                    if (jpeg.length > TAMANHO_MAXIMO) {
                        throw new RegraNegocioException("Foto muito grande", "A foto convertida deve ter no máximo 5 MB. Selecione uma imagem menor.");
                    }
                    return jpeg;
                }
            } finally {
                leitor.dispose();
            }
        }
    }

    @Transactional(readOnly = true)
    public Optional<FotoArquivo> buscarFoto(TipoFotoCadastro tipo, String cpf) {
        String cpfLimpo = normalizarCpf(cpf);
        if (cpfLimpo == null || cpfLimpo.length() != 11) {
            return Optional.empty();
        }
        return fotoCadastroRepository.findByTipoAndCpf(tipo, cpfLimpo)
                .map(foto -> new FotoArquivo(foto.getNomeArquivo(), foto.getConteudo()));
    }

    public static String normalizarCpf(String cpf) {
        return cpf == null ? null : cpf.replaceAll("\\D", "");
    }

    public record FotoArquivo(String nomeArquivo, byte[] conteudo) {}
}