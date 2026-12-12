package example.queue;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

public final class WorkerMain {
    public static void main(String[] args) throws Exception {
        String key = System.getenv("INFRAI_API_KEY");
        String queue = args.length == 0 ? "course-delivery" : args[0];
        InfraiQueueClient client = new InfraiQueueClient(key);
        CourseDeadlineWorker worker = new CourseDeadlineWorker(Clock.systemUTC(), 10);
        List<InfraiQueueClient.QueueMessage> messages = client.consume(queue, 10, 60);
        for (InfraiQueueClient.QueueMessage message : messages) {
            String[] fields = message.payload().split("\\|", -1);
            CourseDeadlineWorker.Decision decision = worker.handle(fields[0], fields[1], Instant.parse(fields[2]));
            System.out.println(EducatorReport.from(decision));
            if (decision.action().equals("DEFER_RATE_LIMIT")) client.nack(queue, message.messageId());
            else client.ack(queue, message.messageId());
        }
    }
}
