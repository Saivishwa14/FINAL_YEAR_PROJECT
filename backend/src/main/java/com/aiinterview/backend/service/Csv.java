package com.aiinterview.backend.service;

public final class Csv {
    private Csv() {}

    public static org.springframework.http.ResponseEntity<String> download(String filename, String body) {
        return org.springframework.http.ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .cacheControl(org.springframework.http.CacheControl.noStore()).body(body);
    }

    public static void row(StringBuilder csv, Object... values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) csv.append(',');
            if (values[i] == null) continue;
            String value = values[i].toString();
            if (values[i] instanceof String && value.stripLeading().matches("(?s)^[=+@-].*")) value = "'" + value;
            csv.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        csv.append('\n');
    }
}
