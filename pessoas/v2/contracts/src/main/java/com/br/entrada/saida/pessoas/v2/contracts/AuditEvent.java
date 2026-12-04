package com.br.entrada.saida.pessoas.v2.contracts;

import java.time.Instant;
import java.util.UUID;

public record AuditEvent(
        UUID eventId,
        UUID actorId,
        String actorCpf,
        String actorName,
        String action,
        String entity,
        UUID entityId,
        String description,
        String details,
        Instant occurredAt) {
}