package com.br.entrada.saida.pessoas.v2.photo.api;

import com.br.entrada.saida.pessoas.v2.photo.service.PhotoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/fotos")
@RequiredArgsConstructor
public class PhotoApiController {
    private final PhotoService service;

    @PostMapping(value = "/{tipo}/{cpf}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> salvar(@PathVariable String tipo, @PathVariable String cpf,
                                       @RequestPart("arquivo") MultipartFile arquivo) {
        service.salvar(tipo, cpf, arquivo);
        return ResponseEntity.noContent().build();
    }

    @org.springframework.web.bind.annotation.GetMapping("/{tipo}/{cpf}.jpeg")
    public ResponseEntity<byte[]> obter(@PathVariable String tipo, @PathVariable String cpf) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noStore()).body(service.obter(tipo, cpf));
    }

    @DeleteMapping("/{tipo}/{cpf}")
    public ResponseEntity<Void> excluir(@PathVariable String tipo, @PathVariable String cpf) {
        service.excluir(tipo, cpf);
        return ResponseEntity.noContent().build();
    }
}