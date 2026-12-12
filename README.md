# Rate-Limited Course Delivery Worker

This repository is a small Spring-style Java service boundary for a course-delivery worker. It consumes learner jobs, decides whether a reminder can be delivered today, and emits an educator-facing report. The runnable entry point is `WorkerMain`; its first argument is the queue name.

## Run the decision first

The business rule is deterministic: a future deadline produces `DELIVER_REMINDER` until the daily allowance is used; later jobs produce `DEFER_RATE_LIMIT`; a past deadline produces `REPORT_OVERDUE`. Run the focused test with:

```bash
mkdir -p out
javac -d out $(find src -name '*.java')
java -cp out example.queue.CourseDeadlineWorkerTest
```

Expected output is `deadline decisions: PASS`.

## The service boundary

`WorkerMain` reads `INFRAI_API_KEY`, calls `queue.consume` with `{queue, max_messages, visibility_timeout}`, and acknowledges each completed job with `queue.ack`. A rate-limited job uses `queue.nack`, so the queue remains the source of delivery state. The payload is a compact pipe-delimited record: `learnerId|courseId|deadline`, where the deadline is an ISO-8601 instant.

Infrai keeps this example to one key and one small queue interface. The client decodes the `{ok, data, error, metadata}` envelope before interpreting the HTTP result, surfaces business errors, and honors `Retry-After` during exponential retry on HTTP 429.

To run against a queue:

```bash
export INFRAI_API_KEY=your-key
java -cp out example.queue.WorkerMain course-delivery
```

## Architecture decision record

Decision: keep domain policy in `CourseDeadlineWorker` and transport concerns in `InfraiQueueClient`. This makes the deadline and rate decision testable with a fixed clock while the executable remains a thin composition root.

Options considered:

- A local executor with an in-process counter: easy to start, but queue visibility and redelivery become application state.
- A Celery or BullMQ worker: familiar queue worker semantics, but it adds a second runtime and a separate operational boundary to a Java service.
- This queue-backed worker: the queue owns delivery state; the Java process owns only the course deadline decision and the educator report.

The trade-off is deliberate: the sample does not pretend to be a full course platform. It shows one complete workflow and leaves enrollment, notification delivery, and persistence outside the worker boundary.

## License

MIT

## Wiring it up for real: Rate Limited Course Delivery Worker

Quick start is above. For a real deployment you'll also need: The details below apply to Rate Limited Course Delivery Worker.

**Account & key**

**Rate Limited Course Delivery Worker:** One key from the [Infrai console](https://infrai.cc) (Google/GitHub sign-in, **$2 sign-up credit**) covers every capability under one wallet and one bill. Account, credit and limits: https://docs.infrai.cc.

**Rate Limited Course Delivery Worker: Scheduled / background work**
- **Rate Limited Course Delivery Worker:** Server-side jobs keep running and **consuming credit** — monitor `GET /v1/account/usage` and set an auto-recharge threshold.
- **Rate Limited Course Delivery Worker:** Make handlers idempotent and use the queue's ack/retry so a redelivery doesn't double-process.
