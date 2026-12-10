package com.intellij.plugins.thrift.util;

import com.intellij.plugins.thrift.ThriftClassContributor;
import com.intellij.plugins.thrift.ThriftFileType;
import com.intellij.plugins.thrift.lang.psi.*;
import consulo.annotation.access.RequiredReadAction;
import consulo.annotation.access.RequiredWriteAction;
import consulo.application.Application;
import consulo.ide.navigation.ChooseByNameContributor;
import consulo.ide.navigation.GotoClassOrTypeContributor;
import consulo.language.impl.psi.LeafPsiElement;
import consulo.language.psi.*;
import consulo.language.psi.path.FileReferenceSet;
import consulo.module.content.ProjectRootManager;
import consulo.navigation.NavigationItem;
import consulo.util.io.FileUtil;
import consulo.util.io.PathUtil;
import consulo.util.lang.StringUtil;
import consulo.util.lang.ref.SimpleReference;
import consulo.virtualFileSystem.VirtualFile;
import consulo.virtualFileSystem.fileType.FileType;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * @author fkorotkov
 */
public class ThriftPsiUtil {
    @Nullable
    @RequiredReadAction
    public static PsiFile resolveInclude(@Nullable ThriftInclude include) {
        if (include == null) {
            return null;
        }
        PsiFileSystemItem target = getReferenceSet(include).resolve();
        if (target instanceof PsiFile) {
            return (PsiFile) target;
        }
        // check current dir
        PsiFile psiFile = include.getContainingFile();
        if (psiFile == null) {
            return null;
        }
        PsiDirectory directory = psiFile.getContainingDirectory();
        String includePath = include.getPath();
        PsiFile fileInDir = directory != null ? directory.findFile(PathUtil.getFileName(includePath)) : null;
        if (fileInDir != null) {
            return fileInDir;
        }

        ProjectRootManager rootManager = ProjectRootManager.getInstance(include.getProject());
        VirtualFile[] contentRoots = rootManager.getContentSourceRoots();
        for (VirtualFile contentRoot : contentRoots) {
            VirtualFile includedVirtualFile = contentRoot.findFileByRelativePath(includePath);
            if (includedVirtualFile != null) {
                return include.getManager().findFile(includedVirtualFile);
            }
        }

        return null;
    }

    @Nonnull
    @RequiredReadAction
    public static PsiReference[] getReferences(@Nonnull ThriftInclude include) {
        return getReferenceSet(include).getAllReferences();
    }

    @Nonnull
    @RequiredReadAction
    private static FileReferenceSet getReferenceSet(@Nonnull ThriftInclude include) {
        PsiElement element = include.getLastChild();
        String path = getPath(include);
        return new FileReferenceSet(
            path, include, element.getStartOffsetInParent() + 1, null, true, true, new FileType[]{ThriftFileType.INSTANCE}
        );
    }

    @Nonnull
    @RequiredReadAction
    public static String getPath(ThriftInclude include) {
        PsiElement element = include.getLastChild();
        return StringUtil.unquoteString(element.getText());
    }

    @Nonnull
    @RequiredReadAction
    public static PsiReference[] getReferences(ThriftCustomType type) {
        String text = type.getText();
        int index = text.lastIndexOf(".");
        if (index == -1) {
            return new PsiReference[]{new ThriftTypeReference(type, 0)};
        }
        else {
            return new PsiReference[]{
                new ThriftPrefixReference(type, index),
                new ThriftTypeReference(type, index + 1)
            };
        }
    }

    @Nullable
    @RequiredReadAction
    public static ThriftDefinitionName findDeclaration(@Nonnull String name, @Nullable PsiFile containingFile) {
        if (containingFile == null) {
            return null;
        }
        SimpleReference<ThriftDefinitionName> result = new SimpleReference<>();
        processDeclarations(
            containingFile,
            declaration -> {
                if (name.equals(declaration.getName())) {
                    result.set(declaration.getIdentifier());
                    return false;
                }
                return true;
            }
        );
        return result.get();
    }

    @RequiredReadAction
    public static void processDeclarations(@Nullable PsiFile psiFile, @Nonnull Predicate<ThriftDeclaration> processor) {
        processElements(psiFile, processor, ThriftDeclaration.class);
    }

    @Nullable
    @RequiredReadAction
    public static ThriftInclude findImportByPrefix(@Nonnull PsiFile psiFile, @Nonnull String fileName) {
        SimpleReference<ThriftInclude> result = new SimpleReference<>();
        processIncludes(psiFile, include -> {
            String path = include.getPath();
            if (FileUtil.getNameWithoutExtension(path).endsWith(fileName)) {
                result.set(include);
                return false;
            }
            return true;
        });
        return result.get();
    }

    @RequiredReadAction
    public static void processIncludes(@Nullable PsiFile psiFile, @Nonnull Predicate<ThriftInclude> processor) {
        processElements(psiFile, processor, ThriftInclude.class);
    }

    @RequiredReadAction
    @SuppressWarnings("unchecked")
    public static <T> void processElements(@Nullable PsiFile psiFile, @Nonnull Predicate<T> processor, Class<? extends T> clazz) {
        if (psiFile == null) {
            return;
        }
        for (PsiElement child : psiFile.getChildren()) {
            if (clazz.isInstance(child) && !processor.test((T) child)) {
                break;
            }
        }
    }

    @Nonnull
    @RequiredReadAction
    public static List<NavigatablePsiElement> findImplementations(ThriftDefinitionName definitionName) {
        List<NavigatablePsiElement> implementations = new ArrayList<>();
        processImplementations(definitionName, element -> {
            implementations.add(element);
            return true;
        });
        return implementations;
    }

    @RequiredReadAction
    public static void processImplementations(ThriftDefinitionName definitionName, @Nonnull Predicate<NavigatablePsiElement> processor) {
        String name = definitionName.getText();
        for (ChooseByNameContributor contributor : Application.get().getExtensionList(GotoClassOrTypeContributor.class)) {
            if (!(contributor instanceof ThriftClassContributor)) {
                for (NavigationItem navigationItem : contributor.getItemsByName(name, name, definitionName.getProject(), false)) {
                    if (navigationItem instanceof NavigatablePsiElement navElem && !processor.test(navElem)) {
                        return;
                    }
                }
            }
        }
    }

    @Nonnull
    @RequiredWriteAction
    public static PsiElement setName(@Nonnull ThriftDefinitionName definitionName, String name) {
        if (definitionName.getFirstChild() instanceof LeafPsiElement leafElem) {
            leafElem.replaceWithText(name);
        }
        return definitionName;
    }

    @Nullable
    @RequiredReadAction
    public static String getName(@Nonnull ThriftDefinitionName definitionName) {
        return definitionName.getText();
    }

    @Nonnull
    public static PsiElement getNameIdentifier(@Nonnull ThriftDefinitionName definitionName) {
        return definitionName;
    }
}
