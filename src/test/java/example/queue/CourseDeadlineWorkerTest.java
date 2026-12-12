package example.queue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

public final class CourseDeadlineWorkerTest {
    public static void main(String[] args) {
        Clock clock = Clock.fixed(Instant.parse("2026-10-23T09:00:00Z"), ZoneOffset.UTC);
        CourseDeadlineWorker worker = new CourseDeadlineWorker(clock, 1);
        check(worker.handle("learner-7", "course-9", Instant.parse("2026-10-24T09:00:00Z")).action(), "DELIVER_REMINDER");
        check(worker.handle("learner-8", "course-9", Instant.parse("2026-10-24T09:00:00Z")).action(), "DEFER_RATE_LIMIT");
        check(worker.handle("learner-9", "course-9", Instant.parse("2026-10-22T09:00:00Z")).action(), "REPORT_OVERDUE");
        System.out.println("deadline decisions: PASS");
    }

    private static void check(String actual, String expected) {
        if (!actual.equals(expected)) throw new AssertionError(actual + " != " + expected);
    }
}
