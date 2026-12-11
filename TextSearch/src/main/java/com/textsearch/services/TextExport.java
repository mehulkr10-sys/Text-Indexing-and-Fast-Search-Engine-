package com.textsearch.services;

import java.awt.*;
import java.awt.font.LineBreakMeasurer;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.AttributedString;
import java.util.Locale;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

public final class TextExport {
    private TextExport() {}

    public static void write(Path path, String text) throws IOException {
        String filename = path.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!filename.matches(".*\\.(pdf|docx|md|txt)$")) throw new IOException("Choose a .txt, .md, .pdf or .docx filename.");
        try (var output = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW)) {
            if (filename.endsWith(".pdf")) writePdf(output, text);
            else if (filename.endsWith(".docx")) {
                try (var document = new XWPFDocument()) {
                    for (String line : text.split("\\R", -1)) document.createParagraph().createRun().setText(line);
                    document.write(output);
                }
            } else output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void writePdf(OutputStream output, String text) throws IOException {
        try (var document = new PDDocument()) {
            var image = new BufferedImage(1224, 1584, BufferedImage.TYPE_BYTE_GRAY);
            var graphics = image.createGraphics();
            try {
                clear(graphics, image);
                graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                var font = new Font(Font.SANS_SERIF, Font.PLAIN, 24);
                float baseline = 108;
                for (String paragraph : text.split("\\R", -1)) {
                    var attributed = new AttributedString(paragraph.isEmpty() ? " " : paragraph.replace('\t', ' '));
                    attributed.addAttribute(java.awt.font.TextAttribute.FONT, font);
                    var iterator = attributed.getIterator();
                    var lines = new LineBreakMeasurer(iterator, graphics.getFontRenderContext());
                    while (lines.getPosition() < iterator.getEndIndex()) {
                        if (baseline > 1490) {
                            addPage(document, image);
                            clear(graphics, image);
                            baseline = 108;
                        }
                        lines.nextLayout(1050).draw(graphics, 84, baseline);
                        baseline += 34;
                    }
                }
                addPage(document, image);
                document.save(output);
            } finally {
                graphics.dispose();
                image.flush();
            }
        }
    }

    private static void clear(Graphics2D graphics, BufferedImage image) {
        graphics.setColor(Color.WHITE);
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.setColor(Color.BLACK);
    }

    private static void addPage(PDDocument document, BufferedImage image) throws IOException {
        var page = new PDPage(PDRectangle.LETTER);
        document.addPage(page);
        try (var content = new PDPageContentStream(document, page)) {
            content.drawImage(LosslessFactory.createFromImage(document, image), 0, 0, 612, 792);
        }
    }
}
