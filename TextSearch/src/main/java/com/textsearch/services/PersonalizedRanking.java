package com.textsearch.services;

import com.textsearch.models.*;
import com.textsearch.repositories.DocumentActivityRepository.Activity;
import java.util.*;

public final class PersonalizedRanking {
    private PersonalizedRanking() {}

    public static SearchResponse apply(SearchResponse result, Map<Long, Activity> activity, int pageSize, long now) {
        if (result.allHits().isEmpty() || activity.isEmpty()) return result;
        long started = System.nanoTime();
        var ranked = new ArrayList<>(result.allHits());
        double scale = ranked.stream().mapToDouble(SearchHit::score).map(Math::abs).max().orElse(1);
        ranked.sort(Comparator.comparingDouble((SearchHit hit) -> hit.score()
                + Math.max(scale, 0.0001) * bonus(activity.get(hit.document().id()), now)).reversed());
        int start = Math.min(ranked.size(), (result.currentPage() - 1) * pageSize);
        int end = Math.min(ranked.size(), start + pageSize);
        return new SearchResponse(List.copyOf(ranked.subList(start, end)), List.copyOf(ranked), result.totalMatches(),
                result.totalOccurrences(), result.currentPage(), result.totalPages(),
                result.executionTimeMs() + (System.nanoTime() - started) / 1e6, result.spellingSuggestions(), result.errorMessage());
    }

    private static double bonus(Activity state, long now) {
        if (state == null) return 0;
        double days = Math.max(0, now - state.openedAt()) / 86_400_000.0;
        return (state.favorite() ? 0.12 : 0) + (state.openCount() > 0 ? 0.05 / (1 + days) : 0)
                + Math.min(state.openCount(), 10) * 0.003;
    }
}
