package dev.minestomUnited.invoke.processor;

import java.io.IOException;
import java.io.Writer;
import java.util.List;

import javax.annotation.processing.Filer;
import net.strokkur.jap.code.CodeGenUtil;
import net.strokkur.jap.code.classmodel.CodeClass;
import net.strokkur.jap.code.classmodel.CodeClassLike;
import net.strokkur.jap.code.documentation.AbstractDocumentationRenderer;
import net.strokkur.jap.code.documentation.MarkdownJavadocRenderer;
import net.strokkur.jap.code.visitor.imports.GatheredImports;
import net.strokkur.jap.code.visitor.imports.ImportGatheringVisitor;
import net.strokkur.jap.code.visitor.source.JavaSourcePrintingVisitor;

record ClientSource(CodeClass client, List<CodeClassLike> nestedTypes) {

    void writeTo(Filer filer) throws IOException {
        String source = CodeGenUtil.createJavaFile(client);
        // Share the client's imports so types used only by members stay fully qualified.
        GatheredImports imports = client.accept(new ImportGatheringVisitor());
        AbstractDocumentationRenderer.Context context = AbstractDocumentationRenderer.createContext(client.classType().codePackage(), imports.imports());
        JavaSourcePrintingVisitor printer = new JavaSourcePrintingVisitor(() -> new MarkdownJavadocRenderer(context), imports, "  ", "  ");

        int closingBrace = source.lastIndexOf('}');
        try (Writer writer = filer.createSourceFile(client.classType().fullyQualifiedName()).openWriter()) {
            writer.write(source, 0, closingBrace);
            for (CodeClassLike nested : nestedTypes) {
                writer.write("\n");
                writer.write(nested.accept(printer).toString().indent(2));
            }
            writer.write(source.substring(closingBrace));
        }
    }
}
