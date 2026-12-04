/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.uber.nullaway.dataflow;

import static com.google.common.truth.Truth.assertWithMessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.checkerframework.nullaway.dataflow.cfg.UnderlyingAST;
import org.junit.Test;

/**
 * Counts how often NullAway runs the nullness dataflow over one method or lambda while it compiles
 * a source. Each run after the first repeats work whose cost grows with the analyzed body.
 */
public class DataflowRunCountTests extends NullAwayTestsBase {

  @Test
  public void safeInitHelperRunsOnceForAllConstructorsAndFieldReads() {
    List<String> runs =
        runsWhileCompiling(
            """
            package com.uber;
            class Foo {
              Object f;
              Object g;
              Foo() {
                init();
                f.hashCode();
                f.toString();
                Object a = f;
                g = new Object();
              }
              Foo(int x) {
                init();
                f.hashCode();
                g = new Object();
              }
              private void init() {
                f = new Object();
              }
            }
            """);
    assertWithMessage("dataflow runs of init in %s", runs)
        .that(Collections.frequency(runs, "init"))
        .isEqualTo(1);
  }

  @Test
  public void ensuresNonNullMethodRunsAtMostTwice() {
    List<String> runs =
        runsWhileCompiling(
            """
            package com.uber;
            import com.uber.nullaway.annotations.EnsuresNonNull;
            import javax.annotation.Nullable;
            class Foo {
              @Nullable Object f;
              @EnsuresNonNull("f")
              void init() {
                Object x = f;
                if (x != null) {
                  x.hashCode();
                }
                f = new Object();
              }
              @EnsuresNonNull("f")
              // BUG: Diagnostic contains: fails to ensure the following fields are non-null at exit: [f]
              void initWithoutAssignment() {
                Object x = f;
                if (x != null) {
                  x.hashCode();
                }
              }
            }
            """);
    assertWithMessage("dataflow runs of init in %s", runs)
        .that(Collections.frequency(runs, "init"))
        .isAtMost(2);
    assertWithMessage("dataflow runs of initWithoutAssignment in %s", runs)
        .that(Collections.frequency(runs, "initWithoutAssignment"))
        .isAtMost(2);
  }

  @Test
  public void blockLambdaFilterRunsOnceWhateverItsReturnCount() {
    List<String> runs =
        runsWhileCompiling(
            """
            package com.uber;
            import java.util.List;
            import java.util.stream.Collectors;
            import javax.annotation.Nullable;
            class Foo {
              @Nullable Object f;
              List<String> m(List<Foo> l) {
                return l.stream()
                    .filter(
                        p -> {
                          if (p.hashCode() == 0) {
                            return false;
                          }
                          if (p.hashCode() == 1) {
                            return p.f != null;
                          }
                          return p.f != null;
                        })
                    .map(q -> q.f.toString())
                    .collect(Collectors.toList());
              }
            }
            """);
    assertWithMessage("dataflow runs of the filter lambda in %s", runs)
        .that(Collections.frequency(runs, "lambda p"))
        .isEqualTo(1);
  }

  @Test
  public void anonymousPredicateFilterRunsOnceWhateverItsReturnCount() {
    List<String> runs =
        runsWhileCompiling(
            """
            package com.uber;
            import java.util.List;
            import java.util.function.Predicate;
            import java.util.stream.Collectors;
            import javax.annotation.Nullable;
            class Foo {
              @Nullable Object f;
              List<String> m(List<Foo> l) {
                return l.stream()
                    .filter(
                        new Predicate<Foo>() {
                          @Override
                          public boolean test(Foo p) {
                            if (p.hashCode() == 0) {
                              return false;
                            }
                            if (p.hashCode() == 1) {
                              return p.f != null;
                            }
                            return p.f != null;
                          }
                        })
                    .map(q -> q.f.toString())
                    .collect(Collectors.toList());
              }
            }
            """);
    assertWithMessage("dataflow runs of the filter method in %s", runs)
        .that(Collections.frequency(runs, "test"))
        .isEqualTo(1);
  }

  @Test
  public void failingCallsNestedInBlockLambdasAvoidRepeatedDataflowRuns() {
    checkFailingLambdaChain(true);
  }

