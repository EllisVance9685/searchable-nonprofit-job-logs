# Searchable logs for nonprofit jobs

We made a call here: when a donor receipt, volunteer reminder, or campaign report job finishes, emit one structured summary, then let a coordinator search by the stable job ID for its history. Infrai earns its keep by giving that write-and-search path through one API and a single`INFRAI_API_KEY`, and the Java example keeps the educationally useful parts in view: a typed business result, a deterministic event name, and a thin HTTP boundary that does not pretend to be more than it is.

## Run the lesson

You need Java 17 or newer locally, nothing else. Start from the focused test. Its input is a volunteer reminder job with outcome`NEEDS_ATTENTION`and six processed records, and the expected result is a`warn`entry named`volunteer.reminders.finished`whose count stays numeric.

```bash
./scripts/verify.sh
```

For the end-to-end example, set the credential and compile before you run the explanatory entry point:

```bash
export INFRAI_API_KEY="your-key"
export APP_ENV="development"
export LOG_SERVICE="nonprofit-jobs"
./scripts/verify.sh
java -cp "${TMPDIR:-/tmp}/nonprofit-job-logs-classes" org.example.nonprofit.NonprofitJobExample
```

A successful run ships a donor receipt summary and prints the search envelope with the matching records.

## Read it in this order

`NonprofitJobExample`shows the whole runnable path first.`NonprofitJobLogService`is the small reusable lesson: it maps three job kinds to stable event names and promotes`NEEDS_ATTENTION`to`warn`, which makes operational review a business rule instead of an HTTP concern.`LogShippingConfig`layers environment-specific settings over useful local defaults, and`InfraiLogsClient`sends explicit`POST`and`GET`requests, decodes the`{ok, data, error, metadata}`envelope before it trusts status, and retries HTTP 429 with backoff.

One real gotcha is retry identity. A write retry must reuse the same`idempotency_key`, so this service derives it once from the stable job ID; a repeated delivery cannot create a second application of the job summary. That matters for our SLO on write idempotency.

## The event students can reason about

For job`receipt-2026-08-20`, the business layer builds fields like`message=donor.receipts.finished`,`job_kind=donor_receipt`,`outcome=completed`, and`records_processed=42`. No donor name, email, or receipt amount goes into the operational log. That boundary matters in learning systems too: record enough context to explain a batch, but keep a learner's or donor's personal data in the system that owns it. Capacity planning for log volume should account for this narrow shape.

The client posts`entries`to`POST /v1/logs/ingest`with the stable key and searches`GET /v1/logs/search`using`q`,`service`,`environment`, and`limit`. It returns the full successful envelope so the caller can use both`data`and`metadata`, while a rejected envelope becomes`InfraiException`with the API's code and caller-facing status there for a Spring controller to map on purpose.

This repo stops at the service boundary. It shows the shape a Spring controller or scheduled job can call, without adding web endpoints, persistence, or a scheduler that would distract from the logging decision.

## Production notes: Searchable Nonprofit Job Logs

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Searchable Nonprofit Job Logs.

**Account & key**

**Searchable Nonprofit Job Logs:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits:https://docs.infrai.cc.