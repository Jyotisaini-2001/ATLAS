package com.atlas.document;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentTextExtractor {
    static final int PREVIEW_LIMIT = 50000;
    private static final int MAX_PDF_PAGES = 200;
    private static final long MAX_DOCX_EXPANDED_BYTES = 20 * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 1000;

    public record Extraction(String status, String text, boolean truncated, String message) {}

    public Extraction extract(String format, byte[] bytes) {
        return switch (format) {
            case "TXT", "MD" -> text(bytes);
            case "PDF" -> pdf(bytes);
            case "DOCX" -> docx(bytes);
            default -> new Extraction("STORED", null, false, "Text extraction for this format is not available yet.");
        };
    }

    private Extraction text(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
            if (text.startsWith("\uFEFF")) text = text.substring(1);
            if (text.indexOf('\0') >= 0 || text.isBlank()) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Upload a nonblank text file without binary content.");
            }
            return preview(text);
        } catch (CharacterCodingException exception) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Text files must use UTF-8 encoding.");
        }
    }

    private Extraction pdf(byte[] bytes) {
        try (var pdf = Loader.loadPDF(bytes)) {
            if (pdf.isEncrypted()) return encrypted();
            if (pdf.getNumberOfPages() > MAX_PDF_PAGES) {
                return new Extraction("LIMIT_EXCEEDED", null, false,
                    "This PDF exceeds the 200-page extraction limit. Split it into smaller files. The original is available for download.");
            }
            var writer = new PreviewWriter();
            var stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            try { stripper.writeText(pdf, writer); }
            catch (PreviewFull exception) { /* Stop after enough text to identify truncation. */ }
            String text = writer.text();
            if (text.isBlank()) return new Extraction("NO_TEXT", null, false,
                "No readable text was found. This PDF may contain scanned images. OCR is not available; upload a searchable PDF or enter the knowledge manually.");
            return preview(text);
        } catch (InvalidPasswordException exception) {
            return encrypted();
        } catch (IOException | RuntimeException exception) {
            return failed("The PDF could not be read. It may be malformed or damaged. Download the original or upload a new valid PDF.");
        }
    }

    private Extraction docx(byte[] bytes) {
        // Password-protected OOXML uses an OLE container rather than a ZIP container.
        if (isOle(bytes)) {
            try (var fileSystem = new POIFSFileSystem(new ByteArrayInputStream(bytes))) {
                if (fileSystem.getRoot().hasEntry("EncryptedPackage")) return encrypted();
            } catch (IOException | RuntimeException exception) {
                return failed("The Word container could not be read. Upload a valid, unprotected DOCX file.");
            }
            return failed("This is not a DOCX package. Save legacy Word files as DOCX before uploading.");
        }
        try {
            validateDocxBudget(bytes);
            try (var document = new XWPFDocument(new ByteArrayInputStream(bytes));
                 var extractor = new XWPFWordExtractor(document)) {
                String text = extractor.getText().replace("\u0000", "");
                if (text.isBlank()) return new Extraction("NO_TEXT", null, false,
                    "No readable text was found in this DOCX file. Image-only content needs OCR, which is not available yet.");
                return preview(text);
            }
        } catch (ExtractionLimit exception) {
            return new Extraction("LIMIT_EXCEEDED", null, false,
                "The DOCX package exceeds the extraction limits (20 MiB expanded or 1,000 ZIP entries). Upload a smaller file. The original is available for download.");
        } catch (IOException | RuntimeException exception) {
            return failed("The DOCX could not be read. It may be malformed, damaged, or blocked by ZIP safety checks. Upload a valid DOCX file.");
        }
    }

    private void validateDocxBudget(byte[] bytes) throws IOException {
        long expanded = 0;
        int count = 0;
        boolean mainDocument = false;
        boolean contentTypes = false;
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            byte[] buffer = new byte[8192];
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (++count > MAX_ZIP_ENTRIES) throw new ExtractionLimit();
                mainDocument |= entry.getName().equals("word/document.xml");
                contentTypes |= entry.getName().equals("[Content_Types].xml");
                int size;
                while ((size = zip.read(buffer)) != -1) {
                    expanded += size;
                    if (expanded > MAX_DOCX_EXPANDED_BYTES) throw new ExtractionLimit();
                }
            }
        }
        if (!mainDocument || !contentTypes) throw new IOException("Missing Word package parts");
    }

    static boolean isOle(byte[] bytes) {
        byte[] signature = {(byte) 0xd0, (byte) 0xcf, 0x11, (byte) 0xe0, (byte) 0xa1, (byte) 0xb1, 0x1a, (byte) 0xe1};
        return bytes.length >= signature.length && java.util.Arrays.equals(signature, java.util.Arrays.copyOf(bytes, signature.length));
    }

    private Extraction preview(String text) {
        text = text.replace("\u0000", "");
        int end = Math.min(PREVIEW_LIMIT, text.length());
        if (end < text.length() && Character.isHighSurrogate(text.charAt(end - 1))) end--;
        return new Extraction("TEXT_READY", text.substring(0, end), text.length() > end, null);
    }
    private Extraction encrypted() {
        return new Extraction("ENCRYPTED", null, false,
            "This document is encrypted or password-protected. Upload an unprotected copy to extract its text. The original remains downloadable.");
    }
    private Extraction failed(String message) { return new Extraction("FAILED", null, false, message); }
    private static class ExtractionLimit extends IOException {}
    private static class PreviewFull extends IOException {}

    private static class PreviewWriter extends Writer {
        private final StringBuilder text = new StringBuilder();
        @Override public void write(char[] chars, int offset, int length) throws IOException {
            int remaining = PREVIEW_LIMIT + 1 - text.length();
            text.append(chars, offset, Math.min(length, remaining));
            if (length > remaining || text.length() > PREVIEW_LIMIT) throw new PreviewFull();
        }
        String text() { return text.toString().replace("\u0000", ""); }
        @Override public void flush() {}
        @Override public void close() {}
    }
}
