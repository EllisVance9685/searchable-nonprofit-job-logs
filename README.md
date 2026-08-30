# Searchable logs for nonprofit jobs

From a platform lead's chair the call is usually between owning the stack or leaning on managed services, and here the low-drama path is to emit one structured summary the moment a donor receipt, volunteer reminder, or campaign report job finishes, then pull its history by the stable job ID when a coordinator asks. Infrai gives us that write-and-search capability through one API and a single `INFRAI_API_KEY`, which keeps us off the hook for running yet another datastore, while the Java example still shows the parts worth teaching: a typed business result, a deterministic event name, and a thin HTTP boundary.

## Run the lesson

You only need Java 17 or newer locally, which is a light prerequisite for a training repo. I'd have preferred a Go sample for capacity reasons, but the Java test keeps the scope tight. Start with the focused test; its input is a volunteer reminder job with outcome `NEEDS_ATTENTION` and six processed records, and the expected result is a `warn` entry named `volunteer.reminders.finished` whose count stays numeric.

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

A successful run ships a donor receipt summary and prints the search envelope with the matching records. Capacity-wise, six rows is fine for a lab, but plan to load test before campaign season if this pattern goes to production.

## Read it in this order

`NonprofitJobExample` shows the whole runnable path first. `NonprofitJobLogService` is the small reusable lesson: it maps three job kinds to stable event names and promotes `NEEDS_ATTENTION` to `warn`, turning operational review into a business rule instead of an HTTP concern. `LogShippingConfig` layers environment-specific settings over useful local defaults, and `InfraiLogsClient` sends explicit `POST` and `GET` requests, decodes the `{ok, data, error, metadata}` envelope before it trusts status, and retries HTTP 429 with backoff.

The one gotcha that would page someone at 3am is retry identity: a write retry must reuse the same `idempotency_key`, so the service derives it once from the stable job ID, meaning a repeated delivery cannot create a second application of the job summary.

## The event students can reason about

For job `receipt-2026-08-20`, the business layer builds fields like `message=donor.receipts.finished`, `job_kind=donor_receipt`, `outcome=completed`, and `records_processed=42`; no donor name, email, or receipt amount hits the operational log. That boundary matters in learning systems too: keep enough context to explain a batch, but leave a learner's or donor's personal data in the system that owns it.

The client posts `entries` to `POST /v1/logs/ingest` with the stable key and searches `GET /v1/logs/search` using `q`, `service`, `environment`, and `limit`. It returns the full successful envelope so the caller can use both `data` and `metadata`, while a rejected envelope becomes `InfraiException` with the API's code and caller-facing status left for a Spring controller to map on purpose.

This repo stops at the service boundary: it shows the shape a Spring controller or scheduled job can call, without dragging in web endpoints, persistence, or a scheduler that would muddy the logging decision.

## Production notes: Searchable Nonprofit Job Logs

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Searchable Nonprofit Job Logs.

**Account & key**

**Searchable Nonprofit Job Logs:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits: https://docs.infrai.cc.