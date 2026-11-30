package com.uber.nullaway.generics;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAway;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.Test;

/**
 * Building a generic nullability mismatch message walks the compilation unit to find the local
 * variable a fix rewrites. The walk happens at most once per unit, and not at all for a mismatch
 * whose error is suppressed. Whether the check accepts a value of that local against the rewritten
 * type is computed once per value and type, however many diagnostics read the local, and the path
 * to a value is rebuilt only where that is computed.
 */
public class MismatchMessageWorkTests {

  @Test
  public void oneWalkOfTheCompilationUnitServesEveryLocalFix() {
    List<String> walks =
        walksWhileCompiling(
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              void assignment() {
                List<?> l = new ArrayList<String>();
                // BUG: Diagnostic contains: declare l as List<? extends Object>
                Collection<? extends Object> c = l;
              }
              void argument() {
                List<?> l = new ArrayList<String>();
                // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
                take(l);
              }
              Collection<? extends Object> returned() {
                List<?> l = new ArrayList<String>();
                // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
                return l;
              }
            }
            """);
    assertWithMessage("compilation units walked for local declarations")
        .that(walks)
        .containsExactly("Test.java");
  }

  @Test
  public void eachValueOfALocalIsCheckedOnceHoweverManyDiagnosticsReadIt() {
    List<String> checks = Collections.synchronizedList(new ArrayList<>());
    LocalVariableDeclarations.acceptanceListener = value -> checks.add(value.toString());
    try {
      compile(
          """
          import java.util.ArrayList;
          import java.util.Collection;
          import java.util.LinkedList;
          import java.util.List;
          import org.jspecify.annotations.NullMarked;
          @NullMarked
          class Test {
            static void take(Collection<? extends Object> c) {}
            void everyValueAccepts() {
              List<?> l = new ArrayList<String>();
              l = new ArrayList<Integer>();
              l = new LinkedList<String>();
              // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
              take(l);
              // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
              take(l);
              // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
              take(l);
            }
            void oneValueIsUnknown() {
              List<?> l = new ArrayList<Long>();
              l = new LinkedList<Long>();
              // BUG: Diagnostic contains: incompatible nullability
              take(l);
              // BUG: Diagnostic contains: incompatible nullability
              take(l);
              // BUG: Diagnostic contains: incompatible nullability
              take(l);
              l = List.of("b");
            }
          }
          """);
    } finally {
      LocalVariableDeclarations.acceptanceListener = null;
    }
    assertWithMessage(
            "values whose acceptance was computed rather than read from the cache; a definite"
                + " result is kept, and the unknown one, a call whose inference runs only after"
                + " the reads, is computed for each read")
        .that(checks)
        .containsExactly(
            "new ArrayList<String>()",
            "new ArrayList<Integer>()",
            "new LinkedList<String>()",
            "new ArrayList<Long>()",
            "new LinkedList<Long>()",
            "List.of(\"b\")",
            "List.of(\"b\")",
            "List.of(\"b\")");
  }

  @Test
  public void aValuePathIsRebuiltOnlyWhereItsAcceptanceIsComputed() {
    List<String> rebuilds = Collections.synchronizedList(new ArrayList<>());
    LocalVariableDeclarations.rebuildListener = value -> rebuilds.add(value.toString());
    try {
      compile(
          """
          import org.jspecify.annotations.NullMarked;
          import org.jspecify.annotations.Nullable;
          @NullMarked
          class Test {
            interface Source<T extends @Nullable Object> {
              T get();
            }
            static void take(Source<? extends Object> s) {}
            void lambdaInitializer(Source<String> a, Source<Integer> b) {
              Source<?> s = () -> "x";
              s = a;
              s = b;
              // BUG: Diagnostic contains: incompatible nullability
              take(s);
              // BUG: Diagnostic contains: incompatible nullability
              take(s);
              // BUG: Diagnostic contains: incompatible nullability
              take(s);
            }
          }
          """);
    } finally {
      LocalVariableDeclarations.rebuildListener = null;
    }
    assertWithMessage(
            "value paths rebuilt; the acceptance of a and b is kept after the first read, and that"
                + " of the lambda is unknown, so only the lambda is checked again")
        .that(rebuilds)
        .containsExactly("()->\"x\"", "a", "b", "()->\"x\"", "()->\"x\"")
        .inOrder();
  }

  @Test
  public void aParameterOrFieldSourceCostsNoWalk() {
    List<String> walks =
        walksWhileCompiling(
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              List<?> field = List.of();
              static void take(Collection<? extends Object> c) {}
              void parameter(List<?> l) {
                // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
                take(l);
              }
              void field() {
                // BUG: Diagnostic contains: possible fix: declare field as List<? extends Object>
                take(field);
              }
            }
            """);
    assertWithMessage(
            "only a local variable gets an edit, so a parameter or a field source is never looked up")
        .that(walks)
        .isEmpty();
  }

  @Test
  public void aMismatchInAnExcludedNestedClassCostsNoWalk() {
    List<String> walks =
        walksWhileCompiling(
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              @interface Excluded {}
              static void take(Collection<? extends Object> c) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              @Excluded
              static class Inner {
                void assignment() {
                  List<?> l = make();
                  Collection<? extends Object> c = l;
                }
                void argument() {
                  List<?> l = make();
                  take(l);
                }
                Collection<? extends Object> returned() {
                  List<?> l = make();
                  return l;
                }
              }
            }
            """,
            "-XepOpt:NullAway:ExcludedClassAnnotations=Test.Excluded");
    assertWithMessage(
            "NullAway checks an excluded nested class and drops its errors as suppressed, so no"
                + " message is built for them and no compilation unit is walked")
        .that(walks)
        .isEmpty();
  }

  /**
   * Compiles {@code source} as {@code Test.java} in JSpecify mode with {@code extraArgs}, expecting
   * the diagnostics its {@code // BUG: Diagnostic contains:} comments mark and no others, and
   * returns the file name of each compilation unit indexed for local declarations, once per walk.
   */
  private List<String> walksWhileCompiling(String source, String... extraArgs) {
    List<String> walks = Collections.synchronizedList(new ArrayList<>());
    LocalVariableDeclarations.indexListener =
        unit -> {
          String path = unit.getSourceFile().getName();
          walks.add(path.substring(path.lastIndexOf('/') + 1));
        };
    try {
      compile(source, extraArgs);
    } finally {
      LocalVariableDeclarations.indexListener = null;
    }
    return walks;
  }

  /**
   * Compiles {@code source} as {@code Test.java} in JSpecify mode with {@code extraArgs}, expecting
   * the diagnostics its {@code // BUG: Diagnostic contains:} comments mark and no others.
   */
  private void compile(String source, String... extraArgs) {
    CompilationTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Stream.concat(
                        Stream.of("-XepOpt:NullAway:OnlyNullMarked=true"), Stream.of(extraArgs))
                    .toList()))
        .addSourceLines("Test.java", source)
        .doTest();
  }
}
