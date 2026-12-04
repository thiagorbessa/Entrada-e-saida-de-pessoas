package com.br.entrada.saida.pessoas.v2.audit.repository;

import com.br.entrada.saida.pessoas.v2.audit.model.AuditEntry;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, UUID> {
    List<AuditEntry> findTop500ByOrderByOccurredAtDesc();
    List<AuditEntry> findTop500ByEntityAndEntityIdOrderByOccurredAtDesc(String entity, UUID entityId);
}