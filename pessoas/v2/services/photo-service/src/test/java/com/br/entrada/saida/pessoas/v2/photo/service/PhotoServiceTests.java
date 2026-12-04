package com.br.entrada.saida.pessoas.v2.photo.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.br.entrada.saida.pessoas.v2.photo.model.Photo;
import com.br.entrada.saida.pessoas.v2.photo.repository.PhotoRepository;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Optional;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class PhotoServiceTests {
    @Mock private PhotoRepository photos;
    @InjectMocks private PhotoService service;

    private byte[] png;

    @BeforeEach
    void criarImagemPng() throws Exception {
        BufferedImage image = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        png = output.toByteArray();
    }

    @Test
    void convertePngEmJpegEArmazenaPeloCpf() throws Exception {
        when(photos.findByCpfAndType("12345678901", com.br.entrada.saida.pessoas.v2.photo.model.PhotoType.PESSOA))
                .thenReturn(Optional.empty());
        MockMultipartFile file = new MockMultipartFile("arquivo", "foto.png", "image/png", png);

        service.salvar("PESSOA", "123.456.789-01", file);

        ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
        verify(photos).save(photoCaptor.capture());
        Photo saved = photoCaptor.getValue();
        assertArrayEquals(new byte[]{(byte) 0xff, (byte) 0xd8}, new byte[]{saved.getContent()[0], saved.getContent()[1]});
        assertNotNull(ImageIO.read(new java.io.ByteArrayInputStream(saved.getContent())));
        org.junit.jupiter.api.Assertions.assertEquals("12345678901", saved.getCpf());
        org.junit.jupiter.api.Assertions.assertEquals("12345678901.jpeg", saved.getFileName());
        org.junit.jupiter.api.Assertions.assertEquals(com.br.entrada.saida.pessoas.v2.photo.model.PhotoType.PESSOA, saved.getType());
    }

    @Test
    void rejeitaArquivoMaiorQueCincoMegabytesAntesDeAcessarRepositorio() {
        MockMultipartFile file = new MockMultipartFile("arquivo", "grande.png", "image/png", new byte[5 * 1024 * 1024 + 1]);

        assertThrows(IllegalArgumentException.class, () -> service.salvar("PESSOA", "12345678901", file));
        verifyNoInteractions(photos);
    }
}