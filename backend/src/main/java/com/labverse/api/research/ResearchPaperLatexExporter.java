package com.labverse.api.research;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class ResearchPaperLatexExporter {
    private ResearchPaperLatexExporter() {
    }

    static String export(
            String title,
            String markdown,
            List<ResearchPaperDtos.SourceSnapshot> sources) {
        List<String> lines = List.of(markdown.split("\\R", -1));
        StringBuilder latex = new StringBuilder()
                .append("\\documentclass{article}\n")
                .append("\\usepackage[margin=1in]{geometry}\n")
                .append("\\usepackage[T1]{fontenc}\n")
                .append("\\usepackage{pgfplots}\n")
                .append("\\pgfplotsset{compat=1.18}\n")
                .append("\\begin{document}\n")
                .append("\\title{").append(escape(title)).append("}\n")
                .append("\\maketitle\n");

        int index = 0;
        while (index < lines.size()) {
            String line = lines.get(index).trim();
            if (line.isEmpty()) {
                index++;
                continue;
            }
            if (isTableStart(lines, index)) {
                index = appendTable(latex, lines, index);
                continue;
            }
            if (line.startsWith("# ")) {
                latex.append("\\section*{").append(escape(line.substring(2))).append("}\n");
            } else if (line.startsWith("## ")) {
                latex.append("\\section*{").append(escape(line.substring(3))).append("}\n");
            } else if (line.startsWith("### ")) {
                latex.append("\\subsection*{").append(escape(line.substring(4))).append("}\n");
            } else {
                String paragraph = line.startsWith("> ") ? line.substring(2) : line;
                latex.append(inlineMarkdown(paragraph)).append("\n\n");
            }
            index++;
        }

        if (!sources.isEmpty()) {
            latex.append("\\section*{Saved source data}\n");
            for (ResearchPaperDtos.SourceSnapshot source : sources) {
                latex.append("\\subsection*{").append(escape(source.label())).append("}\n")
                        .append("\\noindent\\textit{Source revision ")
                        .append(source.sourceRevision()).append("; run ")
                        .append(source.runId()).append("; saved ")
                        .append(source.createdAt() == null ? "unknown" : source.createdAt().toString())
                        .append("; ");
                if (source.providerKey() != null) {
                    latex.append("provider ").append(escape(source.providerKey())).append("; ");
                }
                latex.append("model ").append(escape(source.modelKey()));
                if (source.modelVersion() != null) {
                    latex.append(" version ").append(escape(source.modelVersion()));
                }
                if (source.adapterVersion() != null) {
                    latex.append(" adapter ").append(escape(source.adapterVersion()));
                }
                latex.append(source.synthetic() ? "; synthetic data only.}\n\n" : "; simulation output.}\n\n")
                        .append(inlineMarkdown(source.resultSummary())).append("\n\n");
                appendMarkdownTable(latex, source.tableMarkdown());
                if (source.figure() != null) appendFigure(latex, source.figure());
            }
        }
        return latex.append("\\end{document}\n").toString();
    }

    static String export(String title, String markdown) {
        return export(title, markdown, List.of());
    }

    private static void appendMarkdownTable(StringBuilder latex, String markdown) {
        List<String> lines = List.of(markdown.split("\\R", -1));
        int index = 0;
        while (index < lines.size()) {
            if (isTableStart(lines, index)) {
                index = appendTable(latex, lines, index);
            } else {
                String line = lines.get(index++).trim();
                if (!line.isEmpty()) latex.append(inlineMarkdown(line)).append("\n\n");
            }
        }
    }

    private static void appendFigure(StringBuilder latex, ResearchPaperDtos.FigureData figure) {
        boolean hasPoints = figure.series() != null && figure.series().stream()
                .filter(series -> series.points() != null)
                .flatMap(series -> series.points().stream())
                .anyMatch(point -> Double.isFinite(point.x()) && Double.isFinite(point.y()));
        if (!hasPoints) return;

        latex.append("\\begin{figure}[ht]\n\\centering\n")
                .append("\\begin{tikzpicture}\n\\begin{axis}[xlabel={")
                .append(escape(figure.xAxisLabel()))
                .append("},ylabel={")
                .append(escape(figure.yAxisLabel()))
                .append("},title={")
                .append(escape(figure.title()))
                .append("},legend pos=north west]\n");
        for (ResearchPaperDtos.FigureSeries series : figure.series()) {
            if (series.points() == null) continue;
            latex.append("\\addplot coordinates {");
            for (ResearchPaperDtos.FigurePoint point : series.points()) {
                if (!Double.isFinite(point.x()) || !Double.isFinite(point.y())) continue;
                latex.append("(").append(format(point.x())).append(",")
                        .append(format(point.y())).append(")");
            }
            latex.append("};\n\\addlegendentry{").append(escape(series.name())).append("}\n");
        }
        latex.append("\\end{axis}\n\\end{tikzpicture}\n\\caption{")
                .append(escape(figure.title()))
                .append("}\n\\end{figure}\n");
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.8g", value);
    }

    private static boolean isTableStart(List<String> lines, int index) {
        return index + 1 < lines.size()
                && lines.get(index).contains("|")
                && lines.get(index + 1).matches("\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?\\s*");
    }

    private static int appendTable(StringBuilder latex, List<String> lines, int index) {
        List<String> headers = splitTableRow(lines.get(index++));
        index++;
        latex.append("\\begin{center}\n\\begin{tabular}{");
        for (int column = 0; column < headers.size(); column++) latex.append("|l");
        latex.append("|}\\hline\n");
        appendTableCells(latex, headers);
        latex.append("\\hline\n");
        while (index < lines.size() && lines.get(index).contains("|")) {
            appendTableCells(latex, splitTableRow(lines.get(index++)));
            latex.append("\\hline\n");
        }
        latex.append("\\end{tabular}\n\\end{center}\n");
        return index;
    }

    private static List<String> splitTableRow(String line) {
        String trimmed = line.trim();
        if (trimmed.startsWith("|")) trimmed = trimmed.substring(1);
        if (trimmed.endsWith("|")) trimmed = trimmed.substring(0, trimmed.length() - 1);
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean escaped = false;
        for (int index = 0; index < trimmed.length(); index++) {
            char current = trimmed.charAt(index);
            if (current == '|' && !escaped) {
                cells.add(cell.toString().trim().replace("\\|", "|"));
                cell.setLength(0);
            } else {
                cell.append(current);
            }
            escaped = current == '\\' && !escaped;
            if (current != '\\') escaped = false;
        }
        cells.add(cell.toString().trim().replace("\\|", "|"));
        return cells;
    }

    private static void appendTableCells(StringBuilder latex, List<String> cells) {
        for (int index = 0; index < cells.size(); index++) {
            if (index > 0) latex.append(" & ");
            latex.append(inlineMarkdown(cells.get(index)));
        }
        latex.append(" \\\\\n");
    }

    private static String escape(String text) {
        StringBuilder escaped = new StringBuilder(text.length());
        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            switch (character) {
                case '\\' -> escaped.append("\\textbackslash{}");
                case '&' -> escaped.append("\\&");
                case '%' -> escaped.append("\\%");
                case '$' -> escaped.append("\\$");
                case '#' -> escaped.append("\\#");
                case '_' -> escaped.append("\\_");
                case '{' -> escaped.append("\\{");
                case '}' -> escaped.append("\\}");
                case '~' -> escaped.append("\\textasciitilde{}");
                case '^' -> escaped.append("\\textasciicircum{}");
                default -> escaped.append(character);
            }
        }
        return escaped.toString();
    }

    private static String inlineMarkdown(String text) {
        StringBuilder output = new StringBuilder();
        String[] boldParts = text.split("\\*\\*", -1);
        if (boldParts.length % 2 == 0) return escape(text);
        for (int boldIndex = 0; boldIndex < boldParts.length; boldIndex++) {
            boolean bold = boldIndex % 2 == 1;
            if (bold) output.append("\\textbf{");
            String[] codeParts = boldParts[boldIndex].split("`", -1);
            if (codeParts.length % 2 == 0) {
                output.append(escape(boldParts[boldIndex]));
            } else {
                for (int codeIndex = 0; codeIndex < codeParts.length; codeIndex++) {
                    boolean code = codeIndex % 2 == 1;
                    if (code) output.append("\\texttt{");
                    output.append(escape(codeParts[codeIndex]));
                    if (code) output.append('}');
                }
            }
            if (bold) output.append('}');
        }
        return output.toString();
    }
}
