package com.aiinterview.backend.controller;

import com.aiinterview.backend.service.FairnessService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fairness")
@lombok.RequiredArgsConstructor
public class FairnessController {
    private final FairnessService fairness;
    record CheckInput(String question, String answer, Integer variants) {}

    @PostMapping("/check")
    public FairnessService.Report check(@RequestBody CheckInput input) {
        return fairness.check(input.question() == null ? "Evaluate the candidate's answer" : input.question(),
                input.answer(), input.variants() == null ? 4 : input.variants());
    }
}
