package com.atlas.document;

import java.io.*;
import java.nio.file.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.encryption.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

final class ExtractionFixtures {
    static byte[] pdf(String text, int pages, boolean encrypted) throws Exception {
        try (var document = new PDDocument(); var output = new ByteArrayOutputStream()) {
            for (int i = 0; i < pages; i++) {
                var page = new PDPage(); document.addPage(page);
                if (text != null) {
                    try (var stream = new PDPageContentStream(document, page)) {
                        stream.beginText(); stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                        stream.newLineAtOffset(50, 750); stream.showText(text); stream.endText();
                    }
                }
            }
            if (encrypted) {
                var protection = new StandardProtectionPolicy("owner-test-password", "reader-test-password", new AccessPermission());
                protection.setEncryptionKeyLength(128); document.protect(protection);
            }
            document.save(output); return output.toByteArray();
        }
    }

    static byte[] docx(String text, boolean table) throws Exception {
        try (var document = new XWPFDocument(); var output = new ByteArrayOutputStream()) {
            document.createParagraph().createRun().setText(text);
            document.createParagraph().createRun().setText("Local verification only, not a company policy.");
            if (table) {
                var row = document.createTable(1, 2).getRow(0);
                row.getCell(0).setText("Review owner"); row.getCell(1).setText("Source evidence");
            }
            document.createHeader(org.apache.poi.wp.usermodel.HeaderFooterType.DEFAULT)
                .createParagraph().createRun().setText("Verification header");
            document.write(output); return output.toByteArray();
        }
    }

    static void export(String fileName, byte[] bytes) throws Exception {
        String directory = System.getProperty("atlas.fixtureDirectory");
        if (directory != null) {
            var path = Path.of(directory); Files.createDirectories(path); Files.write(path.resolve(fileName), bytes);
        }
    }
}
