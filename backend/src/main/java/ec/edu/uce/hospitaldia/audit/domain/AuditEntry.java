package ec.edu.uce.hospitaldia.audit.domain;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * One operational audit record, with the fields of the MongoDB audit_entries collection defined in
 * "Data Architecture & Persistence". It must never carry passwords, tokens or unnecessary personal data.
 */
public record AuditEntry(
        UUID eventId,
        String eventType,
        String actorId,
        String resourceType,
        String resourceId,
        Instant occurredAt,
        Result result,
        Map<String, String> metadata) {

    public enum Result { SUCCESS, FAILURE }

    public AuditEntry {
        Objects.requireNonNull(eventId, "eventId");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(occurredAt, "occurredAt");
        Objects.requireNonNull(result, "result");
        metadata = Map.copyOf(metadata);
    }
}