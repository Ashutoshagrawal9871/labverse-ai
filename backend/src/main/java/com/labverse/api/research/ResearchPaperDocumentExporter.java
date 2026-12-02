package com.labverse.api.research;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.apache.poi.util.Units;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

final class ResearchPaperDocumentExporter {
    private ResearchPaperDocumentExporter() {
    }

    static byte[] export(
            String title,
            String markdown,
            List<ResearchPaperDtos.SourceSnapshot> sources) throws IOException, InvalidFormatException {
        try (XWPFDocument document = new XWPFDocument();
                ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            XWPFParagraph titleParagraph = document.createParagraph();
            titleParagraph.setStyle("Title");
            appendInline(titleParagraph, title, false);

            List<String> lines = List.of(markdown.split("\\R", -1));
            int index = 0;
            while (index < lines.size()) {
                String line = lines.get(index).trim();
                if (line.isEmpty()) {
                    index++;
                    continue;
                }
                if (isTableStart(lines, index)) {
                    index = appendTable(document, lines, index);
                    continue;
                }
                XWPFParagraph paragraph = document.createParagraph();
                if (line.startsWith("### ")) {
                    paragraph.setStyle("Heading3");
                    appendInline(paragraph, line.substring(4), false);
                } else if (line.startsWith("## ")) {
                    paragraph.setStyle("Heading1");
                    appendInline(paragraph, line.substring(3), false);
                } else if (line.startsWith("# ")) {
                    paragraph.setStyle("Heading1");
                    appendInline(paragraph, line.substring(2), false);
                } else if (line.startsWith("> ")) {
                    paragraph.setStyle("Quote");
                    appendInline(paragraph, line.substring(2), false);
                } else if (line.startsWith("- ") || line.startsWith("* ")) {
                    paragraph.setStyle("ListParagraph");
                    appendInline(paragraph, "\u2022 " + line.substring(2), false);
                } else {
                    appendInline(paragraph, line, false);
                }
                index++;
            }

            if (!sources.isEmpty()) {
                XWPFParagraph dataHeading = document.createParagraph();
                dataHeading.setStyle("Heading1");
                dataHeading.createRun().setText("Saved source data");
                for (ResearchPaperDtos.SourceSnapshot source : sources) {
                    XWPFParagraph sourceHeading = document.createParagraph();
                    sourceHeading.setStyle("Heading2");
                    appendInline(sourceHeading, source.label(), false);
                    XWPFParagraph provenance = document.createParagraph();
                    appendInline(provenance, sourceDetails(source), false);
                    XWPFParagraph summary = document.createParagraph();
                    appendInline(summary, source.resultSummary(), false);
                    appendMarkdownTable(document, source.tableMarkdown());
                    if (source.figure() != null) {
                        XWPFParagraph caption = document.createParagraph();
                        appendInline(caption, source.figure().title(), true);
                        byte[] image = ResearchPaperChartRenderer.render(source.figure());
                        if (image.length > 0) {
                            XWPFParagraph chartParagraph = document.createParagraph();
                            chartParagraph.setAlignment(org.apache.poi.xwpf.usermodel.ParagraphAlignment.CENTER);
                            chartParagraph.createRun().addPicture(
                                    new ByteArrayInputStream(image),
                                    Document.PICTURE_TYPE_PNG,
                                    "figure.png",
                                    Units.toEMU(6.0),
                                    Units.toEMU(3.0));
                        }
                    }
                }
            }
            document.write(output);
            return output.toByteArray();
        }
    }

    private static int appendTable(XWPFDocument document, List<String> lines, int index) {
        List<String> headers = splitTableRow(lines.get(index++));
        index++;
        XWPFTable table = document.createTable(1, headers.size());
        fillRow(table.getRow(0), headers, headers.size(), true);
        while (index < lines.size() && lines.get(index).contains("|")) {
            List<String> cells = splitTableRow(lines.get(index++));
            XWPFTableRow row = table.createRow();
            fillRow(row, cells, headers.size(), false);
        }
        return index;
    }

    private static void appendMarkdownTable(XWPFDocument document, String markdown) {
        List<String> lines = List.of(markdown.split("\\R", -1));
        int index = 0;
        while (index < lines.size()) {
            if (isTableStart(lines, index)) {
                index = appendTable(document, lines, index);
            } else {
                String line = lines.get(index++).trim();
                if (!line.isEmpty()) {
                    XWPFParagraph paragraph = document.createParagraph();
                    appendInline(paragraph, line, false);
                }
            }
        }
    }

    private static String sourceDetails(ResearchPaperDtos.SourceSnapshot source) {
        String provider = source.providerKey() == null ? "" : "Provider " + source.providerKey() + "; ";
        String savedAt = source.createdAt() == null ? "unknown" : source.createdAt().toString();
        return "Source revision " + source.sourceRevision() + "; run " + source.runId()
                + "; saved " + savedAt + "; " + provider
                + "model " + source.modelKey()
                + (source.modelVersion() == null ? "" : " version " + source.modelVersion())
                + (source.adapterVersion() == null ? "" : " adapter " + source.adapterVersion())
                + (source.synthetic() ? "; synthetic data only." : "; simulation output.");
    }

    private static void fillRow(XWPFTableRow row, List<String> cells, int columnCount, boolean header) {
        for (int index = 0; index < columnCount; index++) {
            String value = index < cells.size() ? cells.get(index) : "";
            row.getCell(index).setText(stripInlineMarkdown(value));
            if (header) row.getCell(index).getParagraphs().get(0).getRuns().get(0).setBold(true);
        }
    }

    private static boolean isTableStart(List<String> lines, int index) {
        return index + 1 < lines.size()
                && lines.get(index).contains("|")
                && lines.get(index + 1).matches("\\s*\\|?\\s*:?-+:?\\s*(\\|\\s*:?-+:?\\s*)+\\|?\\s*");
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

    private static void appendInline(XWPFParagraph paragraph, String text, boolean bold) {
        String[] parts = text.split("\\*\\*", -1);
        for (int index = 0; index < parts.length; index++) {
            XWPFRun run = paragraph.createRun();
            run.setBold(bold || index % 2 == 1);
            run.setText(parts[index]);
        }
    }

    private static String stripInlineMarkdown(String text) {
        return text.replace("**", "").replace("`", "");
    }
}
