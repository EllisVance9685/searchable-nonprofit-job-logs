package org.example.nonprofit.service;

import org.example.nonprofit.config.LogShippingConfig;
import org.example.nonprofit.infrai.InfraiLogsClient;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

public final class NonprofitJobLogServiceTest {
    public static void main(String[] args) {
        LogShippingConfig config = new LogShippingConfig(URI.create("https://api.infrai.cc"), "test-key",
                "nonprofit-jobs", "test", Duration.ofSeconds(1), 1);
        NonprofitJobLogService service = new NonprofitJobLogService(
                new InfraiLogsClient(config), config);

        Map<String, Object> entry = service.structuredEntry(
                new NonprofitJobLogService.JobResult("reminder-17",
                        NonprofitJobLogService.JobKind.VOLUNTEER_REMINDER,
                        NonprofitJobLogService.Outcome.NEEDS_ATTENTION, 6),
                Instant.parse("2026-08-20T09:00:00Z"));

        check("warn".equals(entry.get("level")), "attention outcome must be searchable at warn level");
        check("volunteer.reminders.finished".equals(entry.get("message")), "event names must preserve job meaning");
        check(Integer.valueOf(6).equals(entry.get("records_processed")), "processed count must remain numeric");
        check("test".equals(entry.get("environment")), "layered environment must reach the log entry");
        System.out.println("PASS: reminder needing attention becomes a warn-level structured event");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
