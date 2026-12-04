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

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.Arrays;
import org.junit.Test;

public class StreamNullabilityPropagatorTests extends NullAwayTestsBase {

  @Test
  public void filterRefinesIntersectionElementType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import java.util.stream.Stream;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              interface I {}
              interface J {}
              static final class A implements I, J {}
              static final class B implements I, J {}

              static List<Integer> hashCodes(@Nullable A a, B b) {
                return Stream.of(a, b).filter(Objects::nonNull).map(x -> x.hashCode()).toList();
              }

              static int hash(I i) {
                return i.hashCode();
              }

              static List<Integer> hashCodesByReferenceMissingFilter(@Nullable A a, B b) {
                // BUG: Diagnostic contains: parameter i of referenced method is @NonNull
                return Stream.of(a, b).map(Test::hash).toList();
              }

              static List<Integer> hashCodesMissingFilter(@Nullable A a, B b) {
                // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                return Stream.of(a, b).map(x -> x.hashCode()).toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void filterRefinesStreamElementType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.Arrays;
            import java.util.List;
            import java.util.Objects;
            import java.util.Optional;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static Optional<Double> sumNumbersAsDoubles(@Nullable Number... numbers) {
                return Arrays.stream(numbers)
                    .filter(Objects::nonNull)
                    .map(Number::doubleValue)
                    .reduce(Double::sum);
              }

              static Optional<Double> sumDoubles(@Nullable Double... doubles) {
                return Arrays.stream(doubles)
                    .filter(Objects::nonNull)
                    .reduce(Double::sum);
              }

              static Optional<Double> sumDoublesMissingfilter(@Nullable Double... doubles) {
                return Arrays.stream(doubles)
                    // BUG: Diagnostic contains: parameter a of referenced method is @NonNull
                    .reduce(Double::sum);
              }

              static Optional<Double> sumDoublesWithExplicitMap(@Nullable Double... doubles) {
                return Arrays.stream(doubles)
                    .filter(Objects::nonNull)
                    .map(Objects::requireNonNull)
                    .reduce(Double::sum);
              }

              static List<String> nullableStringsToNonNull(List<@Nullable String> values) {
                return values.stream().filter(Objects::nonNull).toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1693() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static List<FilterFieldInput> convert(
                  List<@Nullable FilterField> filterFields) {
                return filterFields.stream()
                    .filter(Objects::nonNull)
                    .map(filterField -> new FilterFieldInput(filterField.getName()))
                    .toList();
              }

              static class FilterField {
                String getName() {
                  return "name";
                }
              }

              record FilterFieldInput(String name) {}
            }
            """)
        .doTest();
  }

  @Test
  public void parenthesizedLambdaAfterNullRejectingFilterSeesNonNullElements() {
    makeHelperWithoutJdkModels()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static List<Integer> nullRejectingFilter(List<@Nullable String> values) {
                return values.stream().filter(Objects::nonNull).map(x -> x.length()).toList();
              }

              static List<Integer> nullRejectingFilterParenthesized(List<@Nullable String> values) {
                return values.stream().filter(Objects::nonNull).map((x -> x.length())).toList();
              }

              static List<Integer> noFilter(List<@Nullable String> values) {
                return values.stream()
                    // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                    .map((x -> x.length()))
                    .toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void parenthesizedMethodReferenceAfterNullRejectingFilterSeesNonNullElements() {
    makeHelperWithoutJdkModels()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static int len(String s) {
                return s.length();
              }

              static List<Integer> nullRejectingFilter(List<@Nullable String> values) {
                return values.stream().filter(Objects::nonNull).map(Test::len).toList();
              }

              static List<Integer> nullRejectingFilterParenthesized(List<@Nullable String> values) {
                return values.stream().filter(Objects::nonNull).map((Test::len)).toList();
              }

              static List<Integer> noFilter(List<@Nullable String> values) {
                return values.stream()
                    // BUG: Diagnostic contains: parameter s of referenced method is @NonNull
                    .map((Test::len))
                    .toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void filterWithStringUtilsHasLength() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import org.springframework.util.StringUtils;

            @NullMarked
            class Test {
              static List<String> nullableStringsToNonNull(List<@Nullable String> values) {
                return values.stream().filter(StringUtils::hasLength).toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void filterWithContractMethod() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import org.jetbrains.annotations.Contract;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              @Contract("null -> false")
              static boolean hasLength(@Nullable String value) {
                return value != null && !value.isEmpty();
              }

              static List<String> nullableStringsToNonNull(List<@Nullable String> values) {
                return values.stream().filter(Test::hasLength).toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void filterWithMethodReferenceInParenthesesRefinesStreamElementType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static List<String> nullableStringsToNonNull(List<@Nullable String> values) {
                return values.stream().filter((Objects::nonNull)).toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void unrelatedFilterDoesNotRefineStreamElementType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static List<String> filterDoesNotProveNonNull(List<@Nullable String> values) {
                // BUG: Diagnostic contains: incompatible types
                return values.stream().filter(value -> true).toList();
              }

              static @Nullable String maybeNull(String value) {
                return null;
              }

              static List<@Nullable String> genericMapAfterNullRejectingFilterUsesCallSiteInference(
                  List<@Nullable String> values) {
                return values.stream()
                    .filter(Objects::nonNull)
                    .map(Test::maybeNull)
                    .toList();
              }

              static List<String> mapAfterNullRejectingFilterCanStillReturnNullable(
                  List<@Nullable String> values) {
                return values.stream()
                    .filter(Objects::nonNull)
                    .map(Test::maybeNull)
                    // BUG: Diagnostic contains: incompatible types
                    .toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void filterFactsComeOnlyFromTheFiltersOwnReturns() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              @Nullable Object f;

              static List<String> returnInNestedLambdaIsNotTheFilters(List<Test> l) {
                return l.stream()
                    .filter(
                        p -> {
                          Supplier<Object> s = () -> { return p.f != null ? p.f : ""; };
                          return p.f != null && s.get() != null;
                        })
                    .map(q -> q.f.toString())
                    .toList();
              }

              static List<String> returnInNestedClassIsNotTheFilters(List<Test> l) {
                return l.stream()
                    .filter(
                        p -> {
                          Supplier<Object> s =
                              new Supplier<Object>() {
                                @Override
                                public Object get() {
                                  return p.f != null ? p.f : "";
                                }
                              };
                          return p.f != null && s.get() != null;
                        })
                    .map(q -> q.f.toString())
                    .toList();
              }

              static List<String> everyReturnOfTheFilterCounts(List<Test> l) {
                return l.stream()
                    .filter(
                        p -> {
                          if (p.hashCode() == 0) {
                            return true;
                          }
                          return p.f != null;
                        })
                    // BUG: Diagnostic contains: dereferenced expression 'q.f' is @Nullable
                    .map(q -> q.f.toString())
                    .toList();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void anonymousFilterWithNativeOverloadIsChecked() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.List;
            import java.util.function.Predicate;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              @Nullable Object f;

              static List<String> withNativeOverload(List<Test> l) {
                return l.stream()
                    .filter(
                        new Predicate<Test>() {
                          @Override
                          public boolean test(Test p) {
                            // BUG: Diagnostic contains: dereferenced expression 'p.f' is @Nullable
                            return p.f.hashCode() != 0;
                          }

                          native boolean test(Test p, int unused);
                        })
                    .map(q -> q.toString())
                    .toList();
              }
            }
            """)
        .doTest();
  }

  private CompilationTestHelper makeHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Arrays.asList("-XepOpt:NullAway:OnlyNullMarked=true")));
  }

  /**
   * Returns a helper with the JSpecify JDK models turned off. The tests of a parenthesized lambda
   * or method reference passed to {@code map} need it: with the models on, they pass even when
   * generic method inference stores no type for a parenthesized argument.
   */
  private CompilationTestHelper makeHelperWithoutJdkModels() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Arrays.asList(
                "-XepOpt:NullAway:OnlyNullMarked=true",
                "-XepOpt:NullAway:JSpecifyJDKModels=false")));
  }
}
