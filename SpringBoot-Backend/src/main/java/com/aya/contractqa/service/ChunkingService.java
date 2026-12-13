package com.aya.contractqa.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChunkingService {

    private static final int CHUNK_SIZE = 1800;
    private static final int OVERLAP = 250;

    public record TextChunk(
            String content,
            int pageNumber,
            int chunkIndex
    ) {}

    public List<TextChunk> split(
            List<PdfExtractionService.PageText> pages) {

        List<TextChunk> chunks = new ArrayList<>();

        for (PdfExtractionService.PageText page : pages) {

            String text = page.text();
            int start = 0;
            int index = 0;

            while (start < text.length()) {

                int end = Math.min(
                        start + CHUNK_SIZE,
                        text.length()
                );

                // Prefer ending at a word boundary
                if (end < text.length()) {
                    int boundary = text.lastIndexOf(' ', end);

                    if (boundary > start) {
                        end = boundary;
                    }
                }

                String content = text.substring(start, end).trim();

                if (!content.isBlank()) {
                    chunks.add(
                            new TextChunk(
                                    content,
                                    page.pageNumber(),
                                    index++
                            )
                    );
                }

                if (end >= text.length()) {
                    break;
                }

                start = Math.max(end - OVERLAP, start + 1);
            }
        }

        return chunks;
    }
}