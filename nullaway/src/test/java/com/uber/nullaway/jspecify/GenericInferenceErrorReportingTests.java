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

package com.uber.nullaway.jspecify;

import static com.google.common.truth.Truth.assertThat;

import com.google.errorprone.CompilationTestHelper;
import com.google.errorprone.FileObjects;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.Arrays;
import java.util.List;
import javax.tools.JavaFileObject;
import org.junit.Test;

/**
 * Tests the diagnostics NullAway reports for generic inference: which ones, how many, and where.
 */
public class GenericInferenceErrorReportingTests extends NullAwayTestsBase {

  @Test
  public void inferenceFailureNamesTheFirstContradictoryTypeVariable() {
    JavaFileObject source =
        FileObjects.forSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.function.Function;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class Box<T extends @Nullable Object> {}
              static <T, S> void take(Box<T> first, Box<S> second) {}
              static <T, S> void apply(Function<Box<S>, Box<T>> function) {}
              static Box<@Nullable String> nullableBox(Box<@Nullable String> input) { return input; }
              static Box<String> nonNullBox(Box<@Nullable String> input) { return new Box<>(); }

              void conflictingArguments(Box<@Nullable String> box) {
                take(box, box);
              }
              void conflictingReferenceReturnAndParameter() {
                apply(Test::nullableBox);
              }
              void conflictingSecondArgument(Box<String> first, Box<@Nullable String> second) {
                take(first, second);
              }
              void conflictingReferenceParameter() {
                apply(Test::nonNullBox);
              }
            }
            """);

    assertThat(
            compileAndReportDiagnostics(
                    List.of(source),
                    JSpecifyJavacConfig.withJSpecifyModeArgs(
                        List.of(
                            "-d",
                            temporaryFolder.getRoot().getAbsolutePath(),
                            "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                            "-XepOpt:NullAway:WarnOnGenericInferenceFailure=true")))
                .stream()
                .filter(diagnostic -> diagnostic.contains("inference failure:"))
                .toList())
        .containsExactly(
            "Test.java:14: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:17: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:20: [NullAway] inference failure: type variable S is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:23: [NullAway] inference failure: type variable S is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull");
  }

  @Test
  public void inferenceUsesCompletedArgumentDataflowWithoutLibraryModels() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static <T> T id(T value) { return value; }
              static <T> void sink(T first, T second) {}

              void refinedSecondArgument(@Nullable String value) {
                if (value == null) {
                  return;
                }
                sink(id("first"), value);
              }
              void refinedFirstArgument(@Nullable String value) {
                if (value == null) {
                  return;
                }
                sink(value, id("second"));
              }
              void unrefinedSecondArgument(@Nullable String value) {
                // BUG: Diagnostic contains: inference failure
                sink(id("first"), value);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedGenericInferenceFailureReportedOnce() {
    JavaFileObject source =
        FileObjects.forSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static <T> T id(T value) { return value; }
              static <T> T first(T a, T b) { return a; }
              static <T> void sink(T a, T b) {}
              void nullableArgument(@Nullable String value) {
                String s = first(id(value), "x");
              }
              void nullableArgumentToRequireNonNull(@Nullable String value) {
                String s = Objects.requireNonNull(id(value));
              }
              void nullableArgumentToSink(@Nullable String value) {
                sink(id(value), "x");
              }
              void nullLiteralArgument() {
                sink(id(null), "x");
              }
              void nonNullArgument(String value) {
                String s = first(id(value), "x");
              }
            }
            """);

    assertThat(
            compileAndReportDiagnostics(List.of(source)).stream()
                .filter(diagnostic -> diagnostic.contains("inference failure:"))
                .toList())
        .containsExactly(
            "Test.java:11: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:14: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:17: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull",
            "Test.java:20: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull");
  }

  /**
   * Inference failure reporting must wait for dataflow to determine the nullness of later arguments
   * such as {@code optional.orElse(fallback)}, whose result nullness depends on an argument.
   */
  @Test
  public void inferenceFailuresRequireCompletedArgumentDataflow() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.Optional;
            import java.util.function.Function;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static <T> T id(T value) { return value; }
              static <T> void sink(T first, T second) {}
              static <T> T first(T first, T second) { return first; }
              @SafeVarargs static <T> void anyOf(T... values) {}
              static <T extends @Nullable Object> T nullableId(T value) { return value; }
              static <R> R apply(String value, Function<String, R> function) {
                return function.apply(value);
              }

              String initialized = first(id("first"), Optional.<String>empty().orElse("fallback"));

              void nonNullFallback(String first, String fallback, Optional<String> optional) {
                sink(id(first), optional.orElse(fallback));
              }
              void nonNullFallbackFirst(String first, String fallback, Optional<String> optional) {
                sink(optional.orElse(fallback), id(first));
              }
              void nonNullVarargsFallback(String first, String fallback, Optional<String> optional) {
                anyOf(id(first), optional.orElse(fallback));
              }
              void nullableVarargsFallback(String first, @Nullable String fallback, Optional<String> optional) {
                // BUG: Diagnostic contains: inference failure
                anyOf(id(first), optional.orElse(fallback));
              }
              void nullableFallback(String first, @Nullable String fallback, Optional<String> optional) {
                // BUG: Diagnostic contains: inference failure
                sink(id(first), optional.orElse(fallback));
              }
              void nullableFallbackFirst(String first, @Nullable String fallback, Optional<String> optional) {
                // BUG: Diagnostic contains: inference failure
                sink(optional.orElse(fallback), id(first));
              }
              void nullFallback(String first, Optional<String> optional) {
                // BUG: Diagnostic contains: inference failure
                sink(id(first), optional.orElse(null));
              }
              void plainFirstArgument(String first, String fallback, Optional<String> optional) {
                sink(first, optional.orElse(fallback));
              }
              void fallbackSupplier(String first, String fallback, Optional<String> optional) {
                sink(id(first), optional.orElseGet(() -> fallback));
              }
              void localFallback(String first, String fallback, Optional<String> optional) {
                String result = optional.orElse(fallback);
                sink(id(first), result);
              }
              void mappedOptional(String first, String fallback, Optional<String> optional) {
                sink(id(first), optional.map(value -> value).orElse(fallback));
              }
              void propertyFallback(String key, String fallback) {
                sink(id(key), System.getProperty(key, fallback));
              }
              void propertyFallbackFirst(String key, String fallback) {
                sink(System.getProperty(key, fallback), id(key));
              }
              void nullablePropertyFallback(String key, @Nullable String fallback) {
                // BUG: Diagnostic contains: inference failure
                sink(id(key), System.getProperty(key, fallback));
              }
              void nullableGenericResult(String first, @Nullable String second) {
                // BUG: Diagnostic contains: inference failure
                sink(id(first), nullableId(second));
              }
              String lambdaResult(String value, String fallback, Optional<String> optional) {
                return apply(value, parameter -> first(id(parameter), optional.orElse(fallback)));
              }
              String nullableLambdaResult(String value, @Nullable String fallback, Optional<String> optional) {
                // BUG: Diagnostic contains: inference failure
                return apply(value, parameter -> first(id(parameter), optional.orElse(fallback)));
              }

              interface Visitor<R extends @Nullable Object> { R visit(Node node); }
              interface Node { <R extends @Nullable Object> R accept(Visitor<R> visitor); }
              static class NullableVoidVisitor implements Visitor<@Nullable Void> {
                public Void visit(Node node) {
                  // Void return inference uses a nullable target for compatibility.
                  return node.accept(this);
                }
              }
            }
            """)
        .doTest();
  }

  /**
   * Tests that the error message we get at a call to Arrays.copyOf does not erroneously suggest we
   * are trying to infer the nullability of a type variable from the caller method
   */
  @Test
  public void issue1821DoNotTreatCallerTypeVariableAsAnInferenceVariable() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.Arrays;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              public static <E> E @Nullable [] copyOfConditionalExpression(E @Nullable [] original) {
                return original == null
                    ? null
                    // NOTE: this does not typecheck because the JSpecify JDK model of Arrays.copyOf annotates its
                    // return type as @Nullable T[] (where T is copyOf's type variable), which is incompatible with the
                    // return type E @Nullable [] of the enclosing method.  Arrays.copyOf returns an explicit @Nullable T[]
                    // since it will pad the array with `null` whenever the passed new length is greater
                    // than original.length (the example below is safe, but NullAway / JSpecify do not reason
                    // about integer constraints)
                    // BUG: Diagnostic contains: Conditional expression must have type E @Nullable [] but the sub-expression has type @Nullable E []
                    : Arrays.copyOf(original, original.length);
              }
              public static <E> E @Nullable [] copyOfDirectReturn(E [] original) {
                // NOTE: this does not typecheck because the JSpecify JDK model of Arrays.copyOf annotates its
                // return type as @Nullable T[] (where T is copyOf's type variable), which is incompatible with the
                // return type E @Nullable [] of the enclosing method.  Arrays.copyOf returns an explicit @Nullable T[]
                // since it will pad the array with `null` whenever the passed new length is greater
                // than original.length (the example below is safe, but NullAway / JSpecify do not reason
                // about integer constraints)
                // BUG: Diagnostic contains: incompatible types: @Nullable E [] cannot be converted to E @Nullable []
                return Arrays.copyOf(original, original.length);
              }
            }
            """)
        .doTest();
  }

  /**
   * Source compiled before each call site, padded so a misattributed diagnostic lands on an
   * existing line and cannot be dropped by the test framework.
   */
  private static final String[] PADDED_FIRST_COMPILATION_UNIT = {
    """
    package com.uber;
    // padding so that a misattributed diagnostic lands on an existing line (1)
    // padding so that a misattributed diagnostic lands on an existing line (2)
    // padding so that a misattributed diagnostic lands on an existing line (3)
    // padding so that a misattributed diagnostic lands on an existing line (4)
    // padding so that a misattributed diagnostic lands on an existing line (5)
    // padding so that a misattributed diagnostic lands on an existing line (6)
    // padding so that a misattributed diagnostic lands on an existing line (7)
    // padding so that a misattributed diagnostic lands on an existing line (8)
    // padding so that a misattributed diagnostic lands on an existing line (9)
    // padding so that a misattributed diagnostic lands on an existing line (10)
    // padding so that a misattributed diagnostic lands on an existing line (11)
    // padding so that a misattributed diagnostic lands on an existing line (12)
    // padding so that a misattributed diagnostic lands on an existing line (13)
    // padding so that a misattributed diagnostic lands on an existing line (14)
    // padding so that a misattributed diagnostic lands on an existing line (15)
    // padding so that a misattributed diagnostic lands on an existing line (16)
    // padding so that a misattributed diagnostic lands on an existing line (17)
    // padding so that a misattributed diagnostic lands on an existing line (18)
    // padding so that a misattributed diagnostic lands on an existing line (19)
    // padding so that a misattributed diagnostic lands on an existing line (20)
    class Unrelated {}
    """
  };

  /**
   * NullAway must report an inference failure in the file holding the call, not in the compilation
   * unit that happened to create the dataflow analysis; see
   * https://github.com/uber/NullAway/issues/1725.
   */
  @Test
  public void inferenceFailureReportedInFileWithCall() {
    makeHelper()
        .addSourceLines("Unrelated.java", PADDED_FIRST_COMPILATION_UNIT)
        .addSourceLines(
            "Caller.java",
            """
            package com.uber;
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Caller {
              <T> T call(Supplier<T> s) {
                return s.get();
              }
              void f() {
                call(() -> { return ""; });
                // BUG: Diagnostic contains: inference failure: type variable T is constrained to be @Nullable, but its upper bound requires it to be @NonNull
                call(() -> { return null; });
              }
            }
            """)
        .doTest();
  }

  /**
   * Generic return checking must report this failure in the file holding the call. See
   * https://github.com/uber/NullAway/issues/1733.
   */
  @Test
  public void inferenceFailureFromStringReturnReportedInFileWithCall() {
    makeHelper()
        .addSourceLines("Unrelated.java", PADDED_FIRST_COMPILATION_UNIT)
        .addSourceLines(
            "Caller.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Caller {
              interface Visitor<R extends @Nullable Object> {
                R visit(Node n);
              }
              interface Node {
                <R extends @Nullable Object> R accept(Visitor<R> v);
              }
              static class NullableStringVisitor implements Visitor<@Nullable String> {
                // the override narrows the return type to @NonNull String, so R cannot be inferred
                @Override
                public String visit(Node n) {
                  // BUG: Diagnostic contains: inference failure: type variable R constrained to be both @NonNull and @Nullable
                  return n.accept(this);
                }
              }
            }
            """)
        .doTest();
  }

  /**
   * Return checking must report the failure in the file holding the call when contract-checking
   * dataflow also analyzes the method.
   */
  @Test
  public void inferenceFailureFromStringReturnWithContractReportedInFileWithCall() {
    makeTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                    "-XepOpt:NullAway:CheckContracts=true")))
        .addSourceLines("Unrelated.java", PADDED_FIRST_COMPILATION_UNIT)
        .addSourceLines(
            "Caller.java",
            """
            package com.uber;
            import org.jetbrains.annotations.Contract;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Caller {
              interface Visitor<R extends @Nullable Object> {
                R visit(Node n);
              }
              interface Node {
                <R extends @Nullable Object> R accept(Visitor<R> v);
              }
              static class NullableStringVisitor implements Visitor<@Nullable String> {
                @Override
                public String visit(Node n) {
                  // BUG: Diagnostic contains: inference failure: type variable R constrained to be both @NonNull and @Nullable
                  return n.accept(this);
                }
              }
              // the contract makes NullAway run its contract-checking dataflow over this method
              @Contract("_, _ -> !null")
              static String pick(Node n, NullableStringVisitor v) {
                // BUG: Diagnostic contains: inference failure: type variable R constrained to be both @NonNull and @Nullable
                return n.accept(v);
              }
            }
            """)
        .doTest();
  }

  /** Generic inference failures should be reported once and attributed to the correct file. */
  @Test
  public void inferenceFailureReportedOnceInCorrectFile() {
    JavaFileObject unrelatedSource =
        FileObjects.forSourceLines(
            "File1.java",
            """
            package com.uber;
            class File1 {}
            """);
    JavaFileObject callerSource =
        FileObjects.forSourceLines(
            "File2.java",
            """
            package com.uber;
            @org.jspecify.annotations.NullMarked
            class File2 {
              <T> T call(java.util.function.Supplier<T> s) { return s.get(); }
              void f() {
                call(() -> { return ""; });
                call(() -> { return null; });
              }
            }
            """);
    assertThat(
            compileAndReportDiagnostics(List.of(unrelatedSource, callerSource)).stream()
                .filter(diagnostic -> diagnostic.contains("inference failure: type variable T"))
                .toList())
        .containsExactly(
            "File2.java:7: [NullAway] inference failure: type variable T is constrained to be @Nullable, "
                + "but its upper bound requires it to be @NonNull");
  }

  /**
   * Fails when an explicit {@code @Nullable} annotation on a type-variable use constrains the
   * underlying inference variable, which makes NullAway report one mismatch twice: as an inference
   * failure and again as the ordinary compatibility diagnostic. NullAway must report the
   * compatibility diagnostic alone; see https://github.com/uber/NullAway/issues/1730.
   *
   * <p>This has to assert the whole set of diagnostics, so it cannot live in {@link
   * GenericMethodTests}: {@code CompilationTestHelper} accepts a line whose {@code // BUG:
   * Diagnostic contains:} comment matches one diagnostic even when the line carries another. The
   * source below therefore carries every shape from that issue whose line still expects a
   * diagnostic. Both annotation checks in {@code ConstraintSolverImpl.inferenceVariableForUse} are
   * reached, by an explicit {@code @Nullable} on a use and an explicit {@code @NonNull} on a
   * parameter. The call with an explicit type witness reaches neither, because a witness skips
   * inference; it is here as one of the issue's shapes, and it guards against such a call acquiring
   * an inference failure of its own. A shape whose line expects nothing needs no help, since {@code
   * CompilationTestHelper} rejects any diagnostic there.
   */
  @Test
  public void annotatedTypeVariableUseIsNotAnInferenceFailure() {
    JavaFileObject callerSource =
        FileObjects.forSourceLines(
            "Caller.java",
            """
            package com.uber;
            import org.jspecify.annotations.NonNull;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Caller {
              static <T extends @Nullable Object> @Nullable T id(T value) {
                return value;
              }
              static <T extends @Nullable Object> T nonNullParamId(@NonNull T value) {
                return value;
              }
              static String nonNullTarget() {
                return id("");
              }
              static String witness() {
                return Caller.<String>id("");
              }
              static String nullableArgument(@Nullable String value) {
                return id(value);
              }
              static void nonNullParameter(@Nullable String value) {
                nonNullParamId(value);
              }
            }
            """);

    assertThat(compileAndReportDiagnostics(List.of(callerSource)))
        .containsExactly(
            "Caller.java:14: [NullAway] returning @Nullable expression from method with @NonNull"
                + " return type",
            "Caller.java:17: [NullAway] returning @Nullable expression from method with @NonNull"
                + " return type",
            "Caller.java:20: [NullAway] returning @Nullable expression from method with @NonNull"
                + " return type",
            "Caller.java:23: [NullAway] passing @Nullable parameter 'value' where @NonNull is"
                + " required");
  }

  /**
   * Fails when {@link #compileAndReportDiagnostics} reports a diagnostic that names no line in the
   * compiled source. javac emits a summary note against a file rather than against no file at all,
   * so a filter that only asks for a source lets the note through, and the expected set of any test
   * whose source triggers one has to carry it. The source below compiles without a NullAway
   * diagnostic and produces two such notes.
   */
  @Test
  public void summaryNotesAreNotReported() {
    JavaFileObject uncheckedSource =
        FileObjects.forSourceLines(
            "Unchecked.java",
            """
            package com.uber;
            import java.util.ArrayList;
            import java.util.List;
            @org.jspecify.annotations.NullMarked
            class Unchecked {
              @SuppressWarnings("rawtypes")
              static List raw() {
                return new ArrayList();
              }
              static void use() {
                List<String> typed = raw();
              }
            }
            """);

    assertThat(compileAndReportDiagnostics(List.of(uncheckedSource))).isEmpty();
  }

  private List<String> compileAndReportDiagnostics(List<JavaFileObject> sources) {
    return compileAndReportDiagnostics(
        sources,
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber")));
  }

  private CompilationTestHelper makeHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Arrays.asList("-XepOpt:NullAway:AnnotatedPackages=com.uber")));
  }
}
