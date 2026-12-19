package com.textsearch.services;

import com.textsearch.controllers.BackendAppController;
import com.textsearch.models.SearchMode;
import com.textsearch.models.SearchQueryOptions;
import com.textsearch.models.SearchResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocumentServiceAndBenchmarkTest {

    @Test
    void extractsMultipleFormatsDetectsDuplicatesAndHandlesInvalidFiles(@TempDir Path tempDir) throws Exception {
        Path txt = tempDir.resolve("notes.txt");
        Files.writeString(txt, "Java search engine with inverted index");

        Path dupTxt = tempDir.resolve("notes_copy.txt");
        Files.writeString(dupTxt, "Java search engine with inverted index");

        Path md = tempDir.resolve("guide.md");
        Files.writeString(md, "# Binary Search Tree\nTries support fast autocomplete.");

        Path html = tempDir.resolve("page.html");
        Files.writeString(html, "<html><head><title>Web Page</title><script>alert(1)</script></head><body><p>TCP IP routing</p></body></html>");

        Path pdf = tempDir.resolve("sample.pdf");
        try (PDDocument pd = new PDDocument()) {
            PDPage page = new PDPage();
            pd.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(pd, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("PDFBox extraction works reliably");
                cs.endText();
            }
            pd.save(pdf.toFile());
        }

        Path docx = tempDir.resolve("doc.docx");
        try (XWPFDocument xwpf = new XWPFDocument(); OutputStream out = Files.newOutputStream(docx)) {
            var p = xwpf.createParagraph();
            p.createRun().setText("Apache POI DOCX extraction test");
            xwpf.write(out);
        }

        Path emptyFile = tempDir.resolve("empty.txt");
        Files.writeString(emptyFile, "");

        Path unsupported = tempDir.resolve("image.png");
        Files.writeString(unsupported, "not a png");

        try (BackendAppController controller = new BackendAppController(tempDir.resolve("app.db"))) {
            BackendDocumentService.ImportReport report = controller.getDocumentService().importPaths(
                    List.of(txt, dupTxt, md, html, pdf, docx, emptyFile, unsupported), true);

            assertEquals(5, report.importedCount());
            assertEquals(1, report.duplicateCount()); // dupTxt rejected via SHA-256
            assertEquals(2, report.failedCount());    // emptyFile & unsupported

            SearchResponse pdfHit = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("pdfbox", SearchMode.ALL_WORDS), true);
            assertEquals(1, pdfHit.totalMatches());

            SearchResponse htmlHit = controller.getSearchService().executeSearch(
                    SearchQueryOptions.defaults("alert", SearchMode.ALL_WORDS), false);
            assertEquals(0, htmlHit.totalMatches()); // script tag stripped

            // Benchmark suite runs cleanly without errors
            BackendBenchmarkService.SuiteReport bench = controller.getBenchmarkService().runSuite("java", "inverted index", 100);
            assertEquals(100, bench.documentCount());
            assertEquals(9, bench.results().size());
            var phraseCounts = bench.results().stream().filter(result -> result.category().equals("Exact Phrase Matching"))
                    .map(result -> result.matchesFound()).distinct().toList();
            assertEquals(1, phraseCounts.size(), "Phrase algorithms must find the same number of occurrences");
        }
    }
}
