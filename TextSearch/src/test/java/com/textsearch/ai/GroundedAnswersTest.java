package com.textsearch.ai;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GroundedAnswersTest {
    private AIProvider replying(String answer) {
        return new AIProvider() {
            public String embeddingModel(){ return "mock"; }
            public List<String> models(){ return List.of(); }
            public float[] embed(String input){ return new float[]{1}; }
            public String answer(String system,String prompt){ return answer; }
        };
    }
    @Test void rejectsUnknownCitationsAndEmptyRetrieval() throws Exception {
        var answers=new GroundedAnswers();
        var evidence=List.of(new SemanticSearch.Result(1,"notes","notes.txt","paging",0,.8,.5,"Semantic"));
        assertEquals(GroundedAnswers.INSUFFICIENT,answers.answer(replying("Claim [S2]"),"q","",evidence).text());
        assertEquals(GroundedAnswers.INSUFFICIENT,answers.answer(replying("Claim [S1]"),"q","",List.of()).text());
        assertEquals("Claim [S1]",answers.answer(replying("Claim [S1]"),"q","",evidence).text());
    }

    @Test void studyQuizRequiresEvidenceAndValidAnswers() throws Exception {
        String valid = """
                {"question":"Which mechanism?", "choices":["Paging","Heap","Tree","Queue"], "answer":0,
                 "explanation":"The passage describes paging.", "quote":"paging uses frames"}
                """;
        var assistant=new StudyAssistant();
        assertEquals(0,assistant.quiz(replying(valid),"paging uses frames","Beginner").answer());
        assertThrows(java.io.IOException.class,()->assistant.quiz(replying(valid),"unrelated passage","Advanced"));
        assertEquals("Operating Systems",com.textsearch.services.TopicClassifier.classify("lecture","Kernel paging and segmentation."));
    }
}
