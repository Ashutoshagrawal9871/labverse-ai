package com.labverse.api.research;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import javax.imageio.ImageIO;

final class ResearchPaperChartRenderer {
    private static final int WIDTH = 900;
    private static final int HEIGHT = 460;
    private static final int LEFT = 90;
    private static final int RIGHT = 50;
    private static final int TOP = 55;
    private static final int BOTTOM = 85;
    private static final Color[] SERIES_COLORS = {
        new Color(34, 91, 73),
        new Color(202, 92, 63),
        new Color(61, 110, 169),
        new Color(153, 114, 55)
    };

    private ResearchPaperChartRenderer() {
    }

    static byte[] render(ResearchPaperDtos.FigureData figure) throws IOException {
        if (figure.series() == null || figure.series().isEmpty()
                || figure.series().stream().allMatch(series -> series.points() == null || series.points().isEmpty())) {
            return new byte[0];
        }

        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, WIDTH, HEIGHT);
            drawChart(graphics, figure);
        } finally {
            graphics.dispose();
        }
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        }
    }

    private static void drawChart(Graphics2D graphics, ResearchPaperDtos.FigureData figure) {
        List<ResearchPaperDtos.FigurePoint> points = figure.series().stream()
                .filter(series -> series.points() != null)
                .flatMap(series -> series.points().stream())
                .filter(point -> Double.isFinite(point.x()) && Double.isFinite(point.y()))
                .toList();
        if (points.isEmpty()) return;

        double xMinimum = points.stream().mapToDouble(ResearchPaperDtos.FigurePoint::x).min().orElse(0.0);
        double xMaximum = points.stream().mapToDouble(ResearchPaperDtos.FigurePoint::x).max().orElse(1.0);
        double yMinimum = points.stream().mapToDouble(ResearchPaperDtos.FigurePoint::y).min().orElse(0.0);
        double yMaximum = points.stream().mapToDouble(ResearchPaperDtos.FigurePoint::y).max().orElse(1.0);
        double xPadding = xMaximum == xMinimum ? Math.max(Math.abs(xMinimum) * 0.05, 1.0) : (xMaximum - xMinimum) * 0.03;
        double yPadding = yMaximum == yMinimum ? Math.max(Math.abs(yMinimum) * 0.05, 1.0) : (yMaximum - yMinimum) * 0.08;
        xMinimum -= xPadding;
        xMaximum += xPadding;
        yMinimum -= yPadding;
        yMaximum += yPadding;

        int plotWidth = WIDTH - LEFT - RIGHT;
        int plotHeight = HEIGHT - TOP - BOTTOM;
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        graphics.setColor(new Color(55, 65, 81));
        graphics.drawString(figure.title(), LEFT, 28);
        graphics.setStroke(new BasicStroke(1.0f));
        for (int tick = 0; tick <= 4; tick++) {
            int y = TOP + plotHeight * tick / 4;
            double value = yMaximum - (yMaximum - yMinimum) * tick / 4.0;
            graphics.setColor(new Color(229, 231, 235));
            graphics.drawLine(LEFT, y, LEFT + plotWidth, y);
            graphics.setColor(new Color(75, 85, 99));
            graphics.drawString(format(value), 12, y + 4);
        }
        graphics.setColor(new Color(75, 85, 99));
        graphics.drawLine(LEFT, TOP, LEFT, TOP + plotHeight);
        graphics.drawLine(LEFT, TOP + plotHeight, LEFT + plotWidth, TOP + plotHeight);
        graphics.drawString(format(xMinimum), LEFT, TOP + plotHeight + 20);
        graphics.drawString(format(xMaximum), LEFT + plotWidth - 35, TOP + plotHeight + 20);
        graphics.drawString(figure.xAxisLabel(), LEFT + plotWidth / 2 - 60, HEIGHT - 18);
        graphics.rotate(-Math.PI / 2);
        graphics.drawString(figure.yAxisLabel(), -(TOP + plotHeight / 2 + 60), 22);
        graphics.rotate(Math.PI / 2);

        for (int seriesIndex = 0; seriesIndex < figure.series().size(); seriesIndex++) {
            ResearchPaperDtos.FigureSeries series = figure.series().get(seriesIndex);
            if (series.points() == null) continue;
            graphics.setColor(SERIES_COLORS[seriesIndex % SERIES_COLORS.length]);
            graphics.setStroke(new BasicStroke(2.2f));
            ResearchPaperDtos.FigurePoint previous = null;
            for (ResearchPaperDtos.FigurePoint point : series.points()) {
                if (!Double.isFinite(point.x()) || !Double.isFinite(point.y())) continue;
                int x = LEFT + (int) Math.round((point.x() - xMinimum) / (xMaximum - xMinimum) * plotWidth);
                int y = TOP + plotHeight
                        - (int) Math.round((point.y() - yMinimum) / (yMaximum - yMinimum) * plotHeight);
                graphics.fillOval(x - 3, y - 3, 6, 6);
                if (previous != null) {
                    int previousX = LEFT
                            + (int) Math.round((previous.x() - xMinimum) / (xMaximum - xMinimum) * plotWidth);
                    int previousY = TOP + plotHeight
                            - (int) Math.round((previous.y() - yMinimum) / (yMaximum - yMinimum) * plotHeight);
                    graphics.drawLine(previousX, previousY, x, y);
                }
                previous = point;
            }
            int legendY = TOP + 18 * seriesIndex;
            graphics.drawLine(LEFT + plotWidth - 180, legendY, LEFT + plotWidth - 160, legendY);
            graphics.drawString(series.name(), LEFT + plotWidth - 152, legendY + 5);
        }
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.3g", value);
    }
}
