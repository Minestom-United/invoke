package dev.minestomUnited.invoke.processor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Nats;
import dev.minestomUnited.invoke.types.InvokeTypes;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.Generated;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.annotation.processing.SupportedOptions;
import javax.annotation.processing.SupportedSourceVersion;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import net.strokkur.jap.code.CodeGenUtil;
import net.strokkur.jap.code.annotations.CodeAnnotation;
import net.strokkur.jap.code.classmodel.CodeClass;
import net.strokkur.jap.code.classmodel.CodeClassLike;
import net.strokkur.jap.code.classmodel.CodeField;
import net.strokkur.jap.code.classmodel.CodeParameterDefinition;
import net.strokkur.jap.code.classmodel.builder.ClassBuilder;
import net.strokkur.jap.code.classmodel.builder.MethodBuilder;
import net.strokkur.jap.code.convert.ConvertToStatement;
import net.strokkur.jap.code.expression.CodeExpression;
import net.strokkur.jap.code.expression.builder.ConstructorInvocationBuilder;
import net.strokkur.jap.code.type.CodeClassType;
import net.strokkur.jap.code.type.CodePrimitiveType;
import net.strokkur.jap.code.type.CodeType;
import net.strokkur.jap.code.type.CodeTypes;
import net.strokkur.jap.code.type.preset.JavaTypes;
import net.strokkur.jap.code.util.Modifiers;
import net.strokkur.jap.source.SourceMapProcessor;
import net.strokkur.jap.source.SourceMapUtil;
import net.strokkur.jap.source.classmodel.SourceClassLike;
import net.strokkur.jap.source.classmodel.SourceField;
import net.strokkur.jap.source.classmodel.SourceInterface;
import net.strokkur.jap.source.classmodel.SourceMethod;
import net.strokkur.jap.source.classmodel.SourceMethodParameter;
import net.strokkur.jap.source.classmodel.SourceRecord;
import net.strokkur.jap.source.classmodel.SourceRecordComponent;
import net.strokkur.jap.source.type.ClassLikeType;
import net.strokkur.jap.source.type.SourceType;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnknownNullability;

import static net.strokkur.jap.code.expression.Expressions.ctorInvocation;
import static net.strokkur.jap.code.expression.Expressions.methodInvocation;
import static net.strokkur.jap.code.expression.Expressions.string;
import static net.strokkur.jap.code.expression.Expressions.thisExpr;
import static net.strokkur.jap.code.expression.Expressions.variable;
import static net.strokkur.jap.code.statement.Statements.returnStmt;
import static net.strokkur.jap.code.statement.Statements.variableDeclaration;

/**
 * Java annotation processor that turns @InvokeService interfaces into typed HTTP clients. Each method keeps its exact
 * signature, so the generated client implements the service interface and callers never touch JSON. The CODEC check is
 * name-based (a static StructCodec field), which keeps this jar free of the codec dependency.
 *
 * <p>Two options steer the generated type, both supplied by the {@code dev.minestom-united.invoke} Gradle plugin:
 * {@code -Ainvoke.packageName} picks the package the clients land in, and {@code -Ainvoke.clientSuffix} renames the
 * generated type (default {@code Client}). Without {@code packageName}, clients land beside their service interface.
 * Because the generated source references the service and runtime types by fully qualified name, a client in a
 * different package needs no imports.
 */
