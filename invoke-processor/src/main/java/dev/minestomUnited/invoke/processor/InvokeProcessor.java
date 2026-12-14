package dev.minestomUnited.invoke.processor;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import dev.minestomUnited.invoke.Codec;
import dev.minestomUnited.invoke.InvokeService;
import dev.minestomUnited.invoke.Name;
import dev.minestomUnited.invoke.Nats;
import dev.minestomUnited.invoke.PathPrefix;
import dev.minestomUnited.invoke.types.InvokeTypes;
import dev.minestomUnited.invoke.types.KnownTypes;
import dev.minestomUnited.invoke.types.KnownTypes.FoundCodec;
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
import net.strokkur.jap.code.classmodel.CodeInterface;
import net.strokkur.jap.code.classmodel.CodeRecord;
import net.strokkur.jap.code.classmodel.builder.ClassBuilder;
import net.strokkur.jap.code.classmodel.builder.InterfaceBuilder;
import net.strokkur.jap.code.classmodel.builder.MethodBuilder;
import net.strokkur.jap.code.classmodel.builder.RecordBuilder;
import net.strokkur.jap.code.convert.ConvertToClassType;
import net.strokkur.jap.code.convert.ConvertToExpression;
import net.strokkur.jap.code.convert.ConvertToMethod;
import net.strokkur.jap.code.convert.ConvertToStatement;
import net.strokkur.jap.code.convert.ConvertToType;
import net.strokkur.jap.code.expression.Invocation;
import net.strokkur.jap.code.type.CodeClassType;
import net.strokkur.jap.code.type.CodePrimitiveType;
import net.strokkur.jap.code.type.CodeType;
import net.strokkur.jap.code.type.CodeTypes;
import net.strokkur.jap.code.type.generic.GenericEnclosure;
import net.strokkur.jap.code.type.preset.JavaTypes;
import net.strokkur.jap.code.util.Modifiers;
import net.strokkur.jap.source.SourceMapProcessor;
import net.strokkur.jap.source.SourceMapUtil;
import net.strokkur.jap.source.annotation.AnnotationsHolder;
import net.strokkur.jap.source.annotation.SourceAnnotation;
import net.strokkur.jap.source.classmodel.SourceClass;
import net.strokkur.jap.source.classmodel.SourceClassLike;
import net.strokkur.jap.source.classmodel.SourceEnum;
import net.strokkur.jap.source.classmodel.SourceField;
import net.strokkur.jap.source.classmodel.SourceInterface;
import net.strokkur.jap.source.classmodel.SourceMethod;
import net.strokkur.jap.source.classmodel.SourceMethodParameter;
import net.strokkur.jap.source.classmodel.SourceRecord;
import net.strokkur.jap.source.type.SourceType;
import org.jetbrains.annotations.NotNullByDefault;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnknownNullability;

