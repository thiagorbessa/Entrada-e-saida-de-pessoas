package com.br.entrada.saida.pessoas.v2.identity.service;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

@Service
public class TotpService {
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private final SecureRandom random = new SecureRandom();

    public String gerarSegredo() {
        byte[] bytes = new byte[20];
        random.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    public boolean validar(String segredo, String codigo) {
        if (segredo == null || codigo == null || !codigo.matches("\\d{6}")) return false;
        long janelaAtual = Instant.now().getEpochSecond() / 30;
        for (long janela = janelaAtual - 1; janela <= janelaAtual + 1; janela++) {
            if (codigo.equals(codigo(segredo, janela))) return true;
        }
        return false;
    }

    private String codigo(String segredo, long janela) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(decodificarBase32(segredo), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(janela).array());
            int offset = hash[hash.length - 1] & 0x0f;
            int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
                    | ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
            return String.format("%06d", binary % 1_000_000);
        } catch (Exception exception) {
            throw new IllegalStateException("Não foi possível validar o código MFA.", exception);
        }
    }

    private byte[] decodificarBase32(String texto) {
        String valor = texto.replace("=", "").toUpperCase();
        byte[] saida = new byte[valor.length() * 5 / 8];
        int buffer = 0;
        int bits = 0;
        int indice = 0;
        for (char caractere : valor.toCharArray()) {
            int posicao = BASE32.indexOf(caractere);
            if (posicao < 0) throw new IllegalArgumentException("Segredo MFA inválido.");
            buffer = (buffer << 5) | posicao;
            bits += 5;
            if (bits >= 8) {
                saida[indice++] = (byte) (buffer >> (bits - 8));
                bits -= 8;
            }
        }
        return saida;
    }

    private String codificarBase32(byte[] bytes) {
        StringBuilder resultado = new StringBuilder();
        int buffer = 0;
        int bits = 0;
        for (byte valor : bytes) {
            buffer = (buffer << 8) | (valor & 0xff);
            bits += 8;
            while (bits >= 5) {
                resultado.append(BASE32.charAt((buffer >> (bits - 5)) & 0x1f));
                bits -= 5;
            }
        }
        if (bits > 0) resultado.append(BASE32.charAt((buffer << (5 - bits)) & 0x1f));
        return resultado.toString();
    }
}