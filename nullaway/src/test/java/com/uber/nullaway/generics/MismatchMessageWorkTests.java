package com.uber.nullaway.generics;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAway;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.Test;

/**
 * Building a generic nullability mismatch message reruns the check over both types, so it is
 * skipped for a mismatch whose error is suppressed, and each path it follows links to the path it
 * extends rather than copying it.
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
              import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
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

  // a path that copied the steps above it would cost time and memory quadratic in the depth of the
  // type it walks; these are the fields a path that shares its parent needs, and no others
  @Test
  public void eachDescentLinksToThePathItExtends() {
    TypePath path = TypePath.root();
    for (int i = 0; i < 50; i++) {
      TypePath next = path.then(TypePath.Step.typeArgument(i, null));
      assertWithMessage("parent of the path at depth %s", i + 1)
          .that(next.parent())
          .isSameInstanceAs(path);
      path = next;
    }
    assertWithMessage("type argument indices of the steps, root first")
        .that(path.steps().stream().map(TypePath.Step::index).toList())
        .containsExactlyElementsIn(IntStream.range(0, 50).boxed().toList())
        .inOrder();
    assertWithMessage("instance fields of TypePath")
        .that(
            Arrays.stream(TypePath.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .map(Field::getName)
                .toList())
        .containsExactly("parent", "last", "depth");
  }
}
