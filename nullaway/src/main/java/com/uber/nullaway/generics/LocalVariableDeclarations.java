package com.uber.nullaway.generics;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Sets;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.tools.javac.code.Symbol;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.lang.model.element.ElementKind;
import org.jspecify.annotations.Nullable;

/**
 * Finds the declaration of a local variable of the compilation unit being analyzed. A pattern or
 * resource variable is not one, since javac gives each its own element kind, so it is never found.
 *
 * <p>The first lookup in a compilation unit walks it once and indexes every local variable
 * declaration it holds; later lookups in the same unit read the index, so a unit with many
 * diagnostics is walked once rather than once per diagnostic. The same walk notes the declarations
 * that share their type tree with another variable, as each variable of {@code List<?> a, b;} does,
 * or its element type, as {@code a} and {@code b} of {@code List<?> a, b[];} do. {@link #clear}
 * drops the index, which otherwise keeps the trees of the unit alive.
 */
final class LocalVariableDeclarations {

  /**
   * Receives each compilation unit just before it is indexed. Tests set it to count the walks; it
   * is {@code null} otherwise.
   */
  @VisibleForTesting static volatile @Nullable Consumer<CompilationUnitTree> indexListener;

  /** The compilation unit {@link #paths} indexes, or {@code null} before the first lookup. */
  private @Nullable CompilationUnitTree unit;

  private final Map<Symbol, TreePath> paths = new HashMap<>();

  /** The first variable declared with each element type tree of the indexed unit. */
  private final IdentityHashMap<Tree, VariableTree> firstByTypeTree = new IdentityHashMap<>();

  /** The declarations of the indexed unit whose element type tree another variable also has. */
  private final Set<VariableTree> sharingTypeTree = Sets.newIdentityHashSet();

  /**
   * Returns the path to the declaration of {@code variable} in {@code compilationUnit}, or {@code
   * null} where {@code variable} is not a local variable declared there.
   */
  @Nullable TreePath find(Symbol.VarSymbol variable, CompilationUnitTree compilationUnit) {
    if (variable.getKind() != ElementKind.LOCAL_VARIABLE) {
      return null;
    }
    if (unit != compilationUnit) {
      index(compilationUnit);
    }
    return paths.get(variable);
  }

  /**
   * Whether {@code declaration}, a local variable declaration of the compilation unit last passed
   * to {@link #find}, shares its element type tree with another variable.
   */
  boolean sharesTypeTree(VariableTree declaration) {
    return sharingTypeTree.contains(declaration);
  }

  /**
   * Returns {@code typeTree} without the array and annotation trees around its element type. javac
   * gives each variable of one declaration the same element type tree and wraps it in an array tree
   * of its own for brackets written after the name.
   */
  private static @Nullable Tree baseTypeTree(@Nullable Tree typeTree) {
    Tree base = typeTree;
    while (base instanceof ArrayTypeTree || base instanceof AnnotatedTypeTree) {
      base =
          base instanceof ArrayTypeTree array
              ? array.getType()
              : ((AnnotatedTypeTree) base).getUnderlyingType();
    }
    return base;
  }

  /** Forgets the indexed compilation unit. */
  void clear() {
    unit = null;
    paths.clear();
    firstByTypeTree.clear();
    sharingTypeTree.clear();
  }

  private void index(CompilationUnitTree compilationUnit) {
    Consumer<CompilationUnitTree> listener = indexListener;
    if (listener != null) {
      listener.accept(compilationUnit);
    }
    clear();
    unit = compilationUnit;
    new TreePathScanner<@Nullable Void, @Nullable Void>() {
      @Override
      public @Nullable Void visitVariable(VariableTree variable, @Nullable Void unused) {
        Symbol symbol = ASTHelpers.getSymbol(variable);
        if (symbol != null && symbol.getKind() == ElementKind.LOCAL_VARIABLE) {
          paths.put(symbol, getCurrentPath());
          Tree typeTree = baseTypeTree(variable.getType());
          if (typeTree != null) {
            VariableTree first = firstByTypeTree.putIfAbsent(typeTree, variable);
            if (first != null) {
              sharingTypeTree.add(first);
              sharingTypeTree.add(variable);
            }
          }
        }
        return super.visitVariable(variable, null);
      }
    }.scan(compilationUnit, null);
  }
}
