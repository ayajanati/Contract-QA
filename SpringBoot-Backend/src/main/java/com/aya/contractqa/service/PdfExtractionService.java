package com.aya.contractqa.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfExtractionService {

    public record PageText(int pageNumber, String text) {}

    public List<PageText> extract(byte[] pdfBytes) throws IOException {

        List<PageText> pages = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(pdfBytes)) {

            PDFTextStripper stripper = new PDFTextStripper();

            int totalPages = document.getNumberOfPages();

            for (int page = 1; page <= totalPages; page++) {

                stripper.setStartPage(page);
                stripper.setEndPage(page);

                String text = stripper.getText(document).trim();

                if (!text.isBlank()) {
                    pages.add(new PageText(page, text));
                }
            }
        }

        if (pages.isEmpty()) {
            throw new IllegalArgumentException(
                    "No extractable text was found in this PDF. " +
                            "Scanned PDFs are not supported in this version."
            );
        }

        return pages;
    }
}