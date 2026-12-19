package com.textsearch.services;

import com.textsearch.utils.HashUtils;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.jsoup.Jsoup;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;

/**
 * Extracts plain text and metadata from supported document formats:
 * TXT, PDF, DOCX, CSV, Markdown (MD), and HTML.
 */
public final class DocumentExtractor {
    public static final Set<String> SUPPORTED_EXTENSIONS = Set.of(
            "txt", "pdf", "docx", "csv", "md", "markdown", "html", "htm",
            "json", "xml", "java", "py", "js", "ts", "sql", "c", "cpp", "h", "xlsx", "pptx",
            "png", "jpg", "jpeg", "bmp", "tif", "tiff"
    );
    private static final long MAX_FILE_SIZE_BYTES = 50L * 1024L * 1024L;

    public record ExtractedDocument(
            String fileName,
            String filePath,
            String fileType,
            long fileSize,
            String sha256,
            String body
    ) {
    }

    private DocumentExtractor() {
    }

    public static boolean isSupportedFile(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return false;
        }
        String ext = getExtension(path.getFileName().toString());
        return SUPPORTED_EXTENSIONS.contains(ext);
    }

    public static String detectFileType(Path path) {
        String ext = getExtension(path.getFileName().toString());
        return switch (ext) {
            case "txt" -> "TXT";
            case "pdf" -> "PDF";
            case "docx" -> "DOCX";
            case "csv" -> "CSV";
            case "md", "markdown" -> "MD";
            case "html", "htm" -> "HTML";
            default -> ext.isEmpty() ? "UNKNOWN" : ext.toUpperCase(Locale.ROOT);
        };
    }

    public static ExtractedDocument extract(Path path) throws IOException {
        if (path == null || !Files.exists(path)) {
            throw new IOException("File does not exist: " + path);
        }
        if (!Files.isRegularFile(path)) {
            throw new IOException("Not a regular file: " + path);
        }
        long size = Files.size(path);
        if (size == 0) {
            throw new IOException("File is empty (0 bytes).");
        }
        if (size > MAX_FILE_SIZE_BYTES) {
            throw new IOException("File exceeds maximum supported size (50 MB).");
        }

        String fileName = path.getFileName().toString();
        String fileType = detectFileType(path);
        if (!SUPPORTED_EXTENSIONS.contains(getExtension(fileName))) {
            throw new IllegalArgumentException("Unsupported file format: " + fileName);
        }

        String text = switch (fileType) {
            case "XLSX", "PPTX" -> extractOffice(path);
            case "HTML" -> extractHtml(path);
            case "PDF" -> extractPdf(path);
            case "DOCX" -> extractDocx(path);
            case "PNG", "JPG", "JPEG", "BMP", "TIF", "TIFF" -> BackendOcrService.read(path);
            default -> readTextFile(path);
        };

        if (text == null || text.isBlank()) {
            throw new IOException("No extractable text found in " + fileName);
        }

        String sha256 = HashUtils.sha256(path);
        return new ExtractedDocument(
                fileName,
                path.toAbsolutePath().normalize().toString(),
                fileType,
                size,
                sha256,
                text
        );
    }

    private static String readTextFile(Path path) throws IOException {
        try {
            return Files.readString(path, StandardCharsets.UTF_8);
        } catch (CharacterCodingException ex) {
            // Fallback for legacy Windows-1252 / ISO-8859-1 files
            byte[] bytes = Files.readAllBytes(path);
            return new String(bytes, StandardCharsets.ISO_8859_1);
        }
    }

    private static String extractOffice(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path);
             var extractor = org.apache.poi.extractor.ExtractorFactory.createExtractor(input)) {
            return extractor.getText();
        }
    }

    public static String[] fileTypeFilters() {
        return java.util.stream.Stream.concat(java.util.stream.Stream.of("All"),
                SUPPORTED_EXTENSIONS.stream().map(ext -> detectFileType(Path.of("file." + ext)))
                        .distinct().sorted()).toArray(String[]::new);
    }

    private static String extractHtml(Path path) throws IOException {
        String raw = readTextFile(path);
        var doc = Jsoup.parse(raw);
        doc.select("script, style, noscript").remove();
        String title = doc.title();
        String bodyText = doc.body() != null ? doc.body().text() : doc.text();
        if (title != null && !title.isBlank() && !bodyText.startsWith(title)) {
            return title + "\n\n" + bodyText;
        }
        return bodyText;
    }

    private static String extractPdf(Path path) throws IOException {
        try (PDDocument doc = Loader.loadPDF(path.toFile())) {
            if (doc.isEncrypted()) {
                throw new IOException("PDF is encrypted/password-protected and cannot be indexed.");
            }
            int pages = doc.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(doc);
            if (pages > 0 && (text == null || text.isBlank())) {
                int maxPages = Math.max(1,Integer.getInteger("indexora.ocr.maxPages",40));
                if(pages>maxPages) throw new IOException("Scanned PDF exceeds OCR page limit of "+maxPages);
                int dpi=Math.max(72, Math.min(Integer.getInteger("indexora.ocr.dpi",150),300));
                var renderer=new org.apache.pdfbox.rendering.PDFRenderer(doc);
                var result=new StringBuilder();
                for(int i=0;i<pages;i++) {
                    var box=doc.getPage(i).getCropBox();
                    if(box.getWidth()*box.getHeight()*dpi*dpi/(72.0*72.0)>16000000) throw new IOException("Scanned page exceeds OCR pixel limit.");
                    var page=renderer.renderImageWithDPI(i,dpi,org.apache.pdfbox.rendering.ImageType.GRAY);
                    try { result.append(BackendOcrService.recognize(page)).append('\n'); } finally { page.flush(); }
                }
                return result.toString();
            }
            return text;
        } catch (InvalidPasswordException ex) {
            throw new IOException("PDF is password-protected and cannot be read.", ex);
        } catch (IOException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IOException("Corrupted or unreadable PDF file: " + ex.getMessage(), ex);
        }
    }

    private static String extractDocx(Path path) throws IOException {
        try (InputStream in = Files.newInputStream(path);
             XWPFDocument doc = new XWPFDocument(in);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        } catch (Exception ex) {
            throw new IOException("Corrupted or invalid DOCX file: " + ex.getMessage(), ex);
        }
    }

    private static String getExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
