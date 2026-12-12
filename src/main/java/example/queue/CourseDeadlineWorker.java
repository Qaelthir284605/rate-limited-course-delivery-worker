package example.queue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

public final class CourseDeadlineWorker {
    private final Clock clock;
    private final int dailyLimit;
    private int deliveredToday;
    private LocalDate countedDate;

    public CourseDeadlineWorker(Clock clock, int dailyLimit) {
        this.clock = clock;
        this.dailyLimit = dailyLimit;
        this.countedDate = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
    }

    public Decision handle(String learnerId, String courseId, Instant deadline) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        if (!today.equals(countedDate)) { countedDate = today; deliveredToday = 0; }
        if (!deadline.isAfter(clock.instant())) return new Decision(learnerId, courseId, "REPORT_OVERDUE");
        if (deliveredToday >= dailyLimit) return new Decision(learnerId, courseId, "DEFER_RATE_LIMIT");
        deliveredToday++;
        return new Decision(learnerId, courseId, "DELIVER_REMINDER");
    }

    public record Decision(String learnerId, String courseId, String action) {}
}
