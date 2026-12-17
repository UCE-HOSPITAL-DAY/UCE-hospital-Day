package ec.edu.uce.hospitaldia.audit.infrastructure;

import ec.edu.uce.hospitaldia.audit.application.AuditRecorder;
import ec.edu.uce.hospitaldia.audit.domain.AuditEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Temporary audit adapter: writes one structured log line per record until DP-28 adds MongoDB. */
@Component
class LogAuditRecorder implements AuditRecorder {

    private static final Logger LOGGER = LoggerFactory.getLogger("AUDIT");

    @Override
    public void record(AuditEntry entry) {
        LOGGER.info("audit eventId={} eventType={} actorId={} resourceType={} resourceId={} occurredAt={} "
                        + "result={} metadata={}",
                entry.eventId(), entry.eventType(), entry.actorId(), entry.resourceType(),
                entry.resourceId(), entry.occurredAt(), entry.result(), entry.metadata());
    }
}