package com.textsearch.services;

import com.textsearch.engine.TextPreprocessor;
import java.util.*;

public final class TopicClassifier {
    private static final Map<String,List<String>> TOPICS=Map.ofEntries(
            Map.entry("Operating Systems", List.of("paging","kernel","scheduler","segmentation","deadlock")),
            Map.entry("Programming", List.of("compiler","python","java","function","syntax")),
            Map.entry("Data Structures", List.of("trie","heap","queue","hashmap","tree")),
            Map.entry("Artificial Intelligence", List.of("embedding","neural","inference","transformer","training")),
            Map.entry("Computer Science", List.of("network","protocol","database","processor","algorithm")),
            Map.entry("Mathematics", List.of("theorem","matrix","integral","derivative","algebra")),
            Map.entry("Science", List.of("experiment","molecule","physics","chemistry","biology")),
            Map.entry("Business", List.of("supply","marketing","customer","enterprise","inventory")),
            Map.entry("Finance", List.of("interest","portfolio","equity","dividend","revenue")),
            Map.entry("Education", List.of("course","lesson","teaching","student","curriculum")),
            Map.entry("Research", List.of("hypothesis","methodology","findings","abstract","study")));
    public static String classify(String name,String body) {
        String sample=name+" "+body.substring(0,Math.min(16000,body.length()));
        var tokens=new HashSet<>(new TextPreprocessor(false,false).rawTokens(sample));
        String best="General"; long highest=0;
        for(var entry:new TreeMap<>(TOPICS).entrySet()) {
            long count=entry.getValue().stream().filter(tokens::contains).count();
            if(count>highest) { highest=count; best=entry.getKey(); }
        }
        return best;
    }
}
