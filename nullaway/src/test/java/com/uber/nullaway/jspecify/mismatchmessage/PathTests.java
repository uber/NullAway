package com.uber.nullaway.jspecify.mismatchmessage;

import org.junit.Test;

/**
 * A {@code path:} line, and the first line of the message, name the position of a difference in the
 * terms of the JLS: one step per type argument, wildcard bound, component type, or enclosing type,
 * each type argument named by the type parameter it is for and the class that declares it. The
 * position is the one the check rejects, so a nullable root or array is compared below its own
 * nullness, and a captured source through its upper bound.
 */
public class PathTests extends MismatchMessageTestBase {

  @Test
  public void pathNamesTheTypeParameterTheDeclarationDeclared() {
    assertMessage(
        """
        incompatible nullability in type argument for Failure of Result: source has @Nullable String where target requires String
            source: Result<String, @Nullable String>
                                   ^^^^^^^^^^^^^^^^
            target: Result<String, String>
                                   ^^^^^^
        """,
        """
        static class Result<Success extends @Nullable Object, Failure extends @Nullable Object> {}
        static void take(Result<String, String> r) {}
        void test(Result<String, @Nullable String> r) {
          // BUG: Diagnostic matches: MESSAGE
          take(r);
        }
        """);
  }

  @Test
  public void pathRepeatsTheTypeParameterNameAtEveryLevelThatSharesIt() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> type argument for E of Collection -> type argument for E of List: source has @Nullable String where target requires String
            source: List<Collection<List<@Nullable String>>>
                                         ^^^^^^^^^^^^^^^^
            target: List<Collection<List<String>>>
                                         ^^^^^^
        """,
        """
        static void take(List<Collection<List<String>>> l) {}
        void test(List<Collection<List<@Nullable String>>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void pathKeepsTheEnclosingTypeApartFromTheInnerType() {
    assertMessage(
        """
        incompatible nullability in type argument for U of Inner: source has @Nullable Integer where target requires Integer
            source: Outer<String>.Inner<@Nullable Integer>
                                        ^^^^^^^^^^^^^^^^^
            target: Outer<String>.Inner<Integer>
                                        ^^^^^^^
        """,
        """
        static class Outer<T extends @Nullable Object> {
          class Inner<U extends @Nullable Object> {}
        }
        static void take(Outer<String>.Inner<Integer> i) {}
        void test(Outer<String>.Inner<@Nullable Integer> i) {
          // BUG: Diagnostic matches: MESSAGE
          take(i);
        }
        """);
  }

  @Test
  public void twoMismatchesInsideOneTypeArgumentSharePathPrefix() {
    assertMessage(
        """
        incompatible nullability in type argument for V of Map -> type argument for K of Map and 1 other position: source has @Nullable String where target requires String
            source: Map<String, Map<@Nullable String, @Nullable Integer>>
                                    ^^^^^^^^^^^^^^^^  ^^^^^^^^^^^^^^^^^
                                    1                 2
            target: Map<String, Map<String, Integer>>
                                    ^^^^^^  ^^^^^^^
                                    1       2
         \s
            1. path: type argument for V of Map -> type argument for K of Map
               source: @Nullable String
               target: String
         \s
            2. path: type argument for V of Map -> type argument for V of Map
               source: @Nullable Integer
               target: Integer
        """,
        """
        static void take(Map<String, Map<String, Integer>> m) {}
        void test(Map<String, Map<@Nullable String, @Nullable Integer>> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void mismatchesAtDifferentDepthsEachGetTheirOwnPath() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map and 1 other position: source has @Nullable String where target requires String
            source: Map<@Nullable String, List<? extends Collection<@Nullable Integer>>>
                        ^^^^^^^^^^^^^^^^                            ^^^^^^^^^^^^^^^^^
                        1                                           2
            target: Map<String, List<? extends Collection<Integer>>>
                        ^^^^^^                            ^^^^^^^
                        1                                 2
         \s
            1. path: type argument for K of Map
               source: @Nullable String
               target: String
         \s
            2. path: type argument for V of Map -> type argument for E of List -> upper bound of wildcard -> type argument for E of Collection
               source: @Nullable Integer
               target: Integer
        """,
        """
        static void take(Map<String, List<? extends Collection<Integer>>> m) {}
        void test(
            Map<@Nullable String, List<? extends Collection<@Nullable Integer>>> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void pathReachesATypeArgumentOfAnArrayElement() {
    assertMessage(
        """
        incompatible nullability in component type -> type argument for E of List: a non-wildcard type argument must be the same type; source has String where target requires @Nullable String
            source: List<String> []
                         ^^^^^^
            target: @Nullable List<@Nullable String> []
                                   ^^^^^^^^^^^^^^^^
        """,
        """
        void test(List<String>[] arr) {
          // BUG: Diagnostic matches: MESSAGE
          @Nullable List<@Nullable String>[] x = arr;
        }
        """);
  }

  // The target line prints the dimensions innermost first, Integer @Nullable [] [] for the declared
  // Integer[] @Nullable [], so it reads as the opposite nullness (#2201).
  @Test
  public void pathDescendsIntoEveryDimensionOfANestedArray() {
    assertMessage(
        """
        incompatible nullability in component type -> component type: source has @Nullable Integer where target requires Integer
            source: @Nullable Integer [] []
                    ^^^^^^^^^^^^^^^^^
            target: Integer @Nullable [] []
                    ^^^^^^^
        """,
        """
        void test(@Nullable Integer[][] src) {
          // BUG: Diagnostic matches: MESSAGE
          Integer[] @Nullable [] t = src;
        }
        """);
  }

  @Test
  public void pathDescendsIntoEveryDimensionOfAThreeDimensionalArray() {
    assertMessage(
        """
        incompatible nullability in component type -> component type -> component type: source has @Nullable Integer where target requires Integer
            source: @Nullable Integer [] [] []
                    ^^^^^^^^^^^^^^^^^
            target: Integer @Nullable [] [] []
                    ^^^^^^^
        """,
        """
        void test(@Nullable Integer[][][] src3) {
          // BUG: Diagnostic matches: MESSAGE
          Integer[][] @Nullable [] t = src3;
        }
        """);
  }

  @Test
  public void aNullableSourceIsComparedBelowItsOwnNullness() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: @Nullable List<?>
                                   ^
            target: Collection<? extends Object>
                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare l as @Nullable List<? extends Object>
        """,
        """
        static void take(Collection<? extends Object> c) {}
        void test(@Nullable List<?> l) {
          if (l != null) {
            // BUG: Diagnostic matches: MESSAGE
            take(l);
          }
        }
        """);
  }

  @Test
  public void aNullableTargetIsComparedBelowItsOwnNullness() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List: source has @Nullable String where target requires String
            source: List<@Nullable String>
                         ^^^^^^^^^^^^^^^^
            target: @Nullable List<String>
                                   ^^^^^^
        """,
        """
        static void param(@Nullable List<String> l) {}
        void test(List<@Nullable String> x) {
          // BUG: Diagnostic matches: MESSAGE
          param(x);
        }
        """);
  }

  @Test
  public void pathNamesOnlyTheTypeArgumentTheCheckRejects() {
    assertMessage(
        """
        incompatible nullability in type argument for A of Pair: source has @Nullable String where target requires String
            source: Pair<@Nullable String, Integer []>
                         ^^^^^^^^^^^^^^^^
            target: Pair<String, ? extends @Nullable Integer []>
                         ^^^^^^
        """,
        """
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static void take(Pair<String, ? extends @Nullable Integer[]> p) {}
        void test(Pair<@Nullable String, Integer[]> p) {
          // BUG: Diagnostic matches: MESSAGE
          take(p);
        }
        """);
  }

  @Test
  public void aCapturedSourceIsComparedThroughItsUpperBound() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List: source has @Nullable String where target requires String
            source: capture of ? extends List<@Nullable String>
                                              ^^^^^^^^^^^^^^^^
            target: List<String>
                         ^^^^^^
            possible fix: declare l as List<@Nullable String>
          Did you mean 'List<@Nullable String> l = wl.get(0);'?
        """,
        """
        void test(List<? extends List<@Nullable String>> wl) {
          // BUG: Diagnostic matches: MESSAGE
          List<String> l = wl.get(0);
        }
        """);
  }

  @Test
  public void aCapturedArgumentIsComparedThroughItsUpperBound() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List: source has @Nullable String where target requires String
            source: List<@Nullable String>
                         ^^^^^^^^^^^^^^^^
            target: List<String>
                         ^^^^^^
        """,
        """
        static void take(List<String> l) {}
        void test(List<? extends List<@Nullable String>> wl) {
          // BUG: Diagnostic matches: MESSAGE
          take(wl.get(0));
        }
        """);
  }

  @Test
  public void pathCrossesAWildcardLowerBound() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has Object where target requires a supertype of @Nullable Object
            source: List<? super List<? extends Object>>
                                                ^^^^^^
            target: List<? super List<?>>
                                      ^
        """,
        """
        static void take(List<? super List<?>> l) {}
        void test(List<? super List<? extends Object>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }
}
