package com.intellij.plugins.thrift.lang.psi;

import com.intellij.plugins.thrift.util.ThriftPsiUtil;
import consulo.annotation.access.RequiredReadAction;
import consulo.document.util.TextRange;
import consulo.language.editor.completion.lookup.LookupElementBuilder;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiReferenceBase;
import consulo.util.collection.ArrayUtil;
import consulo.util.io.FileUtil;
import consulo.util.io.PathUtil;
import consulo.util.lang.Pair;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * @author fkorotkov
 */
public class ThriftTypeReference extends PsiReferenceBase<ThriftCustomType> {
    @RequiredReadAction
    public ThriftTypeReference(@Nonnull ThriftCustomType element, int offset) {
        super(element, TextRange.create(offset, element.getTextLength()));
    }

    @Nullable
    @Override
    @RequiredReadAction
    public PsiElement resolve() {
        return processComponentAndFile(pair -> pair != null ? ThriftPsiUtil.findDeclaration(pair.getFirst(), pair.getSecond()) : null);
    }

    @Nonnull
    @Override
    @RequiredReadAction
    public Object[] getVariants() {
        Object[] result = processComponentAndFile(pair -> {
            List<Object> result1 = new ArrayList<>();
            PsiFile psiFile = pair.getSecond();
            ThriftPsiUtil.processDeclarations(psiFile, declaration -> {
                result1.add(declaration);
                return true;
            });
            if (isSimple()) {
                ThriftPsiUtil.processIncludes(getElement().getContainingFile(), include -> {
                    String path = include.getPath();
                    String fileName = PathUtil.getFileName(path);
                    result1.add(LookupElementBuilder.create(FileUtil.getNameWithoutExtension(fileName)));
                    return true;
                });
            }
            return ArrayUtil.toObjectArray(result1);
        });
        return result != null ? result : PsiElement.EMPTY_ARRAY;
    }

    private boolean isSimple() {
        return getRangeInElement().getStartOffset() == 0;
    }

    @Nullable
    @RequiredReadAction
    private <T> T processComponentAndFile(@Nonnull @RequiredReadAction Function<Pair<String, PsiFile>, T> fun) {
        String name = getElement().getText();
        int index = getRangeInElement().getStartOffset();
        if (index > 0) {
            String fileName = name.substring(0, index - 1);
            String componentName = name.substring(index);
            ThriftInclude include = ThriftPsiUtil.findImportByPrefix(getElement().getContainingFile(), fileName);
            PsiFile includedFile = ThriftPsiUtil.resolveInclude(include);
            return includedFile != null ? fun.apply(Pair.create(componentName, includedFile)) : null;
        }
        else {
            return fun.apply(Pair.create(name, getElement().getContainingFile()));
        }
    }
}
