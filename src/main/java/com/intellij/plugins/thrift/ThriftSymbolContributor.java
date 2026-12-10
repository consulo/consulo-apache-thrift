package com.intellij.plugins.thrift;

import com.intellij.plugins.thrift.index.ThriftSubDeclarationIndex;
import com.intellij.plugins.thrift.lang.psi.ThriftDeclaration;
import com.intellij.plugins.thrift.lang.psi.ThriftTopLevelDeclaration;
import consulo.annotation.component.ExtensionImpl;
import consulo.content.scope.SearchScope;
import consulo.ide.navigation.GotoSymbolContributor;
import consulo.language.psi.PsiElement;
import consulo.language.psi.PsiFile;
import consulo.language.psi.PsiManager;
import consulo.language.psi.search.FindSymbolParameters;
import consulo.language.psi.stub.FileBasedIndex;
import consulo.language.psi.stub.IdFilter;
import consulo.navigation.NavigationItem;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.Collections;
import java.util.function.Predicate;

@ExtensionImpl
public class ThriftSymbolContributor implements GotoSymbolContributor {
    @Override
    public void processNames(@Nonnull Predicate<String> processor, @Nonnull SearchScope searchScope, @Nullable IdFilter idFilter) {
        FileBasedIndex.getInstance().processAllKeys(ThriftSubDeclarationIndex.THRIFT_DECLARATION_INDEX, processor, searchScope, idFilter);
    }

    @Override
    public void processElementsWithName(
        @Nonnull String className,
        @Nonnull Predicate<NavigationItem> processor,
        @Nonnull FindSymbolParameters findSymbolParameters
    ) {
        PsiManager manager = PsiManager.getInstance(findSymbolParameters.getProject());
        FileBasedIndex.getInstance().getFilesWithKey(
            ThriftSubDeclarationIndex.THRIFT_DECLARATION_INDEX,
            Collections.singleton(className),
            file -> {
                PsiFile psiFile = manager.findFile(file);
                if (psiFile != null) {
                    for (PsiElement child : psiFile.getChildren()) {
                        if (!(child instanceof ThriftTopLevelDeclaration topLevelDecl)) {
                            continue;
                        }
                        if (className != null && !className.equals(topLevelDecl.getName())) {
                            continue;
                        }
                        for (ThriftDeclaration declaration : topLevelDecl.findSubDeclarations()) {
                            String subName = declaration.getName();
                            if (subName != null && className.equals(subName) && !processor.test(declaration)) {
                                return false;
                            }
                        }
                    }
                }
                return true;
            },
            findSymbolParameters.getSearchScope()
        );
    }
}