@SupportedAnnotationTypes({
    InvokeProcessor.SERVICE_ANNOTATION,
    InvokeProcessor.RUNTIME_SERVICE_ANNOTATION,
})
@SupportedOptions("invoke.clientSuffix")
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class InvokeProcessor extends AbstractProcessor implements SourceMapProcessor {

    public static final String SERVICE_ANNOTATION = "dev.minestomUnited.invoke.InvokeService";
    public static final String RUNTIME_SERVICE_ANNOTATION = "dev.minestomUnited.invoke.runtime.InvokeService";

    static final String OPTION_CLIENT_SUFFIX = "invoke.clientSuffix";
    static final String DEFAULT_CLIENT_SUFFIX = "Client";
    @UnknownNullability
    private String clientSuffix;

    @Override
    public synchronized void init(ProcessingEnvironment processingEnv) {
        super.init(processingEnv);
        this.clientSuffix = processingEnv.getOptions().get(OPTION_CLIENT_SUFFIX);
        if (this.clientSuffix == null || this.clientSuffix.isBlank()) {
            this.clientSuffix = DEFAULT_CLIENT_SUFFIX;
        }
    }

    /**
     * Scans each round for @InvokeService interfaces and emits one ServiceNameClient per valid interface. Invalid
     * services (overloads, wrong arity, non-record args, missing CODEC) report compile errors and produce no client, so
     * a broken service fails the build instead of limping along. Static, private, and default methods are skipped, not
     * validated.
     *
     * @param annotations the annotations present this round
     * @param round       access to the annotated elements
     * @return true, this processor claims the annotation
     */
    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
        SourceMapUtil mapUtil = new SourceMapUtil(this);

        for (Element element : round.getElementsAnnotatedWith(InvokeService.class)) {
            SourceClassLike classLike = mapUtil.parseClassElement((TypeElement) element);

            if (!(classLike instanceof SourceInterface service)) {
                messager().errorSource("@InvokeService can only be applied to an interface", classLike);
                continue;
            }

            processService(service);
        }
        return true;
    }

    private void processService(SourceInterface service) {
        List<SourceMethod> methods = new ArrayList<>();
        for (SourceMethod method : service.methods()) {
            if (method.modifiers().contains(Modifiers.PRIVATE) ||
                method.modifiers().contains(Modifiers.STATIC) ||
                method.modifiers().contains(Modifiers.DEFAULT)) {
                continue;
            }
            methods.add(method);
        }

        Map<String, List<SourceMethod>> byName = new LinkedHashMap<>();
        for (SourceMethod method : methods) {
            byName.computeIfAbsent(method.name(), _ -> new ArrayList<>()).add(method);
        }

        boolean failed = false;
        for (List<SourceMethod> list : byName.values()) {
            if (list.size() > 1) {
                failed = true;
                for (SourceMethod sourceMethod : list) {
                    messager().errorSource(
                        "More then 1 method with same name! Service methods must have unique names. Method: %s",
                        sourceMethod, sourceMethod.name());
                }
            }
        }

        List<MethodModel> models = new ArrayList<>();
        for (SourceMethod method : methods) {
            MethodModel model = validateMethod(method);
            if (model == null) {
                failed = true;
            } else if (byName.get(method.name()).size() == 1) {
                models.add(model);
            } else {
                failed = true;
            }
        }
        if (failed) {
            return;
        }
        try {
            generateClient(service.toType(), models,
                methods.stream().anyMatch(it -> it.hasAnnotation(Nats.class)),
                methods.stream().anyMatch(it -> !it.hasAnnotation(Nats.class))
            );
        } catch (Exception e) {
            messager().errorSource("Failed to generate client", e, service);
        }
    }

    @Nullable
    private MethodModel validateMethod(SourceMethod method) {
        List<SourceMethodParameter> params = method.parameters();
        boolean hasArgs = !params.isEmpty();

        SourceMethodParameter argument = null;
        SourceRecord argumentType = null;
        if (hasArgs) {
            if (params.size() != 1) {
                messager().errorSource("service methods must take either 1 or 0 parameters, found " + params.size(),
                    method);
                return null;
            }

            argument = params.getFirst();
            if (!(declaration(argument.type()) instanceof SourceRecord record)) {
                messager().errorSource(
                    "parameter type %s is not a record (service args must be records with a static CODEC field)",
                    method, argument.name());
                return null;
            }

            if (!hasStructCodec(record)) {
                messager().errorSource("Record %s doesn't declare a static codec field named CODECa", record,
                    record.toType().name());
                return null;
            }
            argumentType = record;
        }

        SourceType returnType = method.returnType();
        boolean returnsVoid = returnType.isType(CodePrimitiveType.VOID);
        if (!returnsVoid) {
            if (!(declaration(returnType) instanceof SourceRecord record)) {
                messager().errorSource(
                    "Return type %s is not void or a record (service results must be void or records with a static CODEC field)",
                    method, returnType.toType().simpleName());
                return null;
            }

            if (!hasStructCodec(record)) {
                messager().errorSource("Record %s doesn't declare a static codec field named CODEC", record,
                    record.toType().name());
                return null;
            }
        }
        return new MethodModel(
            method.name(),
            hasArgs ? argument.name() : null,
            hasArgs ? argumentType : null,
            returnType.toType(),
            returnsVoid,
            hasArgs,
            method,
            method.hasAnnotation(Nats.class)
        );
    }

    private boolean hasStructCodec(SourceRecord record) {
        for (SourceField field : record.staticFields()) {
            if (field.name().equals("CODEC")) {
                if (field.type().withoutGenerics().isType(InvokeTypes.CODEC)) {
                    messager().errorSource("Codec is named CODEC but isn't StructCodec!", field, field.name());
                    return false;
                }
                if (field.type().withoutGenerics().isType(InvokeTypes.STRUCT_CODEC)) {
                    return true;
                }
            }
        }
        return false;
    }

    private void generateClient(CodeClassType service, List<MethodModel> methods, boolean hasNats, boolean hasHttp)
        throws IOException {
        CodeGenUtil genUtil = new CodeGenUtil(this);

        CodeClassLike generated = renderClient(
            service.codePackage().path(),
            service.fullyQualifiedName(),
            service.simpleName() + clientSuffix,
            methods, hasNats, hasHttp
        );
        genUtil.printJavaFile(generated);
    }

    private CodeClassLike renderClient(String pkg, String service, String clientName,
        List<MethodModel> methods, boolean hasNats, boolean hasHttp) {
        CodeClassType type = CodeTypes.of(pkg + "." + clientName);

        ClassBuilder builder = CodeClass.builder(type)
            .addModifiers(Modifiers.PUBLIC, Modifiers.FINAL)
            .implementsInterfaces(CodeTypes.of(service))
            .addAnnotations(
                CodeAnnotation.of(CodeTypes.of(SuppressWarnings.class), string("all")),
                CodeAnnotation.of(CodeTypes.of(Generated.class), string("invoke")),
                CodeAnnotation.of(CodeTypes.of(NotNullByDefault.class))
            );

        if (hasNats && hasHttp) {
            builder.addFields(
                CodeField.builder(InvokeTypes.INVOKE_CLIENT, "client").addModifiers(Modifiers.PRIVATE, Modifiers.FINAL),
                CodeField.builder(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .addModifiers(Modifiers.PRIVATE, Modifiers.FINAL)
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.NATS_CONNECTION, "connection")
                    .setCodeBlock(
                        methodInvocation("this",
                            variable("baseUrl"),
                            ctorInvocation(InvokeTypes.INVOKE_HTTP),
                            ctorInvocation(InvokeTypes.NATS_INVOKE_CLIENT).addParameters(variable("connection")))
                    )
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.INVOKE_HTTP, "http")
                    .addParameter(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .setCodeBlock(
                        thisExpr().chainField("client").assign(
                            ctorInvocation(InvokeTypes.INVOKE_CLIENT).addParameters(variable("baseUrl"),
                                variable("http"))),
                        thisExpr().chainField("natsClient").assign(variable("natsClient"))
                    )
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.NATS_CONNECTION, "connection")
                    .setReturnType(type)
                    .setCode(
                        returnStmt(ctorInvocation(type).addParameters(variable("baseUrl"), variable("connection"))))
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.INVOKE_HTTP, "http")
                    .addParameter(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .setReturnType(type)
                    .setCode(returnStmt(ctorInvocation(type).addParameters(
                        variable("baseUrl"),
                        variable("http"),
                        variable("natsClient")
                    )))
            );
        } else if (hasNats) {
            builder.addFields(
                CodeField.builder(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .addModifiers(Modifiers.PRIVATE, Modifiers.FINAL)
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(InvokeTypes.NATS_CONNECTION, "connection")
                    .setCodeBlock(
                        methodInvocation("this",
                            ctorInvocation(InvokeTypes.NATS_INVOKE_CLIENT).addParameters(variable("connection")))
                    )
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .setCodeBlock(
                        thisExpr().chainField("natsClient").assign(variable("natsClient"))
                    )
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(InvokeTypes.NATS_CONNECTION, "connection")
                    .setReturnType(type)
                    .setCode(returnStmt(ctorInvocation(type).addParameters(variable("connection"))))
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(InvokeTypes.NATS_INVOKE_CLIENT, "natsClient")
                    .setReturnType(type)
                    .setCode(returnStmt(ctorInvocation(type).addParameters(variable("natsClient"))))
            );
        } else {
            builder.addFields(
                CodeField.builder(InvokeTypes.INVOKE_CLIENT, "client").addModifiers(Modifiers.PRIVATE, Modifiers.FINAL)
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .setCodeBlock(
                        methodInvocation("this",
                            variable("baseUrl"),
                            ctorInvocation(InvokeTypes.INVOKE_HTTP))
                    )
            ).addConstructor(ctor ->
                ctor.addModifiers(Modifiers.PUBLIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.INVOKE_HTTP, "http")
                    .setCodeBlock(
                        thisExpr().chainField("client").assign(
                            ctorInvocation(InvokeTypes.INVOKE_CLIENT).addParameters(variable("baseUrl"),
                                variable("http")))
                    )
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .setReturnType(type)
                    .setCode(
                        returnStmt(ctorInvocation(type).addParameters(variable("baseUrl"))))
            ).addMethods(
                new MethodBuilder("create")
                    .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC)
                    .addParameter(JavaTypes.STRING, "baseUrl")
                    .addParameter(InvokeTypes.INVOKE_HTTP, "http")
                    .setReturnType(type)
                    .setCode(returnStmt(ctorInvocation(type).addParameters(
                        variable("baseUrl"),
                        variable("http")
                    )))
            );
        }

        for (MethodModel method : methods) {
            String path = method.isNats ?
                clientName.replace("Client", "") + "." + method.name() :
                "/" + serviceSimpleNameOf(service) + "/" + method.name;

            CodeExpression argCodec;
            if (method.hasArgs) {
                assert method.argType != null;
                argCodec = method.argType.chainField("CODEC");
            } else {
                argCodec = null;
            }
            CodeExpression returnCodec = method.returnType.chainField("CODEC");

            MethodBuilder methodBuilder = new MethodBuilder(method.name)
                .addAnnotations(JavaTypes.OVERRIDE)
                .addModifiers(Modifiers.PUBLIC)
                .setReturnType(method.returnType);

            ConvertToStatement callMethod;
            if (method.hasArgs) {
                if (method.returnsVoid) {
                    callMethod = thisExpr().chainField(method.isNats ? "natsClient" : "client")
                        .chainMethod("call", variable("path"), argCodec, variable("args"));
                } else {
                    callMethod = returnStmt(thisExpr().chainField("client")
                        .chainMethod("call", variable("path"), argCodec, variable("args"), returnCodec));
                }

                assert method.argName != null;
                methodBuilder.addParameter(method.argType, method.argName);
            } else {
                if (method.returnsVoid) {
                    callMethod = thisExpr().chainField(method.isNats ? "natsClient" : "client")
                        .chainMethod("call", variable("path"));
                } else {
                    callMethod = returnStmt(thisExpr().chainField("client")
                        .chainMethod("call", variable("path"), returnCodec));
                }
            }

            methodBuilder.setCode(
                variableDeclaration(JavaTypes.STRING, "path", string(path)),
                callMethod
            );

            builder.addMethods(methodBuilder);

            if (method.hasArgs) {
                List<CodeParameterDefinition> parameters = new ArrayList<>();
                ConstructorInvocationBuilder constructorBuilder = ctorInvocation(method.argType);

                for (SourceRecordComponent field : method.argType.components()) {
                    CodeParameterDefinition parameter = CodeParameterDefinition.of(field.type(), field.name());
                    parameters.add(parameter);
                    constructorBuilder.addParameters(variable(field.name()));
                }

                MethodBuilder convenienceMethodBuilder =
                    new MethodBuilder(method.name)
                        .addModifiers(Modifiers.PUBLIC)
                        .setReturnType(method.returnType)
                        .addParameters(parameters.toArray(CodeParameterDefinition[]::new));

                if (method.returnsVoid) {
                    convenienceMethodBuilder.setCode(methodInvocation(method.name, constructorBuilder));
                } else {
                    convenienceMethodBuilder.setCode(returnStmt(methodInvocation(method.name, constructorBuilder)));

                }
                builder.addMethods(convenienceMethodBuilder);
            }
        }

        return builder.toClass();
    }

    private static String serviceSimpleNameOf(String serviceCanonical) {
        int dot = serviceCanonical.lastIndexOf('.');
        return dot < 0 ? serviceCanonical : serviceCanonical.substring(dot + 1);
    }

    private static @Nullable SourceClassLike declaration(SourceType type) {
        return type instanceof ClassLikeType c ? c.like()
            : type instanceof SourceClassLike l ? l
                : null;
    }

    @Override
    public ProcessingEnvironment processingEnv() {
        return processingEnv;
    }

    public record MethodModel(String name, @Nullable String argName,
                              @Nullable SourceRecord argType, CodeType returnType,
                              boolean returnsVoid, boolean hasArgs, SourceMethod method, boolean isNats) {

    }
}
