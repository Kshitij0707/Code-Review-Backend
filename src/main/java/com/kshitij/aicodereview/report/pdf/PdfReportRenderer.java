package com.kshitij.aicodereview.report.pdf;

import com.kshitij.aicodereview.documentation.model.DocumentationScope;
import com.kshitij.aicodereview.review.dto.ReviewDetailsResponse;
import com.kshitij.aicodereview.review.dto.ReviewDocumentationResponse;
import com.kshitij.aicodereview.review.dto.ReviewEngineResponse;
import com.kshitij.aicodereview.review.dto.ReviewIssueResponse;
import com.kshitij.aicodereview.review.entity.Review;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

/** Renders the enterprise PDF report for a completed review. */
public class PdfReportRenderer {

    private static final float MARGIN = 42f;
    private static final float CONTENT_WIDTH = PDRectangle.A4.getWidth() - (MARGIN * 2);
    private static final float TOP = 790f;
    private static final float FOOTER_Y = 24f;
    private static final float FINDING_TOP_PADDING = 16f;
    private static final float FINDING_BOTTOM_PADDING = 12f;
    private static final float MIN_FINDING_HEIGHT = 72f;
    private static final float MAX_FINDING_HEIGHT = TOP - (FOOTER_Y + 28f);

    private static final float[] NAVY = {0.055f, 0.145f, 0.255f};
    private static final float[] BLUE = {0.12f, 0.36f, 0.70f};
    private static final float[] INK = {0.12f, 0.16f, 0.22f};
    private static final float[] MUTED = {0.42f, 0.47f, 0.55f};
    private static final float[] BORDER = {0.82f, 0.86f, 0.91f};
    private static final float[] PANEL = {0.97f, 0.98f, 0.99f};
    private static final float[] GREEN = {0.18f, 0.55f, 0.38f};
    private static final float[] AMBER = {0.82f, 0.56f, 0.12f};
    private static final float[] RED = {0.80f, 0.25f, 0.28f};

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm z", Locale.ENGLISH)
                    .withZone(ZoneId.systemDefault());

    private final PDDocument document = new PDDocument();
    private PDPage page;
    private PDPageContentStream stream;
    private int pageNumber;
    private float y;

    private final PDType1Font regular;
    private final PDType1Font bold;

    public PdfReportRenderer() {
        regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
        bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
    }