import static net.strokkur.jap.code.expression.Expressions.ctorInvocation;
import static net.strokkur.jap.code.expression.Expressions.methodInvocation;
import static net.strokkur.jap.code.expression.Expressions.nullExpr;
import static net.strokkur.jap.code.expression.Expressions.string;
import static net.strokkur.jap.code.expression.Expressions.thisExpr;
import static net.strokkur.jap.code.expression.Expressions.variable;
import static net.strokkur.jap.code.statement.Statements.returnStmt;
import static net.strokkur.jap.code.statement.Statements.throwStatement;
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
    "dev.minestomUnited.invoke.InvokeService",
    "dev.minestomUnited.invoke.runtime.InvokeService",
})
@SupportedOptions("invoke.clientSuffix")
@SupportedSourceVersion(SourceVersion.RELEASE_25)
public class InvokeProcessor extends AbstractProcessor implements SourceMapProcessor {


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
                methods.stream().anyMatch(it -> !it.hasAnnotation(Nats.class)),
                getPathPrefix(service)
            );
        } catch (Exception e) {
            messager().errorSource("Failed to generate client", e, service);
        }
    }

    @Nullable
    private MethodModel validateMethod(SourceMethod method) {
        List<SourceMethodParameter> arguments = method.parameters();
        boolean isNats = method.hasAnnotation(Nats.class);

        if (isNats && !method.returnType().isType(CodePrimitiveType.VOID)) {
            messager().errorSource("Nats methods don't support returns!", method);
            return null;
        }

        boolean hasArgs = !arguments.isEmpty();
        List<ParameterModel> parameters = new ArrayList<>();
        if (hasArgs) {
            for (SourceMethodParameter argument : arguments) {
                Invocation codec = findCodec(argument.type().toType(), findCodecOverride(argument));
                if (codec == null) {
                    messager().errorSource("Unable to find codec for parameter %s!", argument, argument.name());
                    return null;
                }
                Name nameAnnotation = argument.findAnnotationValue(Name.class).orElse(null);

                parameters.add(new ParameterModel(
                    nameAnnotation == null ? argument.name() : nameAnnotation.value(),
                    argument.type(),
                    codec,
                    isNullable(argument)
                ));
            }
        }

        boolean returnsVoid = method.returnType().isType(CodePrimitiveType.VOID);
        CodeType returnType = CodePrimitiveType.VOID;
        Invocation returnCodec = null;
        if (!returnsVoid) {
            SourceType type = method.returnType();
            returnType = type.toType();
            returnCodec = findCodec(type.toType(), null);
        }

        return new MethodModel(
            method.name(),
            parameters,
            returnType.toType(),
            returnCodec,
            returnsVoid,
            hasArgs,
            isNats,
            isNullable(method),
            getPathPrefix(method)
        );
    }

    private boolean isNullable(AnnotationsHolder annotations) {
        return annotations.hasAnnotation(InvokeTypes.JETBRAINS_NULLABLE)
            || annotations.hasAnnotation(InvokeTypes.JSPECIFY_NULLABLE);
    }

    @Nullable
    private String getPathPrefix(AnnotationsHolder annotations) {
        PathPrefix pathPrefix = annotations.findAnnotationValue(PathPrefix.class).orElse(null);
        if (pathPrefix == null) {
            return null;
        }
        return pathPrefix.value();
    }

    private void generateClient(CodeClassType service, List<MethodModel> methods, boolean hasNats, boolean hasHttp,
        @Nullable String pathPrefix)
        throws IOException {
        CodeGenUtil genUtil = new CodeGenUtil(this);

        CodeClassLike generated = renderClient(
            service.codePackage().path(),
            service.fullyQualifiedName(),
            service.simpleName() + clientSuffix,
            methods, hasNats, hasHttp, pathPrefix
        );
        genUtil.printJavaFile(generated);
    }

    private CodeClassLike renderClient(String pkg, String service, String clientName,
        List<MethodModel> methods, boolean hasNats, boolean hasHttp, @Nullable String pathPrefix) {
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
            builder.addMethods(addMethod(builder, method, clientName, service, pathPrefix, pkg, false, true));
        }

        if (hasNats && hasHttp) {
            generateNotifyInterface(builder, pkg + "." + clientName, service, methods);
        }

        return builder.toClass();
    }

    private ConvertToMethod addMethod(@Nullable ClassBuilder classBuilder, MethodModel method, String clientName,
        String service, @Nullable String pathPrefix, String pkg, boolean alreadyExist, boolean impl) {
        String path = method.isNats ?
            clientName.replace("Client", "") + "." + method.name() :
            "/" + serviceSimpleNameOf(service) + "/" + method.name;
        if (pathPrefix != null || method.pathPrefix != null) {
            String prefix = "null";
            if (pathPrefix != null) {
                prefix = pathPrefix;
            }
            if (method.pathPrefix != null) {
                prefix = method.pathPrefix;
            }
            prefix = method.isNats ? prefix.replace('/', '.') :
                prefix.replace('.', '/');
            prefix = stripTrailingSlash(prefix);

            if (method.isNats && !prefix.endsWith(".")) {
                prefix = prefix + ".";
            }
            path = prefix + path;
            if (!method.isNats && !path.startsWith("/")) {
                path = "/" + path;
            }
        }

        MethodBuilder builder = new MethodBuilder(method.name)
            .setReturnType(method.returnType);

        for (ParameterModel parameter : method.parameters) {
            builder.addParameter(parameter.type, parameter.name);
        }
        if (!impl) {
            return builder;
        }
        builder.addAnnotations(JavaTypes.OVERRIDE);
        builder.addModifiers(Modifiers.PUBLIC);

        List<ConvertToStatement> code = new ArrayList<>();
        code.add(variableDeclaration(JavaTypes.STRING, "__path", string(path)));

        ConvertToExpression returnCodec = method.returnsVoid ? nullExpr() :
            generateResultCodeRecordForService(classBuilder, pkg + "." + clientName, method, alreadyExist).chainField(
                "CODEC");

        if (method.hasArgs) {
            ConvertToClassType argsRecord = generateArgCodecRecordForService(classBuilder, pkg + "." + clientName,
                method,
                alreadyExist);

            ConvertToExpression[] args = method.parameters.stream()
                .map(it -> variable(it.name)).toArray(ConvertToExpression[]::new);
            code.add(variableDeclaration(argsRecord.toType(), "__args",
                argsRecord.toType().ctor(args)
            ));

            Invocation callMethod = thisExpr()
                .chainField(method.isNats ? "natsClient" : "client").chainMethod("call", variable("__path"),
                    argsRecord.chainField("CODEC"), variable("__args"), returnCodec).toMethodInvocation();

            if (method.returnsVoid) {
                code.add(callMethod);
            } else {
                code.add(returnStmt(callMethod.chainMethod("value")));
            }
        } else {
            if (method.returnsVoid) {
                code.add(thisExpr().chainField(method.isNats ? "natsClient" : "client")
                    .chainMethod("call", variable("__path")));
            } else {
                code.add(returnStmt(thisExpr().chainField(method.isNats ? "natsClient" : "client")
                    .chainMethod("call", variable("__path"), returnCodec).chainMethod("value")));
            }
        }

        builder.setCode(code.toArray(ConvertToStatement[]::new));
        return builder;
    }

    private ConvertToClassType generateArgCodecRecordForService(@Nullable ClassBuilder classBuilder, String clientPath,
        MethodModel method, boolean alreadyExist) {
        String subClass = Character.toUpperCase(method.name.charAt(0)) + method.name.substring(1);
        String name = clientPath + "$" + subClass + "Args";
        CodeClassType type = CodeTypes.of(name);
        if (alreadyExist) {
            return type.toClassType();
        }
        RecordBuilder builder = CodeRecord.builder(name).addModifiers(Modifiers.PUBLIC);
        for (ParameterModel parameter : method.parameters) {
            builder.addComponent(parameter.type, parameter.name);
        }

        List<ConvertToExpression> codecParameters = new ArrayList<>();

        for (ParameterModel parameter : method.parameters) {
            codecParameters.add(string(parameter.name));
            ConvertToExpression codecParameter = parameter.codec;
            if (parameter.nullable) {
                codecParameter = parameter.codec.chainMethod("optional");
            }

            codecParameters.add(codecParameter);
            codecParameters.add(type.methodReference(parameter.name));
        }
        codecParameters.add(type.methodReference("new"));

        builder.addFields(
            CodeField.builder(InvokeTypes.STRUCT_CODEC.typed(type), "CODEC")
                .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC, Modifiers.FINAL)
                .setInitializer(InvokeTypes.STRUCT_CODEC.chainMethod("struct",
                    codecParameters.toArray(ConvertToExpression[]::new))));

        CodeRecord record = builder.toRecord();
        assert classBuilder != null;
        classBuilder.addNestedClasses(record);
        return record;
    }

    private ConvertToClassType generateResultCodeRecordForService(@Nullable ClassBuilder classBuilder,
        String clientPath,
        MethodModel method, boolean alreadyExist) {
        String subClass = Character.toUpperCase(method.name.charAt(0)) + method.name.substring(1);
        String name = clientPath + "$" + subClass + "Result";
        CodeClassType type = CodeTypes.of(name);
        if (alreadyExist) {
            return type;
        }
        RecordBuilder builder = CodeRecord.builder(name).addModifiers(Modifiers.PUBLIC);
        builder.addComponent(method.returnType, "value");

        builder.addFields(
            CodeField.builder(InvokeTypes.STRUCT_CODEC.typed(type), "CODEC")
                .addModifiers(Modifiers.PUBLIC, Modifiers.STATIC, Modifiers.FINAL)
                .setInitializer(
                    InvokeTypes.STRUCT_CODEC.chainMethod("struct",
                        string("value"), method.nullable ?
                            Objects.requireNonNull(method.returnCodec).chainMethod("optional")
                            : Objects.requireNonNull(method.returnCodec),
                        type.methodReference("value"),
                        type.methodReference("new")
                    )));

        CodeRecord record = builder.toRecord();
        assert classBuilder != null;
        classBuilder.addNestedClasses(record);
        return record;
    }

    private CodeInterface generateNotifyInterface(ClassBuilder classBuilder, String client, String service,
        List<MethodModel> methods) {
        String name = client + "$NotifyListener";
        CodeClassType type = CodeTypes.of(name);
        InterfaceBuilder builder = new InterfaceBuilder(type);
        builder.addModifiers(Modifiers.PUBLIC)
            .extendsInterfaces(CodeTypes.of(service));

        // @Nats methods are inherited from the service, so implementers of
        // NotifyListener get them as real overrides (IDE go-to-implementation
        // from the service finds them). Non-@Nats methods are not part of a
        // notification listener, so they get a default that throws.
        for (MethodModel method : methods) {
            if (method.isNats) continue;
            builder.addMethods(defaultThrowMethod(method));
        }

        CodeInterface codeInterface = builder.toInterface();
        classBuilder.addNestedClasses(codeInterface);
        return codeInterface;
    }

    private ConvertToMethod defaultThrowMethod(MethodModel method) {
        MethodBuilder builder = new MethodBuilder(method.name)
            .setReturnType(method.returnType)
            .addModifiers(Modifiers.DEFAULT)
            .addAnnotations(JavaTypes.OVERRIDE);

        for (ParameterModel parameter : method.parameters) {
            builder.addParameter(parameter.type, parameter.name);
        }

        builder.setCode(throwStatement(
            ctorInvocation(CodeTypes.of(UnsupportedOperationException.class))
                .addParameters(
                    string(method.name + " is not a @Nats method and is not implemented by NotifyListener"))));
        return builder;
    }

    private static String serviceSimpleNameOf(String serviceCanonical) {
        int dot = serviceCanonical.lastIndexOf('.');
        return dot < 0 ? serviceCanonical : serviceCanonical.substring(dot + 1);
    }

    private List<SourceField> staticFields(SourceClassLike type) {
        List<SourceField> all = switch (type) {
            case SourceClass c -> c.fields();
            case SourceInterface i -> i.staticFields();
            case SourceRecord r -> r.staticFields();
            case SourceEnum e -> e.staticFields();
            default -> List.of();
        };
        return all.stream().filter(f -> f.modifiers().contains(Modifiers.STATIC)).toList();
    }

    @Nullable
    private FoundCodec findCodecOverride(SourceMethodParameter parameter) {
        SourceAnnotation annotation = parameter.findAnnotationInherited(Codec.class).orElse(null);
        if (annotation == null) {
            return null;
        }
        CodeClassType type = annotation.parameter("value").classValue();
        String field = annotation.isSet("field")
            ? (String) annotation.parameter("field").value()
            : "CODEC";
        return new FoundCodec(type, field);
    }

    @Nullable
    private Invocation findCodec(CodeType rawType, @Nullable FoundCodec codec) {
        CodeType type = rawType instanceof CodePrimitiveType primitive ? primitive.boxed() : rawType;
        if (!(type instanceof CodeClassType classType)) {
            return null;
        }

        CodeClassType nakedType = classType.withoutGenerics().withAnnotations();

        //1: compose codecs for parameterized collections
        if (classType.genericTypes() != null && !classType.genericTypes().isEmpty()) {
            Invocation collectionCodec = findCollectionCodec(nakedType, classType, codec);
            if (collectionCodec != null) {
                return collectionCodec;
            }
        }

        //2: try @Codec annotation
        if (codec != null) {
            return codec.getField();
        }

        //3: check if it is in KnownTypes
        FoundCodec knownTypesFoundCodec = KnownTypes.tryFindCodecField(nakedType);
        if (knownTypesFoundCodec != null) {
            return knownTypesFoundCodec.getField();
        }

        //4: check if it has static CODEC field
        SourceClassLike classLike = getClassLikeTypeFromClassType(nakedType);
        if (classLike == null) {
            return null;
        }
        List<SourceField> fields = staticFields(classLike);
        for (SourceField field : fields) {
            if (field.name().equals("CODEC")) {
                return classLike.toType().chainField("CODEC");
            }
        }
        return null;
    }

    @Nullable
    private SourceClassLike getClassLikeTypeFromClassType(CodeClassType type) {
        TypeElement element = processingEnv.getElementUtils().getTypeElement(type.fullyQualifiedName());
        if (element == null) {
            return null;
        }
        return new SourceMapUtil(this).parseClassElement(element);
    }

    @Nullable
    private Invocation findCollectionCodec(CodeClassType nakedType, CodeClassType classType,
        @Nullable FoundCodec codec) {
        String name = nakedType.identifiableName();
        if (name.equals(List.class.getName())) {
            CodeType rawType = typeArgument(classType, 0);
            assert rawType != null;
            Invocation element = findCodec(rawType, codec);
            return element == null ? null : element.chainMethod("list").toMethodInvocation();
        }
        if (name.equals(Set.class.getName())) {
            CodeType rawType = typeArgument(classType, 0);
            assert rawType != null;
            Invocation element = findCodec(rawType, codec);
            return element == null ? null : element.chainMethod("set").toMethodInvocation();
        }
        if (name.equals(Map.class.getName())) {
            CodeType rawType = typeArgument(classType, 0);
            assert rawType != null;
            Invocation key = findCodec(rawType, codec);
            CodeType type = typeArgument(classType, 1);
            assert type != null;
            Invocation value = findCodec(type, codec);
            return key == null || value == null ? null
                : key.chainMethod("mapValue", value).toMethodInvocation();
        }
        return null;
    }

    @Nullable
    private CodeType typeArgument(CodeClassType type, int index) {
        if (type.genericTypes() == null || type.genericTypes().size() <= index) {
            return null;
        }
        GenericEnclosure enclosure = type.genericTypes().get(index).enclosure();
        return enclosure == null ? null : enclosure.encloses();
    }

    private static String stripTrailingSlash(String baseUrl) {
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @Override
    public ProcessingEnvironment processingEnv() {
        return processingEnv;
    }

    public record MethodModel(String name, List<ParameterModel> parameters,
                              CodeType returnType, @Nullable Invocation returnCodec,
                              boolean returnsVoid, boolean hasArgs, boolean isNats,
                              boolean nullable, @Nullable String pathPrefix) {

    }

    public record ParameterModel(String name, ConvertToType type, Invocation codec, boolean nullable) {

    }
}
