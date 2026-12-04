package com.br.entrada.saida.pessoas.v2.audit.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "log_auditoria", indexes = {
        @Index(name = "idx_log_data_hora", columnList = "data_hora"),
        @Index(name = "idx_log_entidade_historico", columnList = "entidade_id, entidade, data_hora")
})
@Getter
@Setter
@NoArgsConstructor
public class AuditEntry {
    @Id
    @jakarta.persistence.Column(name = "id")
    private UUID eventId;

    @Transient
    private UUID actorId;

    @Column(name = "usuario_cpf", nullable = false)
    private String actorCpf;

    @Column(name = "usuario_nome", nullable = false)
    private String actorName;

    @Column(name = "acao", nullable = false)
    private String action;

    @Column(name = "entidade")
    private String entity;

    @Column(name = "entidade_id")
    private UUID entityId;

    @Column(name = "entidade_descricao")
    private String description;

    @Column(name = "detalhes", columnDefinition = "TEXT")
    private String details;

    @Column(name = "data_hora", nullable = false)
    private LocalDateTime occurredAt;
}