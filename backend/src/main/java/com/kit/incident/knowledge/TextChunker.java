package com.kit.incident.knowledge;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Splits text into word-bounded chunks (~500-800 tokens) with a small overlap.
 */
@Component
public class TextChunker {

    private final int maxWords;
    private final int overlapWords;

    public TextChunker(@Value("${app.rag.chunk-max-words:450}") int maxWords,
                       @Value("${app.rag.chunk-overlap-words:60}") int overlapWords) {
        this.maxWords = Math.max(50, maxWords);
        this.overlapWords = Math.max(0, Math.min(overlapWords, this.maxWords / 2));
    }

    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String[] words = text.trim().split("\\s+");
        if (words.length <= maxWords) {
            return List.of(String.join(" ", words));
        }

        List<String> chunks = new ArrayList<>();
        int step = Math.max(1, maxWords - overlapWords);
        for (int start = 0; start < words.length; start += step) {
            int end = Math.min(words.length, start + maxWords);
            chunks.add(String.join(" ", Arrays.copyOfRange(words, start, end)));
            if (end == words.length) {
                break;
            }
        }
        return chunks;
    }
}
