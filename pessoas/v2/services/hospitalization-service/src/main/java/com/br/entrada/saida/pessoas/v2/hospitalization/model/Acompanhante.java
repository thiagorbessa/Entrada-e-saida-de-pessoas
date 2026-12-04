package com.br.entrada.saida.pessoas.v2.hospitalization.model;

import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "acompanhantes", indexes = {
        @Index(name = "idx_v2_acomp_paciente_status", columnList = "paciente_id, ativo"),
        @Index(name = "idx_v2_acomp_paciente_saida", columnList = "paciente_id, hora_saida"),
        @Index(name = "idx_v2_acomp_cpf", columnList = "cpf")
})
@Getter
@Setter
@NoArgsConstructor
public class Acompanhante {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    private long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "paciente_id", nullable = false)
    private PacienteInternado paciente;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, length = 11)
    private String cpf;

    private String telefone;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Unidade unidade;

    @Column(nullable = false)
    private String andar;

    @Column(nullable = false)
    private String leito;

    @Column(nullable = false)
    private Boolean ativo = true;

    @Column(name = "usuario_entrada_cpf")
    private String usuarioEntradaCpf;

    @Column(name = "usuario_entrada_nome")
    private String usuarioEntradaNome;

    @Column(name = "usuario_saida_cpf")
    private String usuarioSaidaCpf;

    @Column(name = "usuario_saida_nome")
    private String usuarioSaidaNome;

    @Column(name = "usuario_entrada_id")
    private UUID usuarioEntradaId;

    @Column(name = "usuario_saida_id")
    private UUID usuarioSaidaId;

    private LocalDateTime horaEntrada;

    private LocalDateTime horaSaida;
}