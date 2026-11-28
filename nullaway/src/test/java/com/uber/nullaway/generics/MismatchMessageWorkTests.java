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
 * whose error is suppressed.
 */
public class MismatchMessageWorkTests {

  @Test
  public void oneWalkOfTheCompilationUnitServesEveryLocalFix() {
    List<String> walks =
        walksWhileCompiling(
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              void assignment() {
                List<?> l = make();
                // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
                Collection<? extends Object> c = l;
              }
              void argument() {
                List<?> l = make();
                // BUG: Diagnostic contains: possible fix: declare l as List<? extends Object>
                take(l);
              }
              Collection<? extends Object> returned() {
                List<?> l = make();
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
      CompilationTestHelper.newInstance(NullAway.class, getClass())
          .setArgs(
              JSpecifyJavacConfig.withJSpecifyModeArgs(
                  Stream.concat(
                          Stream.of("-XepOpt:NullAway:OnlyNullMarked=true"), Stream.of(extraArgs))
                      .toList()))
          .addSourceLines("Test.java", source)
          .doTest();
    } finally {
      LocalVariableDeclarations.indexListener = null;
    }
    return walks;
  }
}
