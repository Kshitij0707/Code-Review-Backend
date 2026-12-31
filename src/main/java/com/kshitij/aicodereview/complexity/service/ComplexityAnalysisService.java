package com.kshitij.aicodereview.complexity.service;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.ast.Node;
import com.kshitij.aicodereview.complexity.model.ComplexityReport;
import com.kshitij.aicodereview.complexity.model.FileComplexityMetrics;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Calculates nonblank physical lines (including comment-only lines), named Java methods, and Java types.
 * Method length is the inclusive source-line span. Cyclomatic complexity starts at one per method and
 * adds one for each if/loop/catch/ternary decision, non-default switch entry, and && or || operator.
 * Maintainability index remains unavailable until a defined formula is implemented.
 */
@Service
public class ComplexityAnalysisService {

    public ComplexityReport analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> files = sourceFiles == null ? List.of() : sourceFiles.stream()
                .filter(java.util.Objects::nonNull)
                .toList();
        List<FileComplexityMetrics> metrics = new ArrayList<>(files.size());
        long totalLines = 0;
        long totalClasses = 0;
        long totalMethods = 0;
        long totalCyclomatic = 0;
        long totalMethodLines = 0;
        int successfullyAnalyzedJavaFiles = 0;

        for (SourceFile file : files) {
            int linesOfCode = countLinesOfCode(file.content());
            totalLines += linesOfCode;
            FileComplexityMetrics fileMetrics = analyzeFile(file, linesOfCode);
            metrics.add(fileMetrics);
            if (fileMetrics.classCount() == null || fileMetrics.methodCount() == null
                    || fileMetrics.cyclomaticComplexity() == null) {
                continue;
            }
            successfullyAnalyzedJavaFiles++;
            totalClasses += fileMetrics.classCount();
            totalMethods += fileMetrics.methodCount();
            totalCyclomatic += fileMetrics.cyclomaticComplexity();
            if (fileMetrics.averageMethodLength() != null) {
                totalMethodLines += Math.round(fileMetrics.averageMethodLength() * fileMetrics.methodCount());
            }
        }

        Integer classes = successfullyAnalyzedJavaFiles > 0 ? Math.toIntExact(totalClasses) : null;
        Integer methods = successfullyAnalyzedJavaFiles > 0 ? Math.toIntExact(totalMethods) : null;
        Integer cyclomatic = successfullyAnalyzedJavaFiles > 0 ? Math.toIntExact(totalCyclomatic) : null;
        Double averageMethodLength = methods != null && totalMethods > 0
                ? (double) totalMethodLines / totalMethods
                : null;

        return new ComplexityReport(files.size(), Math.toIntExact(totalLines), classes, methods,
                averageMethodLength, cyclomatic, null, metrics);
    }

    private FileComplexityMetrics analyzeFile(SourceFile file, int linesOfCode) {
        if (!"JAVA".equalsIgnoreCase(file.language())) {
            return unavailable(file, linesOfCode, "No parser is available for this language");
        }
        if (file.content() == null) {
            return unavailable(file, linesOfCode, "Source content is missing");
        }

        try {
            ParserConfiguration configuration = new ParserConfiguration()
                    .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
            var parseResult = new JavaParser(configuration).parse(file.content());
            if (!parseResult.isSuccessful() || parseResult.getResult().isEmpty()) {
                String error = parseResult.getProblems().isEmpty()
                        ? "JavaParser did not produce a compilation unit"
                        : parseResult.getProblems().getFirst().getMessage();
                return unavailable(file, linesOfCode, error);
            }
            return analyzeJava(file, linesOfCode, parseResult.getResult().orElseThrow());
        } catch (RuntimeException exception) {
            String message = exception.getMessage();
            return unavailable(file, linesOfCode,
                    message == null || message.isBlank() ? exception.getClass().getSimpleName() : message);
        }
    }

    private FileComplexityMetrics analyzeJava(SourceFile file, int linesOfCode, CompilationUnit unit) {
        long classCount = unit.findAll(TypeDeclaration.class).stream()
                .filter(type -> isClass((TypeDeclaration<?>) type)).count();
        List<CallableDeclaration<?>> methods = new ArrayList<>();
        for (Object callable : unit.findAll(CallableDeclaration.class)) {
            if (callable instanceof CallableDeclaration<?> declaration && declaration.isMethodDeclaration()) {
                methods.add(declaration);
            }
        }
        int methodLines = 0;
        int cyclomatic = 0;
        for (CallableDeclaration<?> method : methods) {
            int begin = method.getBegin().map(position -> position.line).orElse(0);
            int end = method.getEnd().map(position -> position.line).orElse(begin);
            methodLines += begin > 0 && end >= begin ? end - begin + 1 : 0;
            cyclomatic += cyclomaticComplexity(method);
        }
        Double averageMethodLength = methods.isEmpty() ? null : (double) methodLines / methods.size();
        return new FileComplexityMetrics(file.relativePath(), file.language(), linesOfCode,
                Math.toIntExact(classCount), methods.size(), averageMethodLength,
                cyclomatic, null, null);
    }

    private boolean isClass(TypeDeclaration<?> type) {
        return type instanceof ClassOrInterfaceDeclaration declaration && !declaration.isInterface()
                || type instanceof EnumDeclaration
                || type instanceof RecordDeclaration
                || type instanceof AnnotationDeclaration;
    }

    private int cyclomaticComplexity(CallableDeclaration<?> method) {
        int[] decisions = {0};
        method.walk(node -> {
            if (node == method || !belongsToMethod(node, method)) {
                return;
            }
            if (node instanceof IfStmt || node instanceof ForStmt || node instanceof ForEachStmt
                    || node instanceof WhileStmt || node instanceof DoStmt || node instanceof CatchClause
                    || node instanceof ConditionalExpr) {
                decisions[0]++;
            } else if (node instanceof SwitchEntry entry && !entry.getLabels().isEmpty()) {
                decisions[0]++;
            } else if (node instanceof BinaryExpr binary
                    && (binary.getOperator() == BinaryExpr.Operator.AND
                    || binary.getOperator() == BinaryExpr.Operator.OR)) {
                decisions[0]++;
            }
        });
        return decisions[0] + 1;
    }

    private boolean belongsToMethod(Node node, CallableDeclaration<?> method) {
        Node current = node;
        while (current != null && current != method) {
            if (current instanceof CallableDeclaration<?> || current instanceof LambdaExpr
                    || current instanceof TypeDeclaration<?>) {
                return false;
            }
            current = current.getParentNode().orElse(null);
        }
        return current == method;
    }

    private int countLinesOfCode(String content) {
        if (content == null || content.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (String line : content.split("\\R", -1)) {
            if (!line.isBlank()) {
                count++;
            }
        }
        return count;
    }

    private FileComplexityMetrics unavailable(SourceFile file, int linesOfCode, String error) {
        return new FileComplexityMetrics(file.relativePath(), file.language(), linesOfCode,
                null, null, null, null, null, error);
    }
}





