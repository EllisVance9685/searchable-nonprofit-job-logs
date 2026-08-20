package org.example.nonprofit;

import org.example.nonprofit.config.LogShippingConfig;
import org.example.nonprofit.infrai.InfraiLogsClient;
import org.example.nonprofit.service.NonprofitJobLogService;
import org.example.nonprofit.service.NonprofitJobLogService.JobKind;
import org.example.nonprofit.service.NonprofitJobLogService.JobResult;
import org.example.nonprofit.service.NonprofitJobLogService.Outcome;

import java.time.Instant;

public final class NonprofitJobExample {
    public static void main(String[] args) {
        LogShippingConfig config = LogShippingConfig.fromEnvironment(System.getenv());
        NonprofitJobLogService jobs = new NonprofitJobLogService(new InfraiLogsClient(config), config);
        JobResult receiptRun = new JobResult("receipt-2026-08-20", JobKind.DONOR_RECEIPT,
                Outcome.COMPLETED, 42);

        jobs.ship(receiptRun, Instant.now());
        String searchEnvelope = jobs.findJobHistory(receiptRun.jobId());
        System.out.println("Shipped donor receipt summary; matching search envelope:");
        System.out.println(searchEnvelope);
    }
}
