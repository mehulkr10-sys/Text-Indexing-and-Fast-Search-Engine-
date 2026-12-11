package com.textsearch.services;

import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AdditionalFormatsTest {
    @TempDir Path directory;

    @Test void readsSpreadsheetCells() throws Exception {
        Path path = directory.resolve("inventory.xlsx");
        try (var book = new XSSFWorkbook(); var output = Files.newOutputStream(path)) {
            book.createSheet("Inventory").createRow(0).createCell(0).setCellValue("Microscope");
            book.write(output);
        }
        assertTrue(DocumentExtractor.extract(path).body().contains("Microscope"));
    }

    @Test void readsSlideText() throws Exception {
        Path path = directory.resolve("lecture.pptx");
        try (var deck = new XMLSlideShow(); var output = Files.newOutputStream(path)) {
            deck.createSlide().createTextBox().setText("Paging and segmentation");
            deck.write(output);
        }
        assertTrue(DocumentExtractor.extract(path).body().contains("Paging and segmentation"));
    }

    @Test void importsStructuredTextAndSourceFiles() throws Exception {
        for (var ext : java.util.List.of("json", "xml", "java", "py", "js", "ts", "sql", "c", "cpp", "h")) {
            Path path = Files.writeString(directory.resolve("example." + ext), "unicode नमस्ते");
            assertTrue(DocumentExtractor.isSupportedFile(path));
            assertEquals("unicode नमस्ते", DocumentExtractor.extract(path).body());
        }
    }
}