    public byte[] render(ReviewDetailsResponse review) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            drawCover(review);
            drawExecutiveSummary(review);
            drawStaticAnalysis(review);
            drawFindings(review);
            drawComplexity(review);
            drawDocumentation(review);
            closeCurrentPage();
            document.save(output);
            document.close();
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Could not generate the PDF report", exception);
        }
    }

    private void drawCover(ReviewDetailsResponse review) throws IOException {
        startPage(false);

        stream.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
        stream.addRect(0, 610, PDRectangle.A4.getWidth(), 232);
        stream.fill();

        stream.setNonStrokingColor(0.30f, 0.55f, 0.88f);
        stream.addRect(MARGIN, 775, 72, 5);
        stream.fill();

        drawText(bold, 12, 1, 1, 1, 1, MARGIN, 746, "AI CODE REVIEW");
        drawWrappedText(bold, 30, 36, new float[]{1, 1, 1}, MARGIN, 690,
                safe(review.title()), CONTENT_WIDTH);
        y = 666;
        drawStatusBadge(review.status().name(), 190, y, statusColor(review.status()), true);

        y = 600;
        drawFieldCard("REPORT ID", String.valueOf(review.id()), MARGIN, y, 318);
        drawFieldCard("OVERALL STATUS", String.valueOf(review.status()), MARGIN + 328, y, 183);

        y -= 88;
        drawFieldCard("CREATED", formatInstant(review.createdAt()), MARGIN, y, 318);
        drawFieldCard("COMPLETED", review.completedAt() == null ? "Unavailable" : formatInstant(review.completedAt()),
                MARGIN + 328, y, 183);

        y -= 102;
        if (review.sourceRepositoryUrl() != null && !review.sourceRepositoryUrl().isBlank()) {
            drawSubheading("Repository");
            drawWrappedText(regular, 10, 14, INK, MARGIN, y,
                    safe(review.sourceRepositoryUrl()), CONTENT_WIDTH);
        }

        y -= 40;
        drawWrappedText(regular, 9, 13, MUTED, MARGIN, y,
                "Confidential software engineering assessment generated by AI Code Review.", CONTENT_WIDTH);
        closeCurrentPage();
    }

    private void drawExecutiveSummary(ReviewDetailsResponse review) throws IOException {
        startOrContinueSection("Executive Summary");

        ReviewDetailsResponse.ComplexityMetrics metrics = review.complexity();
        int totalLines = metrics == null ? 0 : metrics.totalLinesOfCode();
        Integer totalClasses = metrics == null ? null : metrics.totalClasses();
        Integer totalMethods = metrics == null ? null : metrics.totalMethods();
        int totalFiles = metrics == null ? review.files().size() : metrics.totalFiles();
        double complexity = metrics == null || metrics.cyclomaticComplexity() == null
                ? -1 : metrics.cyclomaticComplexity();

        drawMetricCards(List.of(
                new Metric("Analyzed files", String.valueOf(totalFiles), "SOURCE"),
                new Metric("Lines of code", String.valueOf(totalLines), "SIZE"),
                new Metric("Classes", metricValue(totalClasses), "STRUCTURE"),
                new Metric("Methods", metricValue(totalMethods), "CALLABLES"),
                new Metric("Cyclomatic complexity", complexity < 0 ? "Unavailable" : String.valueOf((int) complexity), "COMPLEXITY"),
                new Metric("Findings", String.valueOf(review.issues().size()), "RESULT")));

        ensureHeight(75);
        drawSubheading("Overall assessment");
        drawWrappedText(regular, 10, 15, INK, MARGIN, y,
                assessmentText(review), CONTENT_WIDTH);
        y -= 14;
        if (review.failureReason() != null && !review.failureReason().isBlank()) {
            drawInfoPanel("Processing note", review.failureReason(), AMBER);
        }
    }

    private void drawStaticAnalysis(ReviewDetailsResponse review) throws IOException {
        startOrContinueSection("Static Analysis Results");

        if (review.engines().isEmpty()) {
            drawInfoPanel("Engine status", "No engine execution results are available.", MUTED);
            return;
        }

        for (ReviewEngineResponse engine : review.engines()) {
            ensureHeight(58);
            float cardY = y - 48;
            drawCard(MARGIN, cardY, CONTENT_WIDTH, 48);
            drawStatusBadge(engine.status().name(), MARGIN + 12, cardY + 17,
                    statusColor(engine.status()), false);
            drawText(bold, 11, 13, INK, MARGIN + 112, cardY + 30, safe(engine.engine()));
            String message = engine.message() == null || engine.message().isBlank()
                    ? statusMessage(engine.status()) : engine.message();
            float messageWidth = CONTENT_WIDTH - 132;
            y = cardY + 30;
            y = drawWrappedText(regular, 8.5f, 11, MUTED, MARGIN + 112, y - 12,
                    safe(message), messageWidth);
            y = cardY - 10;
        }
    }

    private void drawFindings(ReviewDetailsResponse review) throws IOException {
        startOrContinueSection("Code Review Findings");

        if (review.issues().isEmpty()) {
            drawInfoPanel("Findings", "No code review findings were reported.", GREEN);
            return;
        }

        Map<String, List<ReviewIssueResponse>> grouped = new LinkedHashMap<>();
        for (String severity : List.of("CRITICAL", "HIGH", "MEDIUM", "LOW", "INFO")) {
            grouped.put(severity, new ArrayList<>());
        }
        grouped.put("OTHER", new ArrayList<>());
        for (ReviewIssueResponse issue : review.issues()) {
            String severity = issue.severity() == null ? "OTHER" : issue.severity().toUpperCase(Locale.ENGLISH);
            grouped.computeIfAbsent(severity, ignored -> new ArrayList<>()).add(issue);
        }

        for (Map.Entry<String, List<ReviewIssueResponse>> entry : grouped.entrySet()) {
            if (entry.getValue().isEmpty()) continue;
            ensureHeight(38);
            drawSubheading(entry.getKey() + " (" + entry.getValue().size() + ")");

            for (ReviewIssueResponse issue : entry.getValue()) {
                List<String> details = new ArrayList<>();
                details.add("Source: " + safe(issue.source()));
                details.add("Category: " + safe(issue.category()));
                if (issue.file() != null) details.add("File: " + issue.file());
                if (issue.lineNumber() != null) details.add("Line: " + issue.lineNumber());

                float titleX = MARGIN + 118;
                List<FindingLine> lines = new ArrayList<>();
                appendFindingLines(lines, wrapText(safe(issue.title()), CONTENT_WIDTH - 128, bold, 10.5f),
                        bold, 10.5f, 13, INK, titleX, 0);
                appendFindingLines(lines,
                        wrapText(String.join("  |  ", details), CONTENT_WIDTH - 128, regular, 8.5f),
                        regular, 8.5f, 11, MUTED, titleX, 4);
                appendFindingLines(lines, wrapText(safe(issue.description()), CONTENT_WIDTH - 24, regular, 9),
                        regular, 9, 12, INK, MARGIN + 12, 10);

                if (issue.suggestion() != null && !issue.suggestion().isBlank()) {
                    lines.add(new FindingLine("Suggested correction", bold, 8.5f, 11,
                            BLUE, MARGIN + 12, 7, true));
                    appendFindingLines(lines,
                            wrapText(safe(issue.suggestion()), CONTENT_WIDTH - 24, regular, 9),
                            regular, 9, 12, INK, MARGIN + 12, 2);
                }

                drawFindingCard(issue, lines);
            }
        }
    }

    private void appendFindingLines(List<FindingLine> target, List<String> textLines,
                                    PDType1Font font, float fontSize, float leading,
                                    float[] color, float x, float firstGap) {
        for (int i = 0; i < textLines.size(); i++) {
            target.add(new FindingLine(textLines.get(i), font, fontSize, leading, color, x,
                    i == 0 ? firstGap : 0, false));
        }
    }

    private void drawFindingCard(ReviewIssueResponse issue, List<FindingLine> lines) throws IOException {
        float height = findingHeight(lines);
        if (height <= MAX_FINDING_HEIGHT) {
            ensureHeight(Math.min(height + 18, MAX_FINDING_HEIGHT));
            drawFindingPanel(issue, lines, 0, lines.size(), height, false);
            y -= 14;
            return;
        }

        // Start oversized findings at the top of a page when the current page is already in use.
        if (y < TOP - 40) newPage();
        int nextLine = 0;
        while (nextLine < lines.size()) {
            float availableHeight = Math.min(y - (FOOTER_Y + 28), MAX_FINDING_HEIGHT);
            if (availableHeight < MIN_FINDING_HEIGHT + 13) {
                newPage();
                availableHeight = MAX_FINDING_HEIGHT;
            }

            int endLine = nextLine;
            float contentHeight = 0;
            while (endLine < lines.size()) {
                FindingLine line = lines.get(endLine);
                float nextHeight = line.gapBefore() + line.leading();
                if (line.keepWithNext() && endLine + 1 < lines.size()) {
                    FindingLine following = lines.get(endLine + 1);
                    nextHeight += following.gapBefore() + following.leading();
                }
                float candidate = findingHeight(contentHeight + nextHeight, nextLine > 0);
                if (candidate > availableHeight) break;
                contentHeight += line.gapBefore() + line.leading();
                endLine++;
            }

            if (endLine == nextLine) {
                newPage();
                continue;
            }

            float panelHeight = findingHeight(contentHeight, nextLine > 0);
            drawFindingPanel(issue, lines, nextLine, endLine, panelHeight, nextLine > 0);
            nextLine = endLine;
            if (nextLine < lines.size()) newPage();
            else y -= 14;
        }
    }

    private float findingHeight(List<FindingLine> lines) {
        float contentHeight = 0;
        for (FindingLine line : lines) {
            contentHeight += line.gapBefore() + line.leading();
        }
        return findingHeight(contentHeight);
    }

    private float findingHeight(float contentHeight) {
        return findingHeight(contentHeight, false);
    }

    private float findingHeight(float contentHeight, boolean continued) {
        return Math.max(MIN_FINDING_HEIGHT,
                FINDING_TOP_PADDING + (continued ? 14 : 0) + contentHeight + FINDING_BOTTOM_PADDING);
    }

    private void drawFindingPanel(ReviewIssueResponse issue, List<FindingLine> lines,
                                  int start, int end, float panelHeight, boolean continued) throws IOException {
        float panelTop = y;
        float panelBottom = panelTop - panelHeight;
        drawCard(MARGIN, panelBottom, CONTENT_WIDTH, panelHeight);

        if (start == 0) {
            drawStatusBadge(issue.severity() == null ? "INFO" : issue.severity().toUpperCase(Locale.ENGLISH),
                    MARGIN + 10, panelTop - 24, severityColor(issue.severity()), false);
        } else if (continued) {
            drawText(bold, 8, 10, MUTED, PDRectangle.A4.getWidth() - MARGIN - 78,
                    panelTop - 14, "Continued");
        }

        float textY = panelTop - FINDING_TOP_PADDING - (continued ? 14 : 0);
        for (int i = start; i < end; i++) {
            FindingLine line = lines.get(i);
            textY -= line.gapBefore();
            drawText(line.font(), line.fontSize(), line.leading(), line.color(), line.x(), textY, line.text());
            textY -= line.leading();
        }
        y = panelBottom;
    }

    private void drawComplexity(ReviewDetailsResponse review) throws IOException {
        startOrContinueSection("Complexity Metrics");

        ReviewDetailsResponse.ComplexityMetrics metrics = review.complexity();
        if (metrics == null) {
            drawInfoPanel("Complexity", "No complexity report is available.", MUTED);
        } else {
            drawMetricCards(List.of(
                    new Metric("Cyclomatic complexity", metricValue(metrics.cyclomaticComplexity()), "TOTAL"),
                    new Metric("Average method length", metricValue(metrics.averageMethodLength()), "LINES"),
                    new Metric("Maintainability index", metricValue(metrics.maintainabilityIndex()), "INDEX"),
                    new Metric("Classes", metricValue(metrics.totalClasses()), "TOTAL"),
                    new Metric("Methods", metricValue(metrics.totalMethods()), "TOTAL"),
                    new Metric("Lines of code", metricValue(metrics.totalLinesOfCode()), "TOTAL")));

            ensureHeight(24);
            drawSubheading("Per-file metrics");
            drawFileMetricsTable(review);
        }
    }

    private void drawDocumentation(ReviewDetailsResponse review) throws IOException {
        startOrContinueSection("Generated Documentation");

        if (review.documentation().isEmpty()) {
            drawInfoPanel("Documentation", "No generated documentation is available.", MUTED);
            return;
        }

        List<ReviewDocumentationResponse> projects = review.documentation().stream()
                .filter(document -> document.scope() == DocumentationScope.PROJECT).toList();
        List<ReviewDocumentationResponse> types = review.documentation().stream()
                .filter(document -> document.scope() == DocumentationScope.TYPE)
                .sorted(Comparator.comparing(document -> safe(document.symbol()))).toList();
        List<ReviewDocumentationResponse> callables = review.documentation().stream()
                .filter(document -> document.scope() == DocumentationScope.CALLABLE)
                .sorted(Comparator.comparing(document -> safe(document.symbol()))).toList();

        if (!projects.isEmpty()) {
            drawSubheading("Project Overview");
            for (ReviewDocumentationResponse document : projects) {
                drawDocumentationBlock(null, null, document.content(), false);
            }
        }

        if (!types.isEmpty()) {
            drawSubheading("Type Documentation");
            for (ReviewDocumentationResponse document : types) {
                drawDocumentationBlock(document.symbol(), document.file(), document.content(), false);
            }
        }

        if (!callables.isEmpty()) {
            drawSubheading("Callable Documentation");
            Map<String, List<ReviewDocumentationResponse>> grouped = new LinkedHashMap<>();
            for (ReviewDocumentationResponse document : callables) {
                String declaringClass = declaringClass(document.symbol(), document.file());
                grouped.computeIfAbsent(declaringClass, ignored -> new ArrayList<>()).add(document);
            }
            for (Map.Entry<String, List<ReviewDocumentationResponse>> entry : grouped.entrySet()) {
                ensureHeight(36);
                drawSubheading(entry.getKey());
                for (ReviewDocumentationResponse document : entry.getValue()) {
                    drawDocumentationBlock(document.symbol(), document.file(), document.content(), true);
                }
            }
        }
    }

    private void drawDocumentationBlock(String symbol, String file, String content, boolean callable) throws IOException {
        ensureHeight(110);

        float top = y;
        String cleaned = stripJavadoc(content);
        DocumentationParts parts = splitDocumentation(cleaned);
        List<String> descriptionLines = wrapText(parts.description(), CONTENT_WIDTH - 52, regular, 9.5f);
        List<String> paramLines = parts.params().stream()
                .flatMap(param -> wrapText("- " + param, CONTENT_WIDTH - 52, regular, 8.5f).stream())
                .toList();
        List<String> returnLines = parts.returns().stream()
                .flatMap(ret -> wrapText("- " + ret, CONTENT_WIDTH - 52, regular, 8.5f).stream())
                .toList();

        int lines = descriptionLines.size() + paramLines.size() + returnLines.size();
        float height = Math.max(72, 54 + lines * 12f);

        ensureHeight(height + 18);
        top = y;
        float blockY = y - height;
        drawCard(MARGIN, blockY, CONTENT_WIDTH, height);

        if (symbol != null) {
            drawText(bold, callable ? 10 : 11, 12, INK, MARGIN + 12, top - 22,
                    safe(symbol));
        }
        if (file != null) {
            drawText(regular, 8, 10, MUTED, MARGIN + 12, top - 38,
                    "Source: " + safe(file));
        }

        y = top - (symbol == null ? 22 : file == null ? 40 : 50);
        y = drawLines(regular, 9.5f, 12, INK, MARGIN + 12, y,
                descriptionLines, CONTENT_WIDTH - 24);

        if (!paramLines.isEmpty()) {
            y -= 5;
            y = drawTextAndAdvance(bold, 8.5f, 11, BLUE, MARGIN + 12, y, "Parameters");
            y = drawLines(regular, 8.5f, 11, INK, MARGIN + 14, y,
                    paramLines, CONTENT_WIDTH - 28);
        }
        if (!returnLines.isEmpty()) {
            y -= 5;
            y = drawTextAndAdvance(bold, 8.5f, 11, BLUE, MARGIN + 12, y, "Returns");
            y = drawLines(regular, 8.5f, 11, INK, MARGIN + 14, y,
                    returnLines, CONTENT_WIDTH - 28);
        }
        y = blockY - 14;
    }

    private void drawFileMetricsTable(ReviewDetailsResponse review) throws IOException {
        float rowHeight = 24;
        String[] headers = {"File", "LOC", "Classes", "Methods", "Cyclomatic"};
        float[] widths = {235, 55, 70, 70, 80};

        ensureHeight(rowHeight + 10);
        float headerY = y - rowHeight;
        stream.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
        stream.addRect(MARGIN, headerY, CONTENT_WIDTH, rowHeight);
        stream.fill();
        float x = MARGIN;
        for (int i = 0; i < headers.length; i++) {
            drawText(bold, 8.5f, 10, 1, 1, 1, x + 7, headerY + 8, headers[i]);
            x += widths[i];
        }
        y = headerY - 2;

        for (var file : review.files()) {
            List<String> pathLines = wrapText(safe(file.relativePath()), widths[0] - 14, regular, 8);
            float dynamicRowHeight = Math.max(rowHeight, 10 + pathLines.size() * 9);
            ensureHeight(dynamicRowHeight + 4);
            float rowY = y - dynamicRowHeight;
            stream.setNonStrokingColor(PANEL[0], PANEL[1], PANEL[2]);
            stream.addRect(MARGIN, rowY, CONTENT_WIDTH, dynamicRowHeight);
            stream.fill();
            stream.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
            stream.addRect(MARGIN, rowY, CONTENT_WIDTH, dynamicRowHeight);
            stream.stroke();

            float textY = rowY + dynamicRowHeight - 10;
            drawLines(regular, 8, 9, INK, MARGIN + 7, textY,
                    pathLines, widths[0] - 14);

            x = MARGIN + widths[0];
            drawText(regular, 8, 9, INK, x + 7, rowY + dynamicRowHeight - 13,
                    String.valueOf(file.linesOfCode()));
            x += widths[1];
            drawText(regular, 8, 9, INK, x + 7, rowY + dynamicRowHeight - 13,
                    metricValue(file.classCount()));
            x += widths[2];
            drawText(regular, 8, 9, INK, x + 7, rowY + dynamicRowHeight - 13,
                    metricValue(file.methodCount()));
            x += widths[3];
            drawText(regular, 8, 9, INK, x + 7, rowY + dynamicRowHeight - 13,
                    metricValue(file.cyclomaticComplexity()));
            y = rowY - 2;
        }
    }

    private void startOrContinueSection(String title) throws IOException {
        ensureHeight(48);
        drawSectionHeading(title);
    }

    private void drawSectionHeading(String title) throws IOException {
        ensureHeight(54);
        stream.setNonStrokingColor(BLUE[0], BLUE[1], BLUE[2]);
        stream.addRect(MARGIN, y - 5, 4, 27);
        stream.fill();
        drawText(bold, 8, 10, 1, 1, 1, MARGIN + 14, y - 1, title);
        y -= 38;
    }

    private void drawSubheading(String title) throws IOException {
        ensureHeight(32);
        drawText(bold, 11.5f, 14, NAVY, MARGIN, y, title);
        y -= 23;
    }

    private void drawMetricCards(List<Metric> metrics) throws IOException {
        float gap = 10;
        float cardWidth = (CONTENT_WIDTH - (gap * 2)) / 3;
        for (int i = 0; i < metrics.size(); i++) {
            if (i % 3 == 0) {
                ensureHeight(78);
                y -= 68;
            }
            float cardX = MARGIN + (i % 3) * (cardWidth + gap);
            float cardY = y;
            drawCard(cardX, cardY, cardWidth, 58);
            drawText(bold, 8, 10, MUTED, cardX + 10, cardY + 40, metrics.get(i).label().toUpperCase(Locale.ENGLISH));
            drawWrappedText(bold, 16, 18, NAVY, cardX + 10, cardY + 20,
                    metrics.get(i).value(), cardWidth - 20);
            if (i % 3 == 2) y -= 10;
        }
        y -= 12;
    }

    private record Metric(String label, String value, String suffix) {}

    private record FindingLine(String text, PDType1Font font, float fontSize, float leading,
                               float[] color, float x, float gapBefore, boolean keepWithNext) {}

    private void drawFieldCard(String label, String value, float x, float yPosition, float width) throws IOException {
        drawCard(x, yPosition - 58, width, 58);
        drawText(bold, 8, 10, MUTED, x + 12, yPosition - 18, label);
        drawWrappedText(bold, 10.5f, 12, INK, x + 12, yPosition - 38,
                value, width - 24);
    }

    private void drawCard(float x, float yPosition, float width, float height) throws IOException {
        stream.setNonStrokingColor(1, 1, 1);
        stream.addRect(x, yPosition, width, height);
        stream.fill();
        stream.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
        stream.setLineWidth(0.6f);
        stream.addRect(x, yPosition, width, height);
        stream.stroke();
    }

    private void drawInfoPanel(String title, String message, float[] accent) throws IOException {
        List<String> messageLines = wrapText(safe(message), CONTENT_WIDTH - 48, regular, 9);
        float height = 46 + messageLines.size() * 12;
        ensureHeight(height + 12);
        float panelY = y - height;
        drawCard(MARGIN, panelY, CONTENT_WIDTH, height);
        stream.setNonStrokingColor(accent[0], accent[1], accent[2]);
        stream.addRect(MARGIN, panelY, 4, height);
        stream.fill();
        y = y - 18;
        y = drawTextAndAdvance(bold, 9.5f, 12, NAVY, MARGIN + 14, y, title);
        y = drawLines(regular, 9, 12, INK, MARGIN + 14, y,
                messageLines, CONTENT_WIDTH - 28);
        y = panelY - 12;
    }

    private void drawStatusBadge(String status, float x, float yPosition, float[] color, boolean large) throws IOException {
        String label = status == null ? "UNKNOWN" : status.toUpperCase(Locale.ENGLISH);
        float width = Math.max(large ? 86 : 70, label.length() * (large ? 7 : 6.2f) + 20);
        stream.setNonStrokingColor(color[0], color[1], color[2]);
        stream.addRect(x, yPosition - 10, width, 20);
        stream.fill();
        drawText(bold, large ? 8.5f : 8, 10, 1, 1, 1,
                x + 10, yPosition - 3, label);
    }

    private void ensureHeight(float required) throws IOException {
        if (stream == null) {
            startPage(true);
        }
        if (y - required < FOOTER_Y + 28) {
            newPage();
        }
    }

    private void newPage() throws IOException {
        closeCurrentPage();
        startPage(true);
    }

    private void startPage(boolean withHeader) throws IOException {
        if (stream != null) return;
        page = new PDPage(PDRectangle.A4);
        document.addPage(page);
        pageNumber++;
        stream = new PDPageContentStream(document, page);
        y = TOP;
        if (withHeader) {
            stream.setNonStrokingColor(NAVY[0], NAVY[1], NAVY[2]);
            stream.addRect(0, 820, PDRectangle.A4.getWidth(), 22);
            stream.fill();
            drawText(bold, 8, 10, 1, 1, 1, MARGIN, 826, "AI CODE REVIEW REPORT");
            y = 790;
        }
    }

    private void closeCurrentPage() throws IOException {
        if (stream == null) return;
        drawFooter();
        stream.close();
        stream = null;
    }

    private void drawFooter() throws IOException {
        stream.setStrokingColor(BORDER[0], BORDER[1], BORDER[2]);
        stream.setLineWidth(0.5f);
        stream.moveTo(MARGIN, FOOTER_Y + 12);
        stream.lineTo(PDRectangle.A4.getWidth() - MARGIN, FOOTER_Y + 12);
        stream.stroke();
        drawText(regular, 8, 10, MUTED, MARGIN, FOOTER_Y,
                "AI Code Review Report");
        drawText(regular, 8, 10, MUTED,
                PDRectangle.A4.getWidth() - MARGIN - 46, FOOTER_Y,
                "Page " + pageNumber);
    }

    private float drawTextAndAdvance(PDType1Font font, float fontSize, float leading,
                                     float[] color, float x, float textY, String text) throws IOException {
        drawText(font, fontSize, leading, color, x, textY, text);
        return textY - leading;
    }

    private float drawText(PDType1Font font, float fontSize, float leading,
                           float[] color, float x, float textY, String text) throws IOException {
        return drawText(font, fontSize, leading, color[0], color[1], color[2], x, textY, text);
    }

    private float drawText(PDType1Font font, float fontSize, float leading,
                           float r, float g, float b, float x, float textY, String text) throws IOException {
        stream.setFont(font, fontSize);
        stream.setNonStrokingColor(r, g, b);
        stream.beginText();
        stream.newLineAtOffset(x, textY);
        stream.showText(safeForPdf(text));
        stream.endText();
        return textY - leading;
    }

    private float drawWrappedText(PDType1Font font, float fontSize, float leading,
                                  float[] color, float x, float textY,
                                  String text, float width) throws IOException {
        List<String> lines = wrapText(text, width, font, fontSize);
        return drawLines(font, fontSize, leading, color, x, textY, lines, width);
    }

    private float drawLines(PDType1Font font, float fontSize, float leading,
                            float[] color, float x, float textY,
                            List<String> lines, float width) throws IOException {
        float currentY = textY;
        for (String line : lines) {
            if (currentY - leading < FOOTER_Y + 28) {
                newPage();
                currentY = y;
            }
            drawText(font, fontSize, leading, color, x, currentY, line);
            currentY -= leading;
        }
        return currentY;
    }

    private List<String> wrapText(String text, float width, PDType1Font font, float fontSize) {
        List<String> output = new ArrayList<>();
        if (text == null || text.isBlank()) return output;
        for (String rawLine : safe(text).replace("\r", "").split("\n", -1)) {
            if (rawLine.trim().isEmpty()) {
                output.add("");
                continue;
            }
            String paragraph = rawLine.trim();
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.split("\\s+")) {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (textWidth(candidate, font, fontSize) <= width) {
                    line = new StringBuilder(candidate);
                } else {
                    if (!line.isEmpty()) output.add(line.toString());
                    line = new StringBuilder(word);
                    if (textWidth(word, font, fontSize) > width) {
                        StringBuilder chunk = new StringBuilder();
                        for (char character : word.toCharArray()) {
                            String next = chunk.toString() + character;
                            if (textWidth(next, font, fontSize) <= width) chunk.append(character);
                            else {
                                if (!chunk.isEmpty()) output.add(chunk.toString());
                                chunk = new StringBuilder(String.valueOf(character));
                            }
                        }
                        line = chunk;
                    }
                }
            }
            if (!line.isEmpty()) output.add(line.toString());
        }
        return output;
    }

    private float textWidth(String text, PDType1Font font, float fontSize) {
        try {
            return font.getStringWidth(safeForPdf(text)) / 1000f * fontSize;
        } catch (IOException exception) {
            return text.length() * fontSize * 0.55f;
        }
    }

    private String stripJavadoc(String content) {
        if (content == null) return "";
        String value = content.trim();
        if (value.startsWith("/**")) value = value.substring(3);
        if (value.endsWith("*/")) value = value.substring(0, value.length() - 2);
        return value.replace("\r", "")
                .replaceAll("(?m)^\\s*\\*\\s?", "")
                .replace("/**", "")
                .replace("*/", "")
                .trim();
    }

    private DocumentationParts splitDocumentation(String content) {
        String description = content;
        List<String> params = new ArrayList<>();
        List<String> returns = new ArrayList<>();
        int paramIndex = content.toLowerCase(Locale.ENGLISH).indexOf("@param");
        int returnIndex = content.toLowerCase(Locale.ENGLISH).indexOf("@return");
        int tagIndex = firstTagIndex(paramIndex, returnIndex);
        if (tagIndex >= 0) description = content.substring(0, tagIndex).trim();

        for (String line : content.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.regionMatches(true, 0, "@param", 0, 6)) {
                params.add(trimmed.substring(6).trim());
            } else if (trimmed.regionMatches(true, 0, "@return", 0, 7)) {
                returns.add(trimmed.substring(7).trim());
            }
        }
        if (description.isBlank()) description = "No description provided.";
        return new DocumentationParts(description, params, returns);
    }

    private int firstTagIndex(int paramIndex, int returnIndex) {
        if (paramIndex < 0) return returnIndex;
        if (returnIndex < 0) return paramIndex;
        return Math.min(paramIndex, returnIndex);
    }

    private record DocumentationParts(String description, List<String> params, List<String> returns) {}

    private String declaringClass(String symbol, String file) {
        if (symbol != null && symbol.contains("#")) return symbol.substring(0, symbol.indexOf('#'));
        if (symbol != null) return symbol;
        return file == null ? "Other Callables" : file;
    }

    private float[] statusColor(Review.Status status) {
        if (status == Review.Status.COMPLETED) return GREEN;
        if (status == Review.Status.PARTIAL) return AMBER;
        if (status == Review.Status.FAILED) return RED;
        return MUTED;
    }

    private float[] statusColor(com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult.Status status) {
        if (status == com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult.Status.SUCCEEDED) return GREEN;
        if (status == com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult.Status.FAILED) return RED;
        return AMBER;
    }

    private float[] severityColor(String severity) {
        if (severity == null) return MUTED;
        return switch (severity.toUpperCase(Locale.ENGLISH)) {
            case "CRITICAL", "HIGH" -> RED;
            case "MEDIUM" -> AMBER;
            case "LOW", "INFO" -> BLUE;
            default -> MUTED;
        };
    }

    private String statusMessage(com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult.Status status) {
        return switch (status) {
            case SUCCEEDED -> "Completed successfully.";
            case FAILED -> "Failed; details are shown where available.";
            case SKIPPED -> "Skipped; not applicable or unavailable for this review.";
        };
    }

    private String assessmentText(ReviewDetailsResponse review) {
        if (review.status() == Review.Status.COMPLETED) {
            return "The review completed successfully with " + review.issues().size()
                    + " finding(s) requiring assessment.";
        }
        if (review.status() == Review.Status.PARTIAL) {
            return "The review completed with partial results. "
                    + review.issues().size() + " finding(s) were retained.";
        }
        if (review.status() == Review.Status.FAILED) {
            return "The review failed before producing a complete assessment.";
        }
        return "The review is not yet complete.";
    }

    private String metricValue(Object value) {
        if (value == null) return "Unavailable";
        if (value instanceof Double number) {
            if (number == Math.rint(number)) return String.valueOf(number.intValue());
            return String.format(Locale.ENGLISH, "%.1f", number);
        }
        return value.toString();
    }

    private String formatInstant(Instant instant) {
        return instant == null ? "Unavailable" : DATE_FORMAT.format(instant);
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "Unavailable" : value;
    }

    private String safeForPdf(String value) {
        if (value == null) return "";
        return value.replace('\u2013', '-').replace('\u2014', '-')
                .replace('\u2018', '\'').replace('\u2019', '\'')
                .replace('\u201c', '"').replace('\u201d', '"')
                .replace('\u2022', '-').replace('\u2026', '.')
                .replace('\u00a0', ' ').replaceAll("[^\\x20-\\x7E]", "?");
    }
}






















