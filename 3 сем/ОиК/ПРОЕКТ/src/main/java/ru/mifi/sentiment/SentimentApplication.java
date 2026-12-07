package ru.mifi.sentiment;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Demonstration sentiment classifier. Its lexicon is a transparent mock,
 * not a trained neural network.
 */
@SpringBootApplication
@RestController
public class SentimentApplication {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{N}]+");
    private static final String[] POSITIVE = {
            "good", "great", "excellent", "love", "happy", "like", "wonderful", "хорошо",
            "хороший", "отлично", "люблю", "счастлив", "нравится", "прекрасно", "рад"
    };
    private static final String[] NEGATIVE = {
            "bad", "awful", "terrible", "hate", "sad", "poor", "broken", "плохо",
            "плохой", "ужасно", "ненавижу", "грустно", "отвратительно", "ошибка"
    };

    private final Counter allRequests;
    private final Counter positiveRequests;
    private final Counter negativeRequests;
    private final Counter neutralRequests;
    private final long startedAtNanos = System.nanoTime();

    public SentimentApplication(MeterRegistry registry) {
        allRequests = counter(registry, "all");
        positiveRequests = counter(registry, "positive");
        negativeRequests = counter(registry, "negative");
        neutralRequests = counter(registry, "neutral");
        Gauge.builder("sentiment.uptime", this,
                        app -> (System.nanoTime() - app.startedAtNanos) / 1_000_000_000.0)
                .baseUnit("seconds")
                .description("Sentiment API process uptime")
                .register(registry);
    }

    public static void main(String[] args) {
        SpringApplication.run(SentimentApplication.class, args);
    }

    @GetMapping("/api/sentiment")
    public SentimentResponse sentiment(@RequestParam String text) {
        if (text.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "text must not be blank");
        }

        int score = score(text);
        String label = score > 0 ? "positive" : score < 0 ? "negative" : "neutral";
        allRequests.increment();
        switch (label) {
            case "positive" -> positiveRequests.increment();
            case "negative" -> negativeRequests.increment();
            default -> neutralRequests.increment();
        }
        return new SentimentResponse(label, score, "lexicon-mock-v1");
    }

    @GetMapping("/healthz")
    public String health() {
        return "ok";
    }

    private static Counter counter(MeterRegistry registry, String result) {
        return Counter.builder("sentiment.requests")
                .description("Sentiment API requests by result")
                .tag("result", result)
                .register(registry);
    }

    private static int score(String text) {
        int total = 0;
        for (String token : WORD.matcher(text.toLowerCase(Locale.ROOT)).results()
                .map(match -> match.group()).toList()) {
            for (String word : POSITIVE) if (token.equals(word)) total++;
            for (String word : NEGATIVE) if (token.equals(word)) total--;
        }
        return Integer.compare(total, 0);
    }

    public record SentimentResponse(String sentiment, int score, String model) {}
}
