package com.br.entrada.saida.pessoas.v2.people.model;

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
@Table(name = "registros", indexes = {
        @Index(name = "idx_v2_reg_pessoa_entrada", columnList = "pessoa_id, hora_entrada"),
        @Index(name = "idx_v2_reg_pessoa_saida", columnList = "pessoa_id, hora_saida")
})
@Getter
@Setter
@NoArgsConstructor
public class MovimentoPessoa {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Version
    private long version;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pessoa_id", nullable = false)
    private Pessoa pessoa;

    @Column(nullable = false)
    private LocalDateTime horaEntrada;

    private LocalDateTime horaSaida;

    @Enumerated(EnumType.STRING)
    private Unidade unidade;
    private String setor;
    private String andar;
    private String paciente;
    private String usuarioEntradaCpf;
    private String usuarioEntradaNome;
    private String usuarioSaidaCpf;
    private String usuarioSaidaNome;

    @Column(name = "usuario_entrada_id")
    private UUID usuarioEntradaId;

    @Column(name = "usuario_saida_id")
    private UUID usuarioSaidaId;
}