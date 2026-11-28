package com.uber.nullaway.generics;

import com.google.common.annotations.VisibleForTesting;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.tools.javac.code.Symbol;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.lang.model.element.ElementKind;
import org.jspecify.annotations.Nullable;

/**
 * Finds the declaration of a local variable of the compilation unit being analyzed.
 *
 * <p>The first lookup in a compilation unit walks it once and indexes every local variable
 * declaration it holds; later lookups in the same unit read the index, so a unit with many
 * diagnostics is walked once rather than once per diagnostic. {@link #clear} drops the index, which
 * otherwise keeps the trees of the unit alive.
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

  /** Forgets the indexed compilation unit. */
  void clear() {
    unit = null;
    paths.clear();
  }

  private void index(CompilationUnitTree compilationUnit) {
    Consumer<CompilationUnitTree> listener = indexListener;
    if (listener != null) {
      listener.accept(compilationUnit);
    }
    paths.clear();
    unit = compilationUnit;
    new TreePathScanner<@Nullable Void, @Nullable Void>() {
      @Override
      public @Nullable Void visitVariable(VariableTree variable, @Nullable Void unused) {
        Symbol symbol = ASTHelpers.getSymbol(variable);
        if (symbol != null && symbol.getKind() == ElementKind.LOCAL_VARIABLE) {
          paths.put(symbol, getCurrentPath());
        }
        return super.visitVariable(variable, null);
      }
    }.scan(compilationUnit, null);
  }
}
