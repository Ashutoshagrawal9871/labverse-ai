package com.labverse.api.research;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ResearchPaperLatexExporterTest {
    @Test
    void exportsMarkdownHeadingsAndTablesAsLatex() {
        String latex = ResearchPaperLatexExporter.export(
                "A & B",
                "# Results\n\n| Time | Value |\n|---|---|\n| 1 | 12.5 |\n");

        assertTrue(latex.contains("\\title{A \\& B}"));
        assertTrue(latex.contains("\\section*{Results}"));
        assertTrue(latex.contains("\\begin{tabular}{|l|l|}"));
        assertTrue(latex.contains("Time & Value \\\\"));
        assertTrue(latex.contains("1 & 12.5 \\\\"));
    }

    @Test
    void escapesLatexSpecialCharactersInManuscriptText() {
        String latex = ResearchPaperLatexExporter.export("Draft", "A_B is 50% & $10.");

        assertTrue(latex.contains("A\\_B is 50\\% \\& \\$10."));
    }

    @Test
    void includesSavedSourcePlotsInLatexOutput() {
        ResearchPaperDtos.FigureData figure = new ResearchPaperDtos.FigureData(
                "Population over time",
                "Days",
                "Population",
                List.of(new ResearchPaperDtos.FigureSeries(
                        "Observed values",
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

        String latex = ResearchPaperLatexExporter.export("Draft", "Results", List.of(source));

        assertTrue(latex.contains("\\usepackage{pgfplots}"));
        assertTrue(latex.contains("Time & Population \\\\"));
        assertTrue(latex.contains("1 & 4 \\\\"));
        assertTrue(latex.contains("\\addplot coordinates {(1.0000000,4.0000000)(2.0000000,8.0000000)};"));
        assertTrue(latex.contains("\\caption{Population over time}"));
    }
}