  @Test
  public void failingCallsNestedInExpressionLambdasAvoidRepeatedDataflowRuns() {
    checkFailingLambdaChain(false);
  }

  @Test
  public void dependentReferenceQualifierDoesNotRepeatLambdaDataflowAfterContradiction() {
    List<String> runs =
        runsWhileCompiling(
            inferenceWarningsHelper(),
            """
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Foo {
              record Box<T>(T value) {}
              static <T> Box<T> box(T value) { return new Box<>(value); }
              static <T> void rejectNull(T value, Supplier<Supplier<T>> reference) {}
              void boundReference() {
                // BUG: Diagnostic contains: inference failure: type variable T is constrained to be @Nullable
                rejectNull(null, () -> {
                  String value = "leaf";
                  return box(value)::value;
                });
              }
            }
            """);
    assertWithMessage("dataflow runs for the lambda returning box(value)::value")
        .that(Collections.frequency(runs, "lambda"))
        .isEqualTo(1);
  }

  /**
   * Checks that every failing call is diagnosed and lambda dataflow runs grow with chain length.
   */
  private void checkFailingLambdaChain(boolean blockBody) {
    int depth = 20;
    String call = "\"leaf\"";
    for (int level = 0; level < depth; level++) {
      String body =
          blockBody
              ? "{\n"
                  + (level == 0 ? "" : call + ";\n")
                  + "String value = \"leaf\";\nreturn value;\n}"
              : "identity(\n" + call + "\n)";
      call =
          "// BUG: Diagnostic contains: inference failure: type variable T is constrained to be @Nullable\n"
              + "rejectNull(null, () -> "
              + body
              + ")";
    }
    List<String> runs =
        runsWhileCompiling(
            inferenceWarningsHelper(),
            """
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Foo {
              static <T> T rejectNull(T value, Supplier<T> supplier) { return value; }
              static String identity(String value) { return value; }
              void nestedCalls() {
                %s;
              }
            }
            """
                .formatted(call));
    int lambdaRuns = Collections.frequency(runs, "lambda");
    assertWithMessage("lambda dataflow runs for %s nested failing calls", depth)
        .that(lambdaRuns)
        .isAtLeast(depth - 1);
    // Allow two runs per lambda. Refining returns after every contradiction took over 400 runs.
    assertWithMessage("lambda dataflow runs for %s nested failing calls", depth)
        .that(lambdaRuns)
        .isAtMost(2 * depth);
  }

  /** Creates a JSpecify test helper that reports generic inference failures. */
  private CompilationTestHelper inferenceWarningsHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            List.of(
                "-XepOpt:NullAway:OnlyNullMarked=true",
                "-XepOpt:NullAway:WarnOnGenericInferenceFailure=true")));
  }

  /**
   * Compiles {@code source} with the default test arguments and returns the dataflow run labels.
   */
  private List<String> runsWhileCompiling(String source) {
    return runsWhileCompiling(defaultCompilationHelper, source);
  }

  /**
   * Compiles {@code source} as {@code Foo.java}, checks its diagnostic markers, and returns one
   * entry per dataflow run: the method name for a method, {@code lambda} followed by the first
   * parameter name if present for a lambda, and {@code initializer} for an initializer.
   */
  private List<String> runsWhileCompiling(CompilationTestHelper helper, String source) {
    List<String> runs = Collections.synchronizedList(new ArrayList<>());
    RunOnceForwardAnalysisImpl.runListener = ast -> runs.add(label(ast));
    try {
      helper.addSourceLines("Foo.java", source).doTest();
    } finally {
      RunOnceForwardAnalysisImpl.runListener = null;
    }
    return runs;
  }

  private static String label(UnderlyingAST ast) {
    if (ast instanceof UnderlyingAST.CFGMethod method) {
      return method.getMethod().getName().toString();
    }
    if (ast instanceof UnderlyingAST.CFGLambda lambda) {
      var parameters = lambda.getLambdaTree().getParameters();
      return parameters.isEmpty() ? "lambda" : "lambda " + parameters.get(0).getName();
    }
    return "initializer";
  }
}
