package com.textsearch.services;

import com.textsearch.models.DocumentRecord;
import com.textsearch.utils.HashUtils;
import java.awt.Color;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/** Resolves a cited excerpt against the original PDF text layer without changing its bytes. */
public final class PdfCitationPreview {
    public record Page(int number, BufferedImage image, java.awt.Rectangle highlight) {}
    private record Match(int page, List<TextPosition> glyphs) {}

    private PdfCitationPreview() {}

    public static Optional<Page> render(DocumentRecord source, String excerpt) throws IOException {
        if (!"PDF".equalsIgnoreCase(source.fileType()) || source.filePath() == null) return Optional.empty();
        String needle = normalized(excerpt.strip().replaceFirst("^\\.\\.\\.", "").replaceFirst("\\.\\.\\.$", ""));
        if (needle.isEmpty()) return Optional.empty();
        Path path = Path.of(source.filePath());
        if (!Files.isRegularFile(path) || Files.size(path) > 50L * 1024 * 1024
                || !HashUtils.sha256(path).equalsIgnoreCase(source.sha256())) return Optional.empty();
        try (var document = Loader.loadPDF(path.toFile())) {
            var stripper = new PassageStripper(needle);
            stripper.getText(document);
            if (stripper.matches.size() != 1) return Optional.empty();
            var match = stripper.matches.get(0);
            var page = document.getPage(match.page - 1);
            var crop = page.getCropBox();
            float size = Math.max(crop.getWidth(), crop.getHeight());
            if (!Float.isFinite(size) || size <= 0) return Optional.empty();
            float scale = Math.min(2f, 1600f / size);
            BufferedImage rendered = new PDFRenderer(document).renderImage(match.page - 1, scale);
            var graphics = rendered.createGraphics();
            Rectangle2D bounds = null;
            try {
                graphics.scale(scale, scale);
                graphics.setColor(new Color(255, 194, 0, 100));
                for (var glyph : match.glyphs) {
                    float height = glyph.getHeight();
                    var box = new Rectangle2D.Float(glyph.getX(), glyph.getY() - height, glyph.getWidth(), height * 1.15f);
                    graphics.fill(box);
                    bounds = bounds == null ? box : bounds.createUnion(box);
                }
            } finally {
                graphics.dispose();
            }
            var highlight = java.awt.geom.AffineTransform.getScaleInstance(scale, scale)
                    .createTransformedShape(bounds).getBounds();
            return Optional.of(new Page(match.page, rendered, highlight));
        }
    }

    private static String normalized(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("(?U)\\s+", "");
    }

    private static final class PassageStripper extends PDFTextStripper {
        private final String needle;
        private final StringBuilder text = new StringBuilder();
        private final List<TextPosition> glyphs = new ArrayList<>();
        private final List<Match> matches = new ArrayList<>(2);

        PassageStripper(String needle) throws IOException {
            this.needle = needle;
            setSortByPosition(true);
        }

        @Override protected void writeString(String value, List<TextPosition> positions) {
            for (var glyph : positions) {
                String characters = normalized(glyph.getUnicode());
                text.append(characters);
                for (int index = 0; index < characters.length(); index++) glyphs.add(glyph);
            }
        }

        @Override protected void endPage(org.apache.pdfbox.pdmodel.PDPage page) throws IOException {
            for (int at = text.indexOf(needle); at >= 0 && matches.size() < 2; at = text.indexOf(needle, at + 1)) {
                var positions = new java.util.LinkedHashSet<>(glyphs.subList(at, at + needle.length()));
                matches.add(new Match(getCurrentPageNo(), List.copyOf(positions)));
            }
            text.setLength(0);
            glyphs.clear();
            super.endPage(page);
        }
    }
}
