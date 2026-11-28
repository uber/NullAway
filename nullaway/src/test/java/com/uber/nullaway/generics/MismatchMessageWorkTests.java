package com.uber.nullaway.generics;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAway;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
                // BUG: Diagnostic contains: fix: declare l as List<? extends Object>
                Collection<? extends Object> c = l;
              }
              void argument() {
                List<?> l = make();
                // BUG: Diagnostic contains: fix: declare l as List<? extends Object>
                take(l);
              }
              Collection<? extends Object> returned() {
                List<?> l = make();
                // BUG: Diagnostic contains: fix: declare l as List<? extends Object>
                return l;
              }
            }
            """);
    assertWithMessage("compilation units walked for local declarations")
        .that(walks)
        .containsExactly("Test.java");
  }

  @Test
  public void aSuppressedMismatchCostsNoWalk() {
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
              @SuppressWarnings("NullAway")
              void assignment() {
                List<?> l = make();
                Collection<? extends Object> c = l;
              }
              @SuppressWarnings("NullAway")
              void argument() {
                List<?> l = make();
                take(l);
              }
              @SuppressWarnings("NullAway")
              Collection<? extends Object> returned() {
                List<?> l = make();
                return l;
              }
            }
            """);
    assertWithMessage("compilation units walked for local declarations").that(walks).isEmpty();
  }

  /**
   * Compiles {@code source} as {@code Test.java} in JSpecify mode, expecting the diagnostics its
   * {@code // BUG: Diagnostic contains:} comments mark and no others, and returns the file name of
   * each compilation unit indexed for local declarations, once per walk.
   */
  private List<String> walksWhileCompiling(String source) {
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
                  List.of("-XepOpt:NullAway:OnlyNullMarked=true")))
          .addSourceLines("Test.java", source)
          .doTest();
    } finally {
      LocalVariableDeclarations.indexListener = null;
    }
    return walks;
  }
}
