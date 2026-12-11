package com.textsearch.ai;

import java.io.IOException;
import java.util.List;

public interface AIProvider {
    List<String> models() throws IOException, InterruptedException;
    String answer(String system, String prompt) throws IOException, InterruptedException;
    default String streamAnswer(String system, String prompt, java.util.function.Consumer<String> onText)
            throws IOException, InterruptedException {
        String answer = answer(system, prompt);
        onText.accept(answer);
        return answer;
    }
    float[] embed(String input) throws IOException, InterruptedException;
    String embeddingModel();
    default String embeddingRevision() throws IOException, InterruptedException { return embeddingModel(); }
}
