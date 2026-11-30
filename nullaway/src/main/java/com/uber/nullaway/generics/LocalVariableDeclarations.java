package com.uber.nullaway.generics;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.collect.Sets;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.AnnotatedTypeTree;
import com.sun.source.tree.ArrayTypeTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.lang.model.element.ElementKind;
import org.jspecify.annotations.Nullable;

/**
 * Finds the declaration of a local variable of the compilation unit being analyzed. A pattern or
 * resource variable is not one, since javac gives each its own element kind, so it is never found;
 * the values assigned to a resource variable are recorded all the same.
 *
 * <p>The first lookup in a compilation unit walks it once and indexes every local variable
 * declaration it holds; later lookups in the same unit read the index, so a unit with many
 * diagnostics is walked once rather than once per diagnostic. The same walk notes the declarations
 * that share their type tree with another variable, as each variable of {@code List<?> a, b;} does,
 * or its element type, as {@code a} and {@code b} of {@code List<?> a, b[];} do, and records the
 * values assigned to each local or resource variable: its initializer and the right-hand side of
 * each {@code l = expr}. {@link #clear} drops the index, which otherwise keeps the trees of the
 * unit alive.
 */
final class LocalVariableDeclarations {

  /**
   * Receives each compilation unit just before it is indexed. Tests set it to count the walks; it
   * is {@code null} otherwise.
   */
  @VisibleForTesting static volatile @Nullable Consumer<CompilationUnitTree> indexListener;

  /**
   * Receives each value whose acceptance {@link #acceptance} computes rather than reads from its
   * cache. Tests set it to count the checks; it is {@code null} otherwise.
   */
  @VisibleForTesting static volatile @Nullable Consumer<Tree> acceptanceListener;

  /**
   * Receives the leaf of each path {@link #onSite} rebuilds. Tests set it to count the rebuilds; it
   * is {@code null} otherwise.
   */
  @VisibleForTesting static volatile @Nullable Consumer<Tree> rebuildListener;

  /** The compilation unit {@link #paths} indexes, or {@code null} before the first lookup. */
  private @Nullable CompilationUnitTree unit;

  private final Map<Symbol, TreePath> paths = new HashMap<>();

  /** The first variable declared with each element type tree of the indexed unit. */
  private final IdentityHashMap<Tree, VariableTree> firstByTypeTree = new IdentityHashMap<>();

  /** The declarations of the indexed unit whose element type tree another variable also has. */
  private final Set<VariableTree> sharingTypeTree = Sets.newIdentityHashSet();

  /**
   * The paths to the initializer of each local or resource variable of the indexed unit and to the
   * right-hand side of each simple assignment to it, in source order. A variable with neither has
   * no entry.
   */
  private final Map<Symbol, List<TreePath>> assignedValues = new HashMap<>();

  /** The variables of the enhanced {@code for} loops of the indexed unit. */
  private final Set<Symbol> loopVariables = new HashSet<>();

  /**
   * Whether the check accepts each value of the indexed unit against a rewritten type, keyed by the
   * value's tree and the rewritten type's {@code toString()}, which qualifies every name and keeps
   * every annotation. An unknown result is not kept.
   */
  private final IdentityHashMap<Tree, Map<String, Boolean>> acceptances = new IdentityHashMap<>();

