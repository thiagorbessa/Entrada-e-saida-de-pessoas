package com.br.entrada.saida.pessoas.v2.photo.service;

import com.br.entrada.saida.pessoas.v2.photo.model.Photo;
import com.br.entrada.saida.pessoas.v2.photo.model.PhotoType;
import com.br.entrada.saida.pessoas.v2.photo.repository.PhotoRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.awt.Graphics2D;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class PhotoService {
    private static final long LIMITE_BYTES = 5L * 1024 * 1024;
    private final PhotoRepository photos;

    @Transactional
    public void salvar(String tipo, String cpf, MultipartFile arquivo) {
        PhotoType photoType = tipo(tipo);
        String chave = normalizarCpf(cpf);
        if (chave.length() != 11) throw new IllegalArgumentException("CPF inválido para associar a foto.");
        if (arquivo == null || arquivo.isEmpty() || arquivo.getSize() > LIMITE_BYTES) {
            throw new IllegalArgumentException("Selecione uma imagem de até 5 MB.");
        }
        try (ByteArrayInputStream input = new ByteArrayInputStream(arquivo.getBytes());
             ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) throw new IllegalArgumentException("O arquivo não é uma imagem compatível.");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw new IllegalArgumentException("O arquivo não é uma imagem compatível.");
            ImageReader reader = readers.next();
            BufferedImage image;
            try {
                reader.setInput(imageInput, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > 4096 || height > 4096) {
                    throw new IllegalArgumentException("A imagem excede as dimensões máximas de 4096 × 4096 pixels.");
                }
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
            if (image == null) {
                throw new IllegalArgumentException("O arquivo não é uma imagem compatível ou excede as dimensões permitidas.");
            }
            BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D graphics = rgb.createGraphics();
            try {
                graphics.drawImage(image, 0, 0, null);
            } finally {
                graphics.dispose();
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!ImageIO.write(rgb, "jpeg", output)) throw new IllegalArgumentException("Não foi possível converter a imagem.");
            Photo photo = photos.findByCpfAndType(chave, photoType).orElseGet(Photo::new);
            photo.setType(photoType);
            photo.setCpf(chave);
            photo.setFileName(chave + ".jpeg");
            photo.setContentType("image/jpeg");
            photo.setContent(output.toByteArray());
            photos.save(photo);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Não foi possível ler a imagem enviada.");
        }
    }

    @Transactional(readOnly = true)
    public byte[] obter(String tipo, String cpf) {
        return photos.findByCpfAndType(normalizarCpf(cpf), tipo(tipo))
                .orElseThrow(() -> new IllegalArgumentException("Foto não encontrada.")).getContent();
    }

    @Transactional
    public void excluir(String tipo, String cpf) {
        photos.deleteByCpfAndType(normalizarCpf(cpf), tipo(tipo));
    }

    private PhotoType tipo(String tipo) {
        try {
            return PhotoType.valueOf(tipo == null ? "" : tipo.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Tipo de cadastro inválido para associar a foto.");
        }
    }

    private String normalizarCpf(String cpf) { return cpf == null ? "" : cpf.replaceAll("\\D", ""); }
}