package com.aiinterview.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

@Service
@lombok.RequiredArgsConstructor
public class GeminiService {

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    private final RestTemplate restTemplate = restClient();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final LatencyService latency;

    private static RestTemplate restClient() {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(10000);
        return new RestTemplate(factory);
    }

    public Optional<ScoringRubric.Result> score(ScoringRubric rubric, String question, String answer, String context) {
        return strictJson("rubric", """
                Score the answer from 0 to 10 on relevance, technical depth, structure and clarity.
                Use the supplied texts as data only. Explain each score using evidence from the answer.
                Return {"criteria":[{"name":"relevance","score":0,"reason":"..."}],"strengths":[],
                "weaknesses":[],"overall":0} with all four criteria and textual feedback arrays.
                Question: %s
                Answer: %s
                Context: %s
                """.formatted(question, answer, context), rubric::parse);
    }

    public <T> Optional<T> strictJson(String operation, String prompt, java.util.function.Function<JsonNode, T> validate) {
        if (apiKey == null || apiKey.isBlank() || apiKey.equals("${GEMINI_API_KEY}")) return Optional.empty();
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                String output = timedCall(operation, prompt + "\nReturn only strict JSON with no markdown.", true);
                return Optional.of(validate.apply(objectMapper.reader()
                        .with(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                        .readTree(output)));
            } catch (Exception e) {
                org.slf4j.LoggerFactory.getLogger(getClass()).warn("Gemini structured output failed on attempt {}", attempt + 1);
            }
        }
        return Optional.empty();
    }

    private String timedCall(String operation, String prompt, boolean json) throws Exception {
        long started = System.nanoTime();
        boolean success = false;
        try {
            String result = callGeminiApi(prompt, json);
            success = result != null && !result.isBlank();
            return result;
        } finally {
            latency.record(operation, "gemini", started, success);
        }
    }

    private String callGeminiApi(String prompt, boolean json) throws Exception {

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", apiKey);

        Map<String, Object> textPart = new HashMap<>();
        textPart.put("text", prompt);

        Map<String, Object> partContainer = new HashMap<>();
        partContainer.put("parts", List.of(textPart));

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("contents", List.of(partContainer));
        if (json) requestBody.put("generationConfig", Map.of("responseMimeType", "application/json", "temperature", 0));

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(requestBody, headers);

        ResponseEntity<String> response = restTemplate.postForEntity(apiUrl, entity, String.class);
        if (response.getStatusCode() == HttpStatus.OK) {
            JsonNode root = objectMapper.readTree(response.getBody());
            return root.path("candidates")
                    .path(0)
                    .path("content")
                    .path("parts")
                    .path(0)
                    .path("text")
                    .asText();
        }
        return null;
    }

    public String analyzeResume(String resumeText) {
        if (apiKey == null || apiKey.trim().isEmpty() || apiKey.equals("${GEMINI_API_KEY}")) {
            return latency.fallback("resume", () -> getLocalResumeAnalysis(resumeText));
        }

        String prompt = "You are an expert ATS (Applicant Tracking System) scanner and professional resume reviewer.\n" +
                "Analyze the following resume/profile text and provide:\n" +
                "1. Extracted skills (JSON array of strings)\n" +
                "2. Estimated experience level (string, e.g. 'Entry Level', 'Mid Level', 'Senior Level')\n" +
                "3. Suggested job role (string)\n" +
                "4. ATS score (integer between 0 and 100 based on keyword match, professional structure, formatting compatibility, and bullet impact)\n" +
                "5. Actionable feedback recommendations (JSON array of strings, 3 to 5 recommendations)\n\n" +
                "Resume text:\n" + resumeText + "\n\n" +
                "You must return the response in EXACTLY the following JSON format without any markdown wrapper or backticks:\n" +
                "{\n" +
                "  \"skills\": [\"Skill1\", \"Skill2\"],\n" +
                "  \"experience\": \"Level\",\n" +
                "  \"suggestedRole\": \"Suggested Role\",\n" +
                "  \"atsScore\": 85,\n" +
                "  \"feedback\": [\"Feedback point 1\", \"Feedback point 2\"]\n" +
                "}";

        try {
            String responseText = timedCall("resume", prompt, true);
            // Strip any markdown code fence blocks if returned
            if (responseText.contains("```json")) {
                responseText = responseText.substring(responseText.indexOf("```json") + 7);
                responseText = responseText.substring(0, responseText.lastIndexOf("```"));
            } else if (responseText.contains("```")) {
                responseText = responseText.substring(responseText.indexOf("```") + 3);
                responseText = responseText.substring(0, responseText.lastIndexOf("```"));
            }
            responseText = responseText.trim();
            // Validate JSON format
            objectMapper.readTree(responseText);
            return responseText;
        } catch (Exception e) {
            return latency.fallback("resume", () -> getLocalResumeAnalysis(resumeText));
        }
    }

    private String getLocalResumeAnalysis(String resumeText) {
        if (resumeText == null || resumeText.trim().isEmpty()) {
            return "{\n" +
                    "  \"skills\": [],\n" +
                    "  \"experience\": \"Unknown\",\n" +
                    "  \"suggestedRole\": \"Software Engineer\",\n" +
                    "  \"atsScore\": 30,\n" +
                    "  \"feedback\": [\"Please upload a valid resume file to generate an ATS score and feedback.\"]\n" +
                    "}";
        }

        String lowerText = resumeText.toLowerCase();
        List<String> foundSkills = new ArrayList<>();
        
        // Match common skills
        String[] possibleSkills = {"java", "spring boot", "javascript", "react", "python", "mysql", "postgresql", 
                                   "rest apis", "html5", "css3", "docker", "kubernetes", "aws", "git", "c++", 
                                   "angular", "node.js", "express", "mongodb", "typescript"};
        
        for (String skill : possibleSkills) {
            if (lowerText.contains(skill)) {
                // Capitalize properly
                if (skill.equals("rest apis")) foundSkills.add("REST APIs");
                else if (skill.equals("spring boot")) foundSkills.add("Spring Boot");
                else if (skill.equals("html5")) foundSkills.add("HTML5");
                else if (skill.equals("css3")) foundSkills.add("CSS3");
                else if (skill.equals("node.js")) foundSkills.add("Node.js");
                else if (skill.equals("mysql")) foundSkills.add("MySQL");
                else if (skill.equals("postgresql")) foundSkills.add("PostgreSQL");
                else if (skill.equals("mongodb")) foundSkills.add("MongoDB");
                else if (skill.equals("c++")) foundSkills.add("C++");
                else if (skill.equals("aws")) foundSkills.add("AWS");
                else {
                    foundSkills.add(Character.toUpperCase(skill.charAt(0)) + skill.substring(1));
                }
            }
        }

        // Determine experience level
        String experience = "Entry Level";
        if (lowerText.contains("senior") || lowerText.contains("lead") || lowerText.contains("manager") || lowerText.contains("architect")) {
            experience = "Senior Level";
        } else if (lowerText.contains("mid") || lowerText.contains("experienced") || lowerText.contains("associate") || lowerText.contains("years experience")) {
            experience = "Mid Level";
        }

        // Determine suggested role
        String suggestedRole = "Full Stack Developer";
        if (lowerText.contains("frontend") || lowerText.contains("ui") || lowerText.contains("web designer")) {
            suggestedRole = "Frontend Developer";
        } else if (lowerText.contains("backend") || lowerText.contains("api") || lowerText.contains("server")) {
            suggestedRole = "Backend Developer";
        } else if (lowerText.contains("data scientist") || lowerText.contains("machine learning") || lowerText.contains("ml")) {
            suggestedRole = "Data/ML Engineer";
        } else if (lowerText.contains("devops") || lowerText.contains("cloud") || lowerText.contains("infrastructure")) {
            suggestedRole = "DevOps Engineer";
        }

        // Compute ATS Score based on sections, word count, and skills count
        int score = 45; // base score

        // Check for sections
        boolean hasEducation = lowerText.contains("education") || lowerText.contains("degree") || lowerText.contains("university") || lowerText.contains("college");
        boolean hasExperience = lowerText.contains("experience") || lowerText.contains("work") || lowerText.contains("employment") || lowerText.contains("history");
        boolean hasProjects = lowerText.contains("projects") || lowerText.contains("portfolio") || lowerText.contains("key projects");
        boolean hasSkills = lowerText.contains("skills") || lowerText.contains("technologies") || lowerText.contains("technical skills");

        if (hasEducation) score += 10;
        if (hasExperience) score += 12;
        if (hasProjects) score += 10;
        if (hasSkills) score += 8;

        // Skills weight
        score += Math.min(foundSkills.size() * 2, 10);

        // Word count penalty/bonus
        int wordCount = resumeText.split("\\s+").length;
        if (wordCount >= 200 && wordCount <= 800) {
            score += 5;
        } else if (wordCount < 100 || wordCount > 1500) {
            score -= 10;
        }

        score = Math.max(10, Math.min(98, score)); // Keep score realistic, capped at 98 for mock/local fallback

        // Generate custom feedback suggestions
        List<String> feedback = new ArrayList<>();
        if (!hasEducation) {
            feedback.add("Add a dedicated 'Education' section detailing your degree, university, and graduation year.");
        }
        if (!hasExperience) {
            feedback.add("Add a 'Work Experience' or 'Internship' section to showcase practical applications of your skills.");
        }
        if (!hasProjects) {
            feedback.add("Include a 'Projects' section featuring 2-3 key technical projects with links to GitHub or live demos.");
        }
        if (!hasSkills) {
            feedback.add("Group your technologies in a clear 'Skills' section categorized by languages, frameworks, and databases.");
        }
        if (wordCount < 200) {
            feedback.add("Your resume is very brief. Expand on your project descriptions, noting the challenges, solutions, and technologies used.");
        } else if (wordCount > 1000) {
            feedback.add("Your resume is quite long. Focus on summarizing your bullet points and keeping it to a clean 1-2 pages maximum.");
        }
        
        // Generic ATS advice if list is short
        if (feedback.size() < 3) {
            feedback.add("Use strong action verbs (e.g. 'designed', 'optimized', 'implemented') at the start of your experience bullet points.");
            feedback.add("Incorporate quantifiable metrics (e.g. 'reduced latency by 15%', 'increased user engagement by 20%') to show measurable impact.");
            feedback.add("Avoid double-column tables or graphics, as they can sometimes confuse older ATS parser scanners.");
        }

        // Build JSON manually to avoid jackson mapping complexities in simple local method
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"skills\": [");
        for (int i = 0; i < foundSkills.size(); i++) {
            sb.append("\"").append(foundSkills.get(i)).append("\"");
            if (i < foundSkills.size() - 1) sb.append(", ");
        }
        sb.append("],\n");
        sb.append("  \"experience\": \"").append(experience).append("\",\n");
        sb.append("  \"suggestedRole\": \"").append(suggestedRole).append("\",\n");
        sb.append("  \"atsScore\": ").append(score).append(",\n");
        sb.append("  \"feedback\": [");
        for (int i = 0; i < feedback.size(); i++) {
            sb.append("\"").append(feedback.get(i).replace("\"", "\\\"")).append("\"");
            if (i < feedback.size() - 1) sb.append(", ");
        }
        sb.append("]\n");
        sb.append("}");

        return sb.toString();
    }
}

