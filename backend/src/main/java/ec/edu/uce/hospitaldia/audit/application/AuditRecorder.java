package ec.edu.uce.hospitaldia.audit.application;

import ec.edu.uce.hospitaldia.audit.domain.AuditEntry;

/**
 * Output port that stores audit records (PO decision DP-309). Today the adapter writes a structured
 * log; with DP-28 only the adapter changes to MongoDB, and callers stay the same.
 */
public interface AuditRecorder {

    void record(AuditEntry entry);
}