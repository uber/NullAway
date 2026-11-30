package com.uber.nullaway.generics;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAway;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.Test;

/**
 * Building a generic nullability mismatch message reruns the check over both types, so it is
 * skipped for a mismatch whose error is suppressed, and the paths it follows cost one stored step
 * per level of a type, however deep.
 */
public class MismatchMessageWorkTests {

  @Test
  public void aMismatchInAnExcludedNestedClassBuildsNoMessage() {
    AtomicInteger builds = new AtomicInteger();
    NullabilityMismatchMessage.buildListener = builds::incrementAndGet;
    try {
      CompilationTestHelper.newInstance(NullAway.class, getClass())
          .setArgs(
              JSpecifyJavacConfig.withJSpecifyModeArgs(
                  List.of(
                      "-XepOpt:NullAway:OnlyNullMarked=true",
                      "-XepOpt:NullAway:ExcludedClassAnnotations=Test.Excluded")))
          .addSourceLines(
              "Test.java",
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
                    take(make());
                  }
                  Collection<? extends Object> returned() {
                    return make();
                  }
                }
                void reported() {
                  // BUG: Diagnostic contains: incompatible nullability in type argument for E of Collection
                  take(make());
                }
              }
              """)
          .doTest();
    } finally {
      NullabilityMismatchMessage.buildListener = null;
    }
    assertWithMessage(
            "NullAway checks an excluded nested class and drops its errors as suppressed, so only"
                + " the mismatch outside it builds a message")
        .that(builds.get())
        .isEqualTo(1);
  }

  @Test
  public void eachDescentStoresOneStepHoweverDeepThePath() {
    int depth = 50;
    AtomicInteger stored = new AtomicInteger();
    TypePath.stepsStoredListener = stored::addAndGet;
    TypePath path = TypePath.root();
    try {
      for (int i = 0; i < depth; i++) {
        path = path.then(TypePath.Step.typeArgument(i, null));
      }
    } finally {
      TypePath.stepsStoredListener = null;
    }
    assertWithMessage("steps stored to reach depth %s, one per descent", depth)
        .that(stored.get())
        .isEqualTo(depth);
    assertWithMessage("type argument indices of the steps, root first")
        .that(path.steps().stream().map(TypePath.Step::index).toList())
        .containsExactlyElementsIn(IntStream.range(0, depth).boxed().toList())
        .inOrder();
  }
}
