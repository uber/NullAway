package com.uber.nullaway.generics;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.sun.management.ThreadMXBean;
import com.uber.nullaway.NullAway;
import java.lang.management.ManagementFactory;
import java.lang.ref.Reference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.Assume;
import org.junit.Test;

/**
 * Building a generic nullability mismatch message reruns the check over both types, so it is
 * skipped for a mismatch whose error is suppressed, and each path it follows links to the path it
 * extends rather than copying it.
 */
public class MismatchMessageWorkTests {

  /** Makes the measured path escape so the JVM keeps its allocations. */
  private volatile TypePath measuredPath = TypePath.root();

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
  public void theWrittenAndViewedSourceReuseTheSameDeclaredView() {
    List<String> views = new ArrayList<>();
    NullabilityMismatches.declaredViewListener =
        (subtype, supertype) ->
            views.add(subtype.getSimpleName() + " as " + supertype.getSimpleName());
    try {
      CompilationTestHelper.newInstance(NullAway.class, getClass())
          .setArgs(
              JSpecifyJavacConfig.withJSpecifyModeArgs(
                  List.of("-XepOpt:NullAway:OnlyNullMarked=true")))
          .addSourceLines(
              "Test.java",
              """
              import org.jspecify.annotations.NullMarked;
              import org.jspecify.annotations.Nullable;
              @NullMarked
              class Test {
                interface Box<T> {}
                interface Base<T extends @Nullable Object> {}
                interface Alias extends Base<@Nullable String> {}
                interface Written extends Box<Alias> {}
                static void take(Box<? extends Base<String>> value) {}
                void test(Written value) {
                  // BUG: Diagnostic contains: incompatible nullability
                  take(value);
                }
              }
              """)
          .doTest();
    } finally {
      NullabilityMismatches.declaredViewListener = null;
    }
    assertWithMessage("declared supertype views computed for the mismatch")
        .that(views)
        .containsExactly("Written as Box", "Alias as Base");
  }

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
  }

  @Test
  public void pathAllocationGrowsLinearlyWithDepth() {
    var threads = ManagementFactory.getThreadMXBean();
    Assume.assumeTrue(
        "The JVM exposes per-thread allocation statistics", threads instanceof ThreadMXBean);
    ThreadMXBean allocations = (ThreadMXBean) threads;
    Assume.assumeTrue(
        "The JVM measures allocations for the current thread",
        allocations.isThreadAllocatedMemorySupported()
            && allocations.getCurrentThreadAllocatedBytes() >= 0);

    int shallowDepth = 1024;
    int deepDepth = 4 * shallowDepth;
    allocatedBytes(allocations, deepDepth);
    long shallowBytes = allocatedBytes(allocations, shallowDepth);
    long deepBytes = allocatedBytes(allocations, deepDepth);
    assertWithMessage("bytes allocated by %s path descents", shallowDepth)
        .that(shallowBytes)
        .isGreaterThan(0);
    // Four times the depth costs about four times the allocation. Copying all prefixes costs
    // about sixteen times as much.
    assertWithMessage(
            "bytes allocated by %s path descents (%s descents allocated %s bytes)",
            deepDepth, shallowDepth, shallowBytes)
        .that(deepBytes)
        .isAtMost(6 * shallowBytes);
  }

  /** Counts bytes allocated while appending the same step to a path {@code depth} times. */
  private long allocatedBytes(ThreadMXBean allocations, int depth) {
    TypePath.Step step = TypePath.Step.arrayElement();
    TypePath path = TypePath.root();
    long start = allocations.getCurrentThreadAllocatedBytes();
    for (int i = 0; i < depth; i++) {
      path = path.then(step);
    }
    measuredPath = path;
    try {
      return allocations.getCurrentThreadAllocatedBytes() - start;
    } finally {
      Reference.reachabilityFence(measuredPath);
      measuredPath = TypePath.root();
    }
  }
}
