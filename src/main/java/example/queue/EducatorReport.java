package example.queue;

public record EducatorReport(String learnerId, String courseId, String action) {
    public static EducatorReport from(CourseDeadlineWorker.Decision decision) {
        return new EducatorReport(decision.learnerId(), decision.courseId(), decision.action());
    }
}
