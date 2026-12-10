package com.intellij.plugins.thrift;

import com.intellij.plugins.thrift.index.ThriftDeclarationIndex;
import com.intellij.plugins.thrift.lang.psi.ThriftTopLevelDeclaration;
import consulo.annotation.component.ExtensionImpl;
import consulo.content.scope.SearchScope;
import consulo.ide.navigation.GotoClassOrTypeContributor;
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

/**
 * @author fkorotkov
 */
@ExtensionImpl
public class ThriftClassContributor implements GotoClassOrTypeContributor {
    @Override
    public void processNames(@Nonnull Predicate<String> processor, @Nonnull SearchScope searchScope, @Nullable IdFilter idFilter) {
        FileBasedIndex.getInstance().processAllKeys(ThriftDeclarationIndex.THRIFT_DECLARATION_INDEX, processor, searchScope, idFilter);
    }

    @Override
    public void processElementsWithName(
        @Nonnull String name,
        @Nonnull Predicate<NavigationItem> processor,
        @Nonnull FindSymbolParameters findSymbolParameters
    ) {
        PsiManager manager = PsiManager.getInstance(findSymbolParameters.getProject());
        FileBasedIndex.getInstance().getFilesWithKey(
            ThriftDeclarationIndex.THRIFT_DECLARATION_INDEX,
            Collections.singleton(name),
            file -> {
                PsiFile psiFile = manager.findFile(file);
                if (psiFile != null) {
                    for (PsiElement child : psiFile.getChildren()) {
                        if (child instanceof ThriftTopLevelDeclaration topLevelDecl
                            && name.equals(topLevelDecl.getName())
                            && !processor.test(topLevelDecl)) {
                            return false;
                        }
                    }
                }
                return true;
            },
            findSymbolParameters.getSearchScope()
        );
    }
}
