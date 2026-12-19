package com.textsearch.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.textsearch.ai.AIProvider;
import com.textsearch.controllers.BackendAppController;
import com.textsearch.utils.HashUtils;
import java.net.http.*;
import java.nio.file.*;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PdfCitationPreviewTest {
    @Test void browserAnswerOpensHighlightedOriginalPage(@TempDir Path folder) throws Exception {
        Path pdf = folder.resolve("field-notes.pdf");
        try (var document = new PDDocument()) {
            writePage(document, "This earlier sheet lists general equipment and emergency procedures.");
            writePage(document, "The team recorded morning air pressure and temperatures here.",
                    "The wind was steady along the surveyed eastern coastline today.",
                    "The calibration beacon verified the radio antenna.",
                    "Technicians inspected the cable junction and signed their report.",
                    "The final log records bearings, tide observations and field notes.");
            document.save(pdf.toFile());
        }
        String hash = HashUtils.sha256(pdf);
        try (var app = new BackendAppController(folder.resolve("index.db"));
             var browser = new BackendBrowserServer(app, () -> new AIProvider() {
                 public String embeddingModel() { return "fixture"; }
                 public List<String> models() { return List.of(); }
                 public float[] embed(String text) { return new float[]{1}; }
                 public String answer(String system, String prompt) { return "The antenna was verified [S1]."; }
             })) {
            assertEquals(1, app.getDocumentService().importPaths(List.of(pdf), true).importedCount());
            var client = HttpClient.newHttpClient();
            var answer = client.send(post(browser, "/ask", "{\"question\":\"beacon\"}"), HttpResponse.BodyHandlers.ofString());
            assertEquals(200, answer.statusCode());
            var citation = new ObjectMapper().readTree(answer.body()).at("/sources/0");
            assertEquals("[S1]", citation.path("label").asText());
            assertTrue(citation.path("passage").asText().contains("calibration beacon"));
            String body = new ObjectMapper().writeValueAsString(Map.of("id", citation.path("id").asLong(),
                    "passage", citation.path("passage").asText()));
            var unauthorized = HttpRequest.newBuilder(browser.address().resolve("/pdf-citation"))
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            assertEquals(403, client.send(unauthorized, HttpResponse.BodyHandlers.discarding()).statusCode());
            var preview = client.send(post(browser, "/pdf-citation", body), HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, preview.statusCode());
            assertEquals("2", preview.headers().firstValue("X-Indexora-Page").orElseThrow());
            var image = ImageIO.read(new java.io.ByteArrayInputStream(preview.body()));
            int highlighted = 0;
            for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
                int rgb = image.getRGB(x, y);
                if (((rgb >> 16) & 255) - (rgb & 255) > 50) highlighted++;
            }
            assertTrue(highlighted > 500, "Rendered original page must contain a visible colored highlight");
            assertEquals(hash, HashUtils.sha256(pdf));
            var invalid = client.send(post(browser, "/pdf-citation",
                    "{\"id\":" + citation.path("id").asLong() + ",\"passage\":\"not printed in the file\"}"),
                    HttpResponse.BodyHandlers.discarding());
            assertEquals(404, invalid.statusCode());
        }
    }

    private static HttpRequest post(BackendBrowserServer browser, String path, String body) {
        return HttpRequest.newBuilder(browser.address().resolve(path))
                .header("X-Indexora-Token", browser.address().getFragment())
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private static void writePage(PDDocument document, String... lines) throws Exception {
        var page = new PDPage();
        document.addPage(page);
        try (var text = new PDPageContentStream(document, page)) {
            text.beginText();
            text.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
            text.setLeading(18);
            text.newLineAtOffset(45, 690);
            for (String line : lines) {
                text.showText(line);
                text.newLine();
            }
            text.endText();
        }
    }
}
