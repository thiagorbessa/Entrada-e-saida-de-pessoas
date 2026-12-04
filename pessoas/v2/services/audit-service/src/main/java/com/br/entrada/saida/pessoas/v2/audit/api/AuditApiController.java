package com.br.entrada.saida.pessoas.v2.audit.api;

import com.br.entrada.saida.pessoas.v2.audit.model.AuditEntry;
import com.br.entrada.saida.pessoas.v2.audit.repository.AuditEntryRepository;
import com.br.entrada.saida.pessoas.v2.contracts.AuditEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
public class AuditApiController {
    private final AuditEntryRepository repository;

    @GetMapping
    public List<AuditEvent> listar() {
        return repository.findTop500ByOrderByOccurredAtDesc().stream().map(this::evento).toList();
    }

    @GetMapping("/{entidade}/{id}")
    public List<AuditEvent> historico(@PathVariable String entidade, @PathVariable UUID id) {
        return repository.findTop500ByEntityAndEntityIdOrderByOccurredAtDesc(entidade, id)
                .stream().map(this::evento).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AuditEvent registrar(@RequestBody AuditEvent event) {
        AuditEntry entry = new AuditEntry();
        entry.setEventId(event.eventId() == null ? UUID.randomUUID() : event.eventId());
        entry.setActorId(event.actorId());
        entry.setActorCpf(event.actorCpf() == null ? "" : event.actorCpf());
        entry.setActorName(event.actorName() == null ? "Sistema" : event.actorName());
        entry.setAction(event.action());
        entry.setEntity(event.entity());
        entry.setEntityId(event.entityId());
        entry.setDescription(event.description());
        entry.setDetails(event.details());
        entry.setOccurredAt(LocalDateTime.ofInstant(
                event.occurredAt() == null ? Instant.now() : event.occurredAt(), ZoneId.of("America/Sao_Paulo")));
        repository.save(entry);
        return new AuditEvent(entry.getEventId(), entry.getActorId(), entry.getActorCpf(), entry.getActorName(),
                entry.getAction(), entry.getEntity(), entry.getEntityId(), entry.getDescription(),
                entry.getDetails(), entry.getOccurredAt().atZone(ZoneId.of("America/Sao_Paulo")).toInstant());
    }

    private AuditEvent evento(AuditEntry entry) {
        return new AuditEvent(entry.getEventId(), null, entry.getActorCpf(), entry.getActorName(),
                entry.getAction(), entry.getEntity(), entry.getEntityId(), entry.getDescription(),
                entry.getDetails(), entry.getOccurredAt().atZone(ZoneId.of("America/Sao_Paulo")).toInstant());
    }
}