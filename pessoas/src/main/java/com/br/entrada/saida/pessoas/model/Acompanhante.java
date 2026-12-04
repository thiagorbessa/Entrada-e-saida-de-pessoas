package com.br.entrada.saida.pessoas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "acompanhantes", indexes = {
        @Index(name = "idx_acomp_cpf", columnList = "cpf"),
        @Index(name = "idx_acomp_unidade", columnList = "unidade"),
        @Index(name = "idx_acomp_paciente_id", columnList = "paciente_id"),
        @Index(name = "idx_acomp_hora_entrada", columnList = "hora_entrada"),
        @Index(name = "idx_acomp_hora_saida", columnList = "hora_saida"),
        @Index(name = "idx_acomp_paciente_hora_saida", columnList = "paciente_id, hora_saida"),
        @Index(name = "idx_acomp_paciente_ativo", columnList = "paciente_id, ativo")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "id")
public class Acompanhante {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Version
    @Column(nullable = false, columnDefinition = "BIGINT NOT NULL DEFAULT 0")
    private long version;

    @NotBlank(message = "O nome é obrigatório")
    @Column(nullable = false)
    private String nome;

    @NotBlank(message = "O CPF é obrigatório")
    @Column(length = 11, nullable = false)
    @Size(min = 11, max = 11, message = "CPF deve ter 11 dígitos")
    private String cpf;

    private String telefone;

    @NotNull(message = "A unidade é obrigatória")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Unidade unidade;

    @NotBlank(message = "O andar é obrigatório")
    @Column(nullable = false)
    private String andar;

    @NotBlank(message = "O leito é obrigatório")
    @Column(nullable = false)
    private String leito;

    // Vínculo obrigatório com o paciente internado
    @NotNull(message = "O paciente vinculado é obrigatório")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private PacienteInternado paciente;

    @Column(nullable = false)
    private LocalDateTime horaEntrada;

    private LocalDateTime horaSaida;

    @Column(name = "ativo", nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT TRUE")
    private Boolean ativo = true;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_entrada_id")
    private Usuario usuarioEntrada;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_saida_id")
    private Usuario usuarioSaida;

    @Column(name = "usuario_entrada_cpf")
    private String usuarioEntradaCpf;

    @Column(name = "usuario_entrada_nome")
    private String usuarioEntradaNome;

    @Column(name = "usuario_saida_cpf")
    private String usuarioSaidaCpf;

    @Column(name = "usuario_saida_nome")
    private String usuarioSaidaNome;

    @Transient
    public boolean isPresente() {
        return horaEntrada != null && horaSaida == null;
    }

    @Transient
    public String getOperadorEntradaNome() {
        if (usuarioEntrada != null && usuarioEntrada.getNomeCompleto() != null) {
            return usuarioEntrada.getNomeCompleto();
        }
        if (usuarioEntradaNome != null && !usuarioEntradaNome.isBlank()) {
            return usuarioEntradaCpf != null && !usuarioEntradaCpf.isBlank()
                    ? usuarioEntradaNome + " (CPF: " + usuarioEntradaCpf + ")"
                    : usuarioEntradaNome;
        }
        return "-";
    }

    @Transient
    public String getOperadorSaidaNome() {
        if (usuarioSaida != null && usuarioSaida.getNomeCompleto() != null) {
            return usuarioSaida.getNomeCompleto();
        }
        if (usuarioSaidaNome != null && !usuarioSaidaNome.isBlank()) {
            return usuarioSaidaCpf != null && !usuarioSaidaCpf.isBlank()
                    ? usuarioSaidaNome + " (CPF: " + usuarioSaidaCpf + ")"
                    : usuarioSaidaNome;
        }
        return "-";
    }
}