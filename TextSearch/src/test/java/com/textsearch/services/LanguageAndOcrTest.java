package com.textsearch.services;

import com.textsearch.engine.TextPreprocessor;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LanguageAndOcrTest {
    @Test void retainsHindiVowelSignsAndRejectsDamagedImages(@TempDir Path dir) throws Exception {
        assertEquals(List.of("हिंदी","किताब"),new TextPreprocessor(false,false).rawTokens("हिंदी किताब"));
        Path bad=Files.writeString(dir.resolve("scan.png"),"damaged");
        assertThrows(java.io.IOException.class,()->DocumentExtractor.extract(bad));
    }
}
