package org.example.nonprofit.service;

import org.example.nonprofit.config.LogShippingConfig;
import org.example.nonprofit.infrai.InfraiLogsClient;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public final class NonprofitJobLogService {
    public enum JobKind { DONOR_RECEIPT, VOLUNTEER_REMINDER, CAMPAIGN_REPORT }
    public enum Outcome { COMPLETED, NEEDS_ATTENTION }

    public record JobResult(String jobId, JobKind kind, Outcome outcome, int recordsProcessed) {}

    private final InfraiLogsClient logs;
    private final LogShippingConfig config;

    public NonprofitJobLogService(InfraiLogsClient logs, LogShippingConfig config) {
        this.logs = logs;
        this.config = config;
    }

    public Map<String, Object> structuredEntry(JobResult result, Instant occurredAt) {
        String event = switch (result.kind()) {
            case DONOR_RECEIPT -> "donor.receipts.finished";
            case VOLUNTEER_REMINDER -> "volunteer.reminders.finished";
            case CAMPAIGN_REPORT -> "campaign.reporting.finished";
        };
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", occurredAt.toString());
        entry.put("level", result.outcome() == Outcome.COMPLETED ? "info" : "warn");
        entry.put("service", config.service());
        entry.put("environment", config.environment());
        entry.put("message", event);
        entry.put("job_id", result.jobId());
        entry.put("job_kind", result.kind().name().toLowerCase());
        entry.put("outcome", result.outcome().name().toLowerCase());
        entry.put("records_processed", result.recordsProcessed());
        return Map.copyOf(entry);
    }

    public void ship(JobResult result, Instant occurredAt) {
        logs.ingest(structuredEntry(result, occurredAt), "nonprofit-job:" + result.jobId());
    }

    public String findJobHistory(String jobId) {
        return logs.search(jobId, 25);
    }
}
