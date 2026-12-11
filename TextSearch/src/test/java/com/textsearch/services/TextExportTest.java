package com.textsearch.services;

import java.nio.file.*;
import org.apache.pdfbox.Loader;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TextExportTest {
    @Test void exportsReadableDocxAndPaginatedPdf(@TempDir Path folder) throws Exception {
        String text = "Search evidence\nआभासी स्मृति";
        Path docx = folder.resolve("answer.docx");
        TextExport.write(docx, text);
        try (var document = new XWPFDocument(Files.newInputStream(docx))) {
            assertEquals("आभासी स्मृति", document.getParagraphs().get(1).getText());
        }
        Path pdf = folder.resolve("answer.pdf");
        TextExport.write(pdf, (text + "\n").repeat(50));
        try (var document = Loader.loadPDF(pdf.toFile())) {
            assertTrue(document.getNumberOfPages() > 1);
        }
        assertThrows(FileAlreadyExistsException.class, () -> TextExport.write(pdf, text));
    }
}
