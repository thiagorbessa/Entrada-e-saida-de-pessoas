package com.br.entrada.saida.pessoas.v2.hospitalization.model;

import com.br.entrada.saida.pessoas.v2.contracts.StatusInternacao;
import com.br.entrada.saida.pessoas.v2.contracts.Unidade;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "pacientes_internados", indexes = {
        @Index(name = "idx_v2_pi_cpf", columnList = "cpf"),
        @Index(name = "idx_v2_pi_unidade", columnList = "unidade"),
        @Index(name = "idx_v2_pi_saida", columnList = "hora_saida")
})
@Getter
@Setter
@NoArgsConstructor
public class PacienteInternado {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    private long version;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false, length = 11, unique = true)
    private String cpf;

    private String telefone;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private Unidade unidade;

    @Column(nullable = false)
    private String andar;

    @Column(nullable = false)
    private String leito;

    @Column(length = 255)
    private String observacao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusInternacao status = StatusInternacao.INTERNADO;

    @Column(nullable = false)
    private LocalDateTime horaEntrada;

    private LocalDateTime horaSaida;

    @Column(nullable = false)
    private int limiteSimultaneosAcompanhantes = 1;

    @Column(nullable = false)
    private int limiteTotalAcompanhantes = 5;

    @Column(length = 200)
    private String autorizadoPor;

    @Column(name = "usuario_entrada_id")
    private UUID usuarioEntradaId;

    @Column(name = "usuario_saida_id")
    private UUID usuarioSaidaId;
}