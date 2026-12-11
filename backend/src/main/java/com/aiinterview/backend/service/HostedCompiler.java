package com.aiinterview.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.SocketTimeoutException;
import java.util.Set;
import java.util.concurrent.Semaphore;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.util.LinkedMultiValueMap;

@Service
public class HostedCompiler {
    private static final Set<String> HOSTED_LANGUAGES = Set.of("c", "cpp", "java", "go", "rust", "csharp", "ruby");
    private final ObjectMapper json = new ObjectMapper();
    private final RestClient paiza;
    private final Semaphore requests = new Semaphore(4);

    public record Result(String output, String programError, String compilerMessages, String status, String signal) {}

    public HostedCompiler(@Value("${interview.compiler.paiza-base:https://api.paiza.io}") String paizaBase) {
        var paizaFactory = new SimpleClientHttpRequestFactory();
        paizaFactory.setConnectTimeout(4000);
        paizaFactory.setReadTimeout(6000);
        paiza = RestClient.builder().baseUrl(paizaBase).requestFactory(paizaFactory).build();
    }

    public static boolean supports(String language) {
        return language != null && (HOSTED_LANGUAGES.contains(language)
                || java.util.List.of("javascript", "typescript", "python").contains(language));
    }

    public Result run(String language, String code, String input) {
        if (language == null || !HOSTED_LANGUAGES.contains(language) || code == null || code.isBlank() || code.length() > 20000
                || input == null || input.length() > 5000) {
            throw new IllegalArgumentException("Choose a hosted language and enter code of up to 20,000 characters and input of up to 5,000 characters.");
        }
        if (!requests.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Compiler is busy. Try again shortly.");
        try {
            return runPaiza(language, code, input);
        } catch (ResourceAccessException e) {
            if (e.getMostSpecificCause() instanceof SocketTimeoutException) {
                throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "The hosted compiler timed out.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The compiler connection failed.");
        } finally {
            requests.release();
        }
    }

    private Result runPaiza(String language, String code, String input) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("language", language);
        form.add("source_code", code);
        form.add("input", input);
        form.add("api_key", "guest");
        JsonNode job = paiza.post().uri("/runners/create").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form).exchange((request, response) -> readResponse(response));
        String id = job.path("id").asText();
        if (!id.matches("[A-Za-z0-9_-]{1,100}")) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The compiler did not queue the program.");
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(16);
        while (System.nanoTime() < deadline) {
            try {
                Thread.sleep(350);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The compiler request was interrupted.");
            }
            JsonNode details = paiza.get().uri(uri -> uri.path("/runners/get_details")
                    .queryParam("id", id).queryParam("api_key", "guest").build())
                    .exchange((request, response) -> readResponse(response));
            if ("completed".equals(details.path("status").asText())) return parsePaiza(details);
        }
        throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "The compiler took too long to finish. Try again shortly.");
    }

    private JsonNode readResponse(org.springframework.http.client.ClientHttpResponse response) throws java.io.IOException {
        if (!response.getStatusCode().is2xxSuccessful()) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The hosted compiler is unavailable. Try again shortly.");
        }
        byte[] bytes = response.getBody().readNBytes(131073);
        if (bytes.length > 131072) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The compiler returned too much output.");
        var result = json.readTree(bytes);
        if (result == null || !result.isObject()) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "The compiler response was invalid.");
        return result;
    }

    static Result parsePaiza(JsonNode response) {
        String buildExit = field(response, "build_exit_code");
        String exit = field(response, "exit_code");
        if (!buildExit.isEmpty() && !"0".equals(buildExit)) exit = buildExit;
        boolean successful = "success".equals(response.path("result").asText());
        if (exit.isEmpty()) exit = successful ? "0" : "1";
        else if (!successful && "0".equals(exit)) exit = "1";
        return new Result(field(response, "stdout"), field(response, "stderr"),
                field(response, "build_stderr"), exit, "");
    }

    private static String field(JsonNode response, String name) {
        String value = response.path(name).asText("");
        return value.substring(0, Math.min(value.length(), 16000));
    }
}
