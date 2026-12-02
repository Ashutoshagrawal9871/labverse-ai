package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.util.List;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

class ResearchPaperDocumentExporterTest {
    @Test
    void exportsManuscriptTablesAndSavedFiguresToDocx() throws Exception {
        ResearchPaperDtos.FigureData figure = new ResearchPaperDtos.FigureData(
                "Population over time",
                "Days",
                "Population",
                List.of(new ResearchPaperDtos.FigureSeries(
                        "Population",
                        List.of(new ResearchPaperDtos.FigurePoint(1, 4), new ResearchPaperDtos.FigurePoint(2, 8)))));
        ResearchPaperDtos.SourceSnapshot source = new ResearchPaperDtos.SourceSnapshot(
                ResearchPaperSourceType.POPULATION_GROWTH,
                java.util.UUID.randomUUID(),
                "Saved population run",
                1,
                null,
                "logistic-growth",
                "1.0",
                null,
                false,
                null,
                "Summary",
                "| Time | Population |\n|---|---|\n| 1 | 4 |",
                figure);
        byte[] bytes = ResearchPaperDocumentExporter.export(
                "Draft title",
                "# Results\n\nReview results.",
                List.of(source));

        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            assertEquals(1, document.getTables().size());
            assertEquals("Time", document.getTables().get(0).getRow(0).getCell(0).getText());
            assertEquals("1", document.getTables().get(0).getRow(1).getCell(0).getText());
            assertEquals(1, document.getAllPictures().size());
            assertTrue(document.getParagraphs().stream()
                    .anyMatch(paragraph -> paragraph.getText().contains("Draft title")));
        }
    }
}
