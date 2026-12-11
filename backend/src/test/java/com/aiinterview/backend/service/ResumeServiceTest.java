package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.Resume;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.repository.ResumeRepository;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ResumeServiceTest {
    private final ResumeRepository repository = mock(ResumeRepository.class);
    private final GeminiService gemini = mock(GeminiService.class);
    private final ResumeService service = new ResumeService(repository, gemini);
    private final User user = User.builder().username("candidate").build();

    @Test
    void readsRealWordAndTextContent() throws Exception {
        when(repository.save(any(Resume.class))).thenAnswer(call -> call.getArgument(0));
        when(gemini.analyzeResume(anyString())).thenReturn("{}");
        var bytes = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("""
                    <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                    <w:body><w:p><w:r><w:t>Python and PostgreSQL</w:t></w:r></w:p></w:body>
                    </w:document>
                    """.getBytes(StandardCharsets.UTF_8));
        }
        assertEquals("Python and PostgreSQL", service.saveResume(
                new MockMultipartFile("file", "resume.docx", "application/octet-stream", bytes.toByteArray()), user).getExtractedText());
        assertEquals("Java and APIs", service.saveResume(
                new MockMultipartFile("file", "resume.txt", "text/plain", "Java and APIs".getBytes(StandardCharsets.UTF_8)), user).getExtractedText());
    }

    @Test
    void rejectsUnreadableDocumentsWithoutReplacingThePreviousResume() throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var pdf = new PDDocument()) {
            pdf.addPage(new PDPage());
            pdf.save(bytes);
        }
        assertThrows(IllegalArgumentException.class, () -> service.saveResume(
                new MockMultipartFile("file", "scan.pdf", "application/pdf", bytes.toByteArray()), user));
        assertThrows(IllegalArgumentException.class, () -> service.saveResume(
                new MockMultipartFile("file", "broken.pdf", "application/pdf", new byte[]{1, 2}), user));
        verifyNoInteractions(gemini, repository);
    }
}
