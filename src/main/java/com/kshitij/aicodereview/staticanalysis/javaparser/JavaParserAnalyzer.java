package com.kshitij.aicodereview.staticanalysis.javaparser;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.Modifier;
import com.kshitij.aicodereview.fileprocessing.model.SourceFile;
import com.kshitij.aicodereview.staticanalysis.model.AnalysisEngineResult;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class JavaParserAnalyzer {

    public JavaStructureResult analyze(List<SourceFile> sourceFiles) {
        List<SourceFile> javaFiles = sourceFiles == null
                ? List.of()
                : sourceFiles.stream()
                        .filter(file -> file != null && "JAVA".equalsIgnoreCase(file.language()))
                        .toList();
        if (javaFiles.isEmpty()) {
            return result(AnalysisEngineResult.Status.SKIPPED, "No Java source files were submitted",
                    List.of(), List.of(), List.of(), List.of(), List.of());
        }

        ParserConfiguration configuration = new ParserConfiguration()
                .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21);
        JavaParser parser = new JavaParser(configuration);
        List<JavaTypeStructure> types = new ArrayList<>();
        List<JavaCallableStructure> callables = new ArrayList<>();
        List<JavaFieldStructure> fields = new ArrayList<>();
        List<JavaRecordComponentStructure> recordComponents = new ArrayList<>();
        List<ParseError> parseErrors = new ArrayList<>();

        for (SourceFile source : javaFiles) {
            if (source.content() == null) {
                parseErrors.add(new ParseError(source.relativePath(), null, "Source content is missing"));
                continue;
            }
            ParseResult<CompilationUnit> parsed;
            try {
                parsed = parser.parse(source.content());
            } catch (RuntimeException exception) {
                parseErrors.add(new ParseError(source.relativePath(), null, describe(exception)));
                continue;
            }
            if (!parsed.isSuccessful() || parsed.getResult().isEmpty()) {
                parsed.getProblems().forEach(problem -> parseErrors.add(new ParseError(
                        source.relativePath(),
                        problem.getLocation().flatMap(range -> range.toRange())
                                .map(range -> range.begin.line).orElse(null),
                        problem.getMessage())));
                if (parsed.getProblems().isEmpty()) {
                    parseErrors.add(new ParseError(source.relativePath(), null,
                            "JavaParser did not produce a compilation unit"));
                }
                continue;
            }
            CompilationUnit unit = parsed.getResult().orElseThrow();
            collectTypes(source.relativePath(), unit, types);
            collectCallables(source.relativePath(), unit, callables);
            collectFields(source.relativePath(), unit, fields);
            collectRecordComponents(source.relativePath(), unit, recordComponents);
        }

        AnalysisEngineResult.Status status = !parseErrors.isEmpty()
                ? AnalysisEngineResult.Status.FAILED
                : AnalysisEngineResult.Status.SUCCEEDED;
        String message = !parseErrors.isEmpty()
                ? formatParseErrors(parseErrors)
                : null;
        return result(status, message, types, callables, fields, recordComponents, parseErrors);
    }

    private void collectTypes(String path, CompilationUnit unit, List<JavaTypeStructure> types) {
        unit.walk(node -> {
            if (node instanceof TypeDeclaration<?> type) {
                String parentType = parentType(type)
                        .map(parent -> qualifiedTypeName(parent, unit)).orElse(null);
                types.add(new JavaTypeStructure(path, type.getNameAsString(), typeKind(type),
                        qualifiedTypeName(type, unit), parentType, beginLine(type), endLine(type)));
            }
        });
    }

    private String typeKind(TypeDeclaration<?> type) {
        if (type instanceof ClassOrInterfaceDeclaration declaration) {
            return declaration.isInterface() ? "INTERFACE" : "CLASS";
        }
        if (type instanceof EnumDeclaration) {
            return "ENUM";
        }
        if (type instanceof RecordDeclaration) {
            return "RECORD";
        }
        if (type instanceof AnnotationDeclaration) {
            return "ANNOTATION";
        }
        return "TYPE";
    }

    private void collectCallables(String path, CompilationUnit unit, List<JavaCallableStructure> callables) {
        unit.walk(node -> {
            if (node instanceof CallableDeclaration<?> callable) {
                JavaCallableStructure.Kind kind = callable.isConstructorDeclaration()
                        ? JavaCallableStructure.Kind.CONSTRUCTOR
                        : JavaCallableStructure.Kind.METHOD;
                String declaringType = parentType(callable)
                        .map(type -> qualifiedTypeName(type, unit)).orElse(null);
                callables.add(new JavaCallableStructure(path, declaringType, callable.getNameAsString(),
                        callableSignature(callable), kind,
                        beginLine(callable), endLine(callable)));
            }
        });
    }

    private void collectFields(String path, CompilationUnit unit, List<JavaFieldStructure> fields) {
        unit.walk(node -> {
            if (node instanceof FieldDeclaration field) {
                String declaringType = parentType(field)
                        .map(type -> qualifiedTypeName(type, unit)).orElse(null);
                List<String> modifiers = field.getModifiers().stream()
                        .map(Modifier::getKeyword)
                        .map(Modifier.Keyword::asString)
                        .toList();
                for (VariableDeclarator variable : field.getVariables()) {
                    fields.add(new JavaFieldStructure(path, declaringType, variable.getNameAsString(),
                            variable.getType().asString(), modifiers, beginLine(variable), endLine(variable)));
                }
            }
        });
    }

    private void collectRecordComponents(
            String path, CompilationUnit unit, List<JavaRecordComponentStructure> components) {
        unit.walk(node -> {
            if (node instanceof RecordDeclaration record) {
                String declaringType = qualifiedTypeName(record, unit);
                for (Parameter component : record.getParameters()) {
                    components.add(new JavaRecordComponentStructure(path, declaringType,
                            component.getNameAsString(), component.getType().asString(),
                            beginLine(component), endLine(component)));
                }
            }
        });
    }

    private String qualifiedTypeName(TypeDeclaration<?> type, CompilationUnit unit) {
        List<String> names = new ArrayList<>();
        Node current = type;
        while (current != null) {
            if (current instanceof TypeDeclaration<?> declaration) {
                names.add(declaration.getNameAsString());
            }
            current = current.getParentNode().orElse(null);
        }
        Collections.reverse(names);
        String packageName = unit.getPackageDeclaration()
                .map(declaration -> declaration.getNameAsString()).orElse("");
        String typeName = String.join(".", names);
        return packageName.isEmpty() ? typeName : packageName + "." + typeName;
    }

    private Optional<TypeDeclaration<?>> parentType(Node node) {
        Node current = node.getParentNode().orElse(null);
        while (current != null) {
            if (current instanceof TypeDeclaration<?> type) {
                return Optional.of(type);
            }
            current = current.getParentNode().orElse(null);
        }
        return Optional.empty();
    }

    private String describe(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }

    private Integer beginLine(com.github.javaparser.ast.Node node) {
        return node.getBegin().map(position -> position.line).orElse(null);
    }

    private Integer endLine(com.github.javaparser.ast.Node node) {
        return node.getEnd().map(position -> position.line).orElse(null);
    }

    private JavaStructureResult result(
            AnalysisEngineResult.Status status,
            String message,
            List<JavaTypeStructure> types,
            List<JavaCallableStructure> callables,
            List<JavaFieldStructure> fields,
            List<JavaRecordComponentStructure> recordComponents,
            List<ParseError> parseErrors) {
        return new JavaStructureResult(
                new AnalysisEngineResult("JAVAPARSER", status, List.of(), message),
                types, callables, fields, recordComponents, parseErrors);
    }

    private String callableSignature(CallableDeclaration<?> callable) {
        List<String> parameterTypes = callable.getParameters().stream()
                .map(parameter -> parameter.isVarArgs()
                        ? parameter.getType().asString() + "..."
                        : parameter.getType().asString())
                .toList();
        String parameters = String.join(", ", parameterTypes);
        if (callable instanceof MethodDeclaration method) {
            return method.getType().asString() + " " + callable.getNameAsString() + "(" + parameters + ")";
        }
        return callable.getNameAsString() + "(" + parameters + ")";
    }

    private String formatParseErrors(List<ParseError> errors) {
        List<ParseError> visible = errors.stream().limit(5).toList();
        List<String> details = new ArrayList<>();
        for (ParseError error : visible) {
            String location = error.file() == null ? "Java source" : error.file();
            if (error.lineNumber() != null) {
                location += ":" + error.lineNumber();
            }
            String description = conciseParseReason(error.description());
            details.add(location + " - " + description);
        }
        String message = "JavaParser could not parse: " + String.join("; ", details);
        if (errors.size() > visible.size()) {
            message += " (+" + (errors.size() - visible.size()) + " more)";
        }
        return message;
    }

    private String conciseParseReason(String description) {
        if (description == null || description.isBlank()) {
            return "Java source parsing failed";
        }
        String reason = description.split("\\R", 2)[0]
                .replaceAll("\\b(?:[a-z_$][\\w$]*\\.)+[A-Za-z_$][\\w]*(?:Exception|Error):\\s*", "")
                .replaceAll("\\s+", " ").trim();
        if (reason.length() > 240) {
            reason = reason.substring(0, 237) + "...";
        }
        return reason.isBlank() ? "Java source parsing failed" : reason;
    }

}
