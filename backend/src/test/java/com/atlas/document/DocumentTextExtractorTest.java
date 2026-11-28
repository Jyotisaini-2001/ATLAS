package com.atlas.document;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DocumentTextExtractorTest {
    private final DocumentTextExtractor extractor = new DocumentTextExtractor();

    @Test void searchableMultiPagePdfExtractsText() throws Exception {
        byte[] file = ExtractionFixtures.pdf("ATLAS local extraction verification", 2, false);
        var result = extractor.extract("PDF", file);
        assertEquals("TEXT_READY", result.status());
        assertEquals(2, result.text().split("ATLAS local extraction verification", -1).length - 1);
        assertFalse(result.truncated());
        ExtractionFixtures.export("extraction-verification.pdf", file);
    }

    @Test void docxIncludesParagraphsTablesAndHeaders() throws Exception {
        byte[] file = ExtractionFixtures.docx("ATLAS local extraction verification", true);
        var result = extractor.extract("DOCX", file);
        assertEquals("TEXT_READY", result.status());
        assertTrue(result.text().contains("ATLAS local extraction verification"));
        assertTrue(result.text().contains("Review owner"));
        assertTrue(result.text().contains("Source evidence"));
        assertTrue(result.text().contains("Verification header"));
        ExtractionFixtures.export("extraction-verification.docx", file);
    }

    @Test void emptyAndProtectedDocumentsDoNotClaimReadableText() throws Exception {
        byte[] noText = ExtractionFixtures.pdf(null, 1, false);
        assertEquals("NO_TEXT", extractor.extract("PDF", noText).status());
        ExtractionFixtures.export("no-readable-text.pdf", noText);
        var protectedPdf = extractor.extract("PDF", ExtractionFixtures.pdf("Private", 1, true));
        assertEquals("ENCRYPTED", protectedPdf.status()); assertNull(protectedPdf.text());
        try (var word = new org.apache.poi.xwpf.usermodel.XWPFDocument(); var output = new ByteArrayOutputStream()) {
            word.write(output);
            assertEquals("NO_TEXT", extractor.extract("DOCX", output.toByteArray()).status());
        }
    }

    @Test void encryptedWordIsIdentifiedWithoutAttemptingPasswordRecovery() throws Exception {
        try (var fileSystem = new org.apache.poi.poifs.filesystem.POIFSFileSystem();
             var output = new ByteArrayOutputStream()) {
            var encryption = new org.apache.poi.poifs.crypt.EncryptionInfo(org.apache.poi.poifs.crypt.EncryptionMode.agile);
            var encryptor = encryption.getEncryptor(); encryptor.confirmPassword("local-fixture-password");
            try (var encrypted = encryptor.getDataStream(fileSystem)) {
                encrypted.write(ExtractionFixtures.docx("Private fixture", false));
            }
            fileSystem.writeFilesystem(output);
            var result = extractor.extract("DOCX", output.toByteArray());
            assertEquals("ENCRYPTED", result.status()); assertNull(result.text());
        }
    }

    @Test void longPdfPreviewStopsAtTheTextLimit() throws Exception {
        var result = extractor.extract("PDF", ExtractionFixtures.pdf("word ".repeat(1500), 9, false));
        assertEquals("TEXT_READY", result.status());
        assertTrue(result.truncated()); assertEquals(50000, result.text().length());
    }

    @Test void malformedDocumentsKeepExplicitFailureStates() {
        assertEquals("FAILED", extractor.extract("PDF", "%PDF-1.4\nbroken".getBytes()).status());
        assertEquals("FAILED", extractor.extract("DOCX", new byte[]{'P', 'K', 3, 4, 0}).status());
        assertEquals("STORED", extractor.extract("XLSX", new byte[0]).status());
    }

    @Test void longDocxPreviewIsTruncatedWithoutDroppingItsStatus() throws Exception {
        var result = extractor.extract("DOCX", ExtractionFixtures.docx("word ".repeat(11000), false));
        assertEquals("TEXT_READY", result.status()); assertTrue(result.truncated());
        assertEquals(50000, result.text().length());
    }

    @Test void pdfPageAndDocxExpansionBudgetsAreEnforced() throws Exception {
        assertEquals("LIMIT_EXCEEDED", extractor.extract("PDF", ExtractionFixtures.pdf(null, 201, false)).status());
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            byte[] buffer = new byte[8192];
            for (int i = 0; i < 2561; i++) zip.write(buffer);
            zip.closeEntry();
        }
        assertEquals("LIMIT_EXCEEDED", extractor.extract("DOCX", output.toByteArray()).status());
    }
}