  /**
   * Returns the path to the declaration of {@code variable} in {@code compilationUnit}, or {@code
   * null} where {@code variable} is not a local variable declared there.
   */
  @Nullable TreePath find(Symbol.VarSymbol variable, CompilationUnitTree compilationUnit) {
    if (variable.getKind() != ElementKind.LOCAL_VARIABLE) {
      return null;
    }
    indexOnce(compilationUnit);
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
   * Whether {@code variable}, a local variable of the compilation unit last indexed, is the
   * variable of an enhanced {@code for} loop.
   */
  boolean isLoopVariable(Symbol.VarSymbol variable) {
    return loopVariables.contains(variable);
  }

  /**
   * Returns the paths to the values assigned to {@code variable}, a local or resource variable
   * declared in {@code compilationUnit}: its initializer and the right-hand side of each simple
   * assignment to it, in source order. The variable of an enhanced {@code for} loop takes each
   * element of the loop's expression without a tree of its own, so only the assignments to it are
   * returned.
   *
   * <p>A path is the one the walk recorded, so its enclosing paths are not those of the site being
   * analyzed; {@link #onSite} rebuilds it before anything computes a type on it.
   */
  List<TreePath> assignedValues(Symbol.VarSymbol variable, CompilationUnitTree compilationUnit) {
    indexOnce(compilationUnit);
    return assignedValues.getOrDefault(variable, List.of());
  }

  /**
   * Returns a function that rebuilds a path {@link #assignedValues} returns on {@code site}, from
   * the deepest tree the two share, so that a path into the method {@code site} is in shares its
   * enclosing paths with {@code site}. A dataflow run keyed on the path to that method is then
   * reused rather than repeated. The ancestors of {@code site} are collected on the first call.
   */
  static Function<TreePath, TreePath> onSite(TreePath site) {
    return new Function<>() {
      private @Nullable IdentityHashMap<Tree, TreePath> siteAncestors;

      @Override
      public TreePath apply(TreePath value) {
        IdentityHashMap<Tree, TreePath> ancestors = siteAncestors;
        if (ancestors == null) {
          ancestors = new IdentityHashMap<>();
          for (TreePath path = site; path != null; path = path.getParentPath()) {
            ancestors.put(path.getLeaf(), path);
          }
          siteAncestors = ancestors;
        }
        Consumer<Tree> listener = rebuildListener;
        if (listener != null) {
          listener.accept(value.getLeaf());
        }
        return rebuild(value, ancestors);
      }
    };
  }

  /**
   * Returns a path with the leaves of {@code path} whose enclosing paths, from the deepest tree
   * {@code path} shares with {@code siteAncestors}, are those of {@code siteAncestors}. Both paths
   * start at the same compilation unit, so they share at least its tree.
   */
  private static TreePath rebuild(TreePath path, IdentityHashMap<Tree, TreePath> siteAncestors) {
    List<Tree> below = new ArrayList<>();
    TreePath shared = path;
    while (!siteAncestors.containsKey(shared.getLeaf())) {
      below.add(shared.getLeaf());
      shared = shared.getParentPath();
    }
    TreePath result = siteAncestors.get(shared.getLeaf());
    for (int i = below.size() - 1; i >= 0; i--) {
      result = new TreePath(result, below.get(i));
    }
    return result;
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

  /**
   * Whether {@code symbol} is a local or resource variable, the kinds whose values are recorded.
   */
  static boolean isLocalOrResource(Symbol symbol) {
    return symbol.getKind() == ElementKind.LOCAL_VARIABLE
        || symbol.getKind() == ElementKind.RESOURCE_VARIABLE;
  }

  /**
   * Returns whether the check accepts {@code value}, a value of a local or resource variable of the
   * indexed unit, against {@code type}, as {@code check} computes it. A definite result is computed
   * once per value and type, however many diagnostics read the variable; an unknown one, {@code
   * null}, is computed again, since an inference that has not run yet may run before the next read.
   */
  @Nullable Boolean acceptance(Tree value, Type type, Supplier<@Nullable Boolean> check) {
    Map<String, Boolean> byType = acceptances.computeIfAbsent(value, unused -> new HashMap<>());
    String key = type.toString();
    Boolean known = byType.get(key);
    if (known != null) {
      return known;
    }
    Consumer<Tree> listener = acceptanceListener;
    if (listener != null) {
      listener.accept(value);
    }
    Boolean computed = check.get();
    if (computed != null) {
      byType.put(key, computed);
    }
    return computed;
  }

  /** Forgets the indexed compilation unit. */
  void clear() {
    unit = null;
    paths.clear();
    firstByTypeTree.clear();
    sharingTypeTree.clear();
    assignedValues.clear();
    loopVariables.clear();
    acceptances.clear();
  }

  /** Indexes {@code compilationUnit} unless it is the unit indexed last. */
  private void indexOnce(CompilationUnitTree compilationUnit) {
    if (unit != compilationUnit) {
      index(compilationUnit);
    }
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
        // a value is the initializer of a local or resource variable, or an assignment to one
        ExpressionTree initializer = variable.getInitializer();
        if (initializer != null && symbol != null && isLocalOrResource(symbol)) {
          recordValue(symbol, initializer);
        }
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
          // a loop body cannot be a declaration, so a declaration under the loop is its variable
          if (getCurrentPath().getParentPath().getLeaf() instanceof EnhancedForLoopTree) {
            loopVariables.add(symbol);
          }
        }
        return super.visitVariable(variable, null);
      }

      @Override
      public @Nullable Void visitAssignment(AssignmentTree assignment, @Nullable Void unused) {
        Symbol symbol = ASTHelpers.getSymbol(assignment.getVariable());
        if (symbol != null && isLocalOrResource(symbol)) {
          recordValue(symbol, assignment.getExpression());
        }
        return super.visitAssignment(assignment, null);
      }

      // records the path to value, a child of the current tree, assigned to local
      private void recordValue(Symbol local, ExpressionTree value) {
        assignedValues
            .computeIfAbsent(local, unused -> new ArrayList<>())
            .add(new TreePath(getCurrentPath(), value));
      }
    }.scan(compilationUnit, null);
  }
}
