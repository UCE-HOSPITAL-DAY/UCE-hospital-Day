package ec.edu.uce.hospitaldia.backend.demo;

import ec.edu.uce.hospitaldia.audit.application.AuditRecorder;
import ec.edu.uce.hospitaldia.audit.domain.AuditEntry;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Restores the synthetic demo dataset (DP-194, docs/demo-scenarios.md section 6). It re-runs the
 * db/demo scripts, which overwrite every demo row with its original values, and writes an audit
 * record. It only runs when demo.reset.enabled=true, a flag set only by the dev and demo profiles.
 */
@Service
public class DemoReset {

    static final String EVENT_TYPE = "DEMO_RESET";
    private static final String DEMO_SCRIPTS = "classpath:db/demo/*.sql";

    private final DataSource dataSource;
    private final AuditRecorder auditRecorder;
    private final Clock clock;
    private final boolean enabled;

    public DemoReset(DataSource dataSource, AuditRecorder auditRecorder, Clock clock,
            @Value("${demo.reset.enabled:false}") boolean enabled) {
        this.dataSource = dataSource;
        this.auditRecorder = auditRecorder;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Transactional
    public void reset(String actorId) {
        if (!enabled) {
            record(actorId, AuditEntry.Result.FAILURE, Map.of("reason", "demo reset disabled"));
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        Resource[] scripts = demoScripts();
        ResourceDatabasePopulator populator = new ResourceDatabasePopulator(scripts);
        populator.setSqlScriptEncoding(StandardCharsets.UTF_8.name());
        populator.execute(dataSource);
        record(actorId, AuditEntry.Result.SUCCESS, Map.of("scripts", String.valueOf(scripts.length)));
    }

    private void record(String actorId, AuditEntry.Result result, Map<String, String> metadata) {
        auditRecorder.record(new AuditEntry(UUID.randomUUID(), EVENT_TYPE, actorId, "DEMO_DATASET",
                "db/demo", clock.instant(), result, metadata));
    }

    private static Resource[] demoScripts() {
        try {
            Resource[] scripts = new PathMatchingResourcePatternResolver().getResources(DEMO_SCRIPTS);
            Arrays.sort(scripts, Comparator.comparing(Resource::getFilename));
            return scripts;
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}