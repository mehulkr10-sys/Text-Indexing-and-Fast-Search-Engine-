package com.textsearch.services;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;

public final class BackendOcrService {
    private BackendOcrService() {}
    public static String read(Path image) throws IOException {
        try(var input=ImageIO.createImageInputStream(image.toFile())) {
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext()) throw new IOException("Unreadable image.");
            var reader=readers.next();
            try {
                reader.setInput(input);
                if((long)reader.getWidth(0)*reader.getHeight(0)>16000000) throw new IOException("OCR image exceeds 16 megapixels.");
                return recognize(reader.read(0));
            } finally { reader.dispose(); }
        }
    }
    public static String recognize(BufferedImage image) throws IOException {
        var gray=new BufferedImage(image.getWidth(),image.getHeight(),BufferedImage.TYPE_BYTE_GRAY);
        var graphics=gray.createGraphics();
        try { graphics.drawImage(image,0,0,null); } finally { graphics.dispose(); }
        new java.awt.image.RescaleOp(1.15f,-12f,null).filter(gray,gray);
        Path directory=Files.createTempDirectory("indexora-ocr-");
        Path input=directory.resolve("page.png"), output=directory.resolve("result.txt");
        Process process=null;
        try {
            ImageIO.write(gray,"png",input.toFile());
            String language=System.getProperty("indexora.ocr.language","eng");
            try {
                process=new ProcessBuilder(System.getProperty("indexora.ocr.executable","tesseract"),input.toString(),
                        directory.resolve("result").toString(),"-l",language).redirectError(ProcessBuilder.Redirect.DISCARD)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            } catch(IOException unavailable) { throw new IOException("Install Tesseract and add it to PATH to index scanned pages.",unavailable); }
            if(!process.waitFor(90,TimeUnit.SECONDS)) throw new IOException("OCR exceeded 90 seconds for a page.");
            if(process.exitValue()!=0 || !Files.isRegularFile(output)) throw new IOException("Tesseract failed. Check installed language data for "+language);
            return Files.readString(output);
        } catch(InterruptedException stopped) {
            Thread.currentThread().interrupt(); throw new IOException("OCR stopped",stopped);
        } finally {
            if(process!=null && process.isAlive()) process.destroyForcibly();
            Files.deleteIfExists(input); Files.deleteIfExists(output); Files.deleteIfExists(directory);
        }
    }
}
