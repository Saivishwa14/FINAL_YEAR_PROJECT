package com.aiinterview.backend.service;

import com.aiinterview.backend.entity.Resume;
import com.aiinterview.backend.entity.User;
import com.aiinterview.backend.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.xml.stream.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
@RequiredArgsConstructor
public class ResumeService {
    private static final int MAX_TEXT = 100_000;
    private final ResumeRepository resumeRepository;
    private final GeminiService geminiService;

    public Resume saveResume(MultipartFile file, User user) {
        String fileName = file.getOriginalFilename();
        if (file.isEmpty() || fileName == null) throw new IllegalArgumentException("Select a resume to upload");
        fileName = fileName.replace('\\', '/');
        fileName = fileName.substring(fileName.lastIndexOf('/') + 1);
        if (fileName.length() > 255) throw new IllegalArgumentException("Use a shorter resume file name");

        String extracted = extract(file, fileName).replace("\u0000", "").strip();
        if (extracted.codePoints().noneMatch(Character::isLetter)) {
            throw new IllegalArgumentException("No readable resume text was found. Upload a searchable PDF, DOCX, or UTF-8 text file.");
        }
        if (extracted.length() > MAX_TEXT) throw new IllegalArgumentException("The resume exceeds 100,000 extracted characters");

        return resumeRepository.save(Resume.builder().user(user).fileName(fileName)
                .extractedText(extracted).analysisResults(geminiService.analyzeResume(extracted)).build());
    }

    private String extract(MultipartFile file, String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        try (InputStream input = file.getInputStream()) {
            if (lower.endsWith(".txt")) {
                return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(input.readNBytes(MAX_TEXT * 4 + 1)))
                        .toString().replaceFirst("^\uFEFF", "");
            }
            if (lower.endsWith(".pdf")) {
                try (PDDocument document = PDDocument.load(input, MemoryUsageSetting.setupTempFileOnly())) {
                    var stripper = new PDFTextStripper();
                    stripper.setSortByPosition(true);
                    return stripper.getText(document);
                }
            }
            if (lower.endsWith(".docx")) return extractDocx(input);
            throw new IllegalArgumentException("Upload a PDF, DOCX, or UTF-8 TXT resume");
        } catch (IOException | XMLStreamException e) {
            throw new IllegalArgumentException("Could not read the resume. Check that the document is valid and unlocked.");
        }
    }

    private String extractDocx(InputStream input) throws IOException, XMLStreamException {
        try (var zip = new ZipInputStream(input)) {
            long expanded = 0;
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                byte[] bytes = zip.readNBytes(1_500_001);
                expanded += bytes.length;
                if (bytes.length > 1_500_000 || expanded > 8_000_000) {
                    throw new IllegalArgumentException("Resume DOCX contains oversized document components");
                }
                if (!"word/document.xml".equals(entry.getName())) continue;
                XMLInputFactory factory = XMLInputFactory.newFactory();
                factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
                factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
                var reader = factory.createXMLStreamReader(new ByteArrayInputStream(bytes));
                try {
                    var text = new StringBuilder();
                    while (reader.hasNext()) {
                        int event = reader.next();
                        if (event == XMLStreamConstants.START_ELEMENT && "t".equals(reader.getLocalName())) {
                            text.append(reader.getElementText());
                        } else if (event == XMLStreamConstants.END_ELEMENT && "p".equals(reader.getLocalName())) {
                            text.append('\n');
                        }
                    }
                    return text.toString();
                } finally {
                    reader.close();
                }
            }
        }
        throw new IllegalArgumentException("The DOCX file does not contain a Word document");
    }

    public Optional<Resume> getLatestResume(User user) {
        return resumeRepository.findFirstByUserOrderByUploadedAtDesc(user);
    }

    public static boolean hasReadableText(String text) {
        return text != null && !text.isBlank()
                && !text.startsWith("Error parsing PDF document")
                && !text.startsWith("The uploaded PDF file is empty or could not be text-extracted.")
                && !text.startsWith("Extracted profile from ");
    }
}
