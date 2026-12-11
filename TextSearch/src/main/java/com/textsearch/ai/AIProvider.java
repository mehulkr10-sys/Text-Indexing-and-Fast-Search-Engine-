package com.textsearch.ai;

import java.io.IOException;
import java.util.List;

public interface AIProvider {
    List<String> models() throws IOException, InterruptedException;
    String answer(String system, String prompt) throws IOException, InterruptedException;
    float[] embed(String input) throws IOException, InterruptedException;
    String embeddingModel();
}
