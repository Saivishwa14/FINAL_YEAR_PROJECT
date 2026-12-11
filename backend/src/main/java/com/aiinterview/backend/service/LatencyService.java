package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.LatencySample;
import com.aiinterview.backend.repository.LatencySampleRepository;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.Supplier;

@Service
@lombok.RequiredArgsConstructor
public class LatencyService {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(LatencyService.class);
    private final LatencySampleRepository samples;
    public record Summary(int count, long failures, double meanMs, long p95Ms) {}

    public void record(String operation, String source, long started, boolean successful) {
        long elapsed = (System.nanoTime() - started) / 1_000_000;
        LOG.info("interview_latency operation={} source={} milliseconds={} successful={}", operation, source, elapsed, successful);
        var sample = new LatencySample();
        sample.setOperation(operation);
        sample.setSource(source);
        sample.setElapsedMs(elapsed);
        sample.setSuccessful(successful);
        samples.save(sample);
    }

    public <T> T fallback(String operation, Supplier<T> compute) {
        long started = System.nanoTime();
        boolean successful = false;
        try {
            T result = compute.get();
            successful = true;
            return result;
        } finally {
            record(operation, "fallback", started, successful);
        }
    }

    public Map<String, Summary> report() {
        var groups = new TreeMap<String, List<LatencySample>>();
        for (LatencySample sample : samples.findAll()) {
            groups.computeIfAbsent(sample.getOperation() + " / " + sample.getSource(), key -> new ArrayList<>()).add(sample);
        }
        var report = new TreeMap<String, Summary>();
        groups.forEach((name, group) -> {
            long[] values = group.stream().mapToLong(LatencySample::getElapsedMs).toArray();
            report.put(name, summarize(values, group.stream().filter(s -> !s.isSuccessful()).count()));
        });
        return report;
    }

    static Summary summarize(long[] values, long failures) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        return new Summary(sorted.length, failures, Arrays.stream(sorted).average().orElse(0),
                sorted.length == 0 ? 0 : sorted[(int) Math.ceil(0.95 * sorted.length) - 1]);
    }
}
