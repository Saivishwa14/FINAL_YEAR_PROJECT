package com.aiinterview.backend.controller;

import com.aiinterview.backend.service.LatencyService;
import com.aiinterview.backend.service.StudyService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Map;

@RestController
@lombok.RequiredArgsConstructor
public class MetricsController {
    private final StudyService study;
    private final LatencyService latency;
    record SurveyInput(int[] scores) {}

    @PostMapping("/api/interviews/{id}/survey")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void survey(@PathVariable Long id, @RequestBody SurveyInput input, Principal principal) {
        study.survey(id, principal.getName(), input.scores());
    }

    @GetMapping("/api/metrics")
    public Map<String, Object> metrics() {
        return Map.of("latency", latency.report(), "prePost", study.phases());
    }

    @GetMapping(value = "/api/metrics/questions.csv", produces = "text/csv")
    public org.springframework.http.ResponseEntity<String> questions() {
        return com.aiinterview.backend.service.Csv.download("question-metrics.csv", study.metricsCsv());
    }

    @GetMapping(value = "/api/metrics/surveys.csv", produces = "text/csv")
    public org.springframework.http.ResponseEntity<String> surveys() {
        return com.aiinterview.backend.service.Csv.download("surveys.csv", study.surveysCsv());
    }
}
