package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/** Checks that shared wildcard comparisons keep the positions of their visible occurrences. */
public class SharedComparisonTests extends MismatchMessageTestBase {

  @Test
  public void repeatedTypeArgumentsMarkBothPositions() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Box<Pair<List<?>, List<?>>>
                                  ^        ^
                                  1        2
            target: Box<? extends Pair<List<? extends Object>, List<? extends Object>>>
                                                      ^^^^^^                  ^^^^^^
                                                      1                       2
         \s
            1. path: type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair -> type argument for E of List -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        interface Pair<A, B> {}
        interface Box<T> {}
        static <X> Box<Pair<X, X>> expand(X x) { throw new RuntimeException(); }
        static <X> void take(Box<? extends Pair<X, X>> b) {}
        void test(List<?> l) {
          // BUG: Diagnostic matches: MESSAGE
          Test.<List<? extends Object>>take(Test.<List<?>>expand(l));
        }
        """);
  }

  @Test
  public void aSharedLowerBoundExplainsEachTargetPosition() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> lower bound of wildcard and 1 other differing position: source has String where target requires a supertype of @Nullable String
            source: Box<Pair<List<? super String>, List<? super String>>>
                                          ^^^^^^                ^^^^^^
                                          1                     2
            target: Box<? extends Pair<List<? super @Nullable String>, List<? super @Nullable String>>>
                                                    ^^^^^^^^^^^^^^^^                ^^^^^^^^^^^^^^^^
                                                    1                               2
         \s
            1. path: type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> lower bound of wildcard
               source: String
               target: a supertype of @Nullable String
               reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
         \s
            2. path: type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair -> type argument for E of List -> lower bound of wildcard
               source: String
               target: a supertype of @Nullable String
               reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
        """,
        """
        interface Pair<A, B> {}
        interface Box<T> {}
        static <X> Box<Pair<X, X>> expand(X x) { throw new RuntimeException(); }
        static <X> void take(Box<? extends Pair<X, X>> b) {}
        void test(List<? super String> l) {
          // BUG: Diagnostic matches: MESSAGE
          Test.<List<? super @Nullable String>>take(Test.<List<? super String>>expand(l));
        }
        """);
  }

  @Test
  public void rebuiltTypesWithDifferentNullnessDoNotShareAComparison() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair -> upper bound of wildcard -> type argument for E of W -> upper bound of wildcard: source has @Nullable List<String> where target requires List<String>
            source: Box<Pair<W<List<String>>, W<@Nullable List<String>>>>
                                                ^^^^^^^^^^^^^^^^^^^^^^
            target: Box<? extends Pair<? extends W<? extends List<String>>, ? extends W<? extends List<String>>>>
                                                                                                  ^^^^^^^^^^^^
        """,
        """
        interface Pair<A, B> {}
        interface Box<T> {}
        interface W<E extends @Nullable Object> {}
        static <X> void take(Box<? extends Pair<? extends X, ? extends X>> value) {}
        void test(Box<Pair<W<List<String>>, W<@Nullable List<String>>>> source) {
          // BUG: Diagnostic matches: MESSAGE
          Test.<W<? extends List<String>>>take(source);
        }
        """);
  }

  @Test
  public void repeatedArgumentsInsideAWildcardBoundMarkBothPositions() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Envelope -> upper bound of wildcard -> type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Envelope<Box<Pair<List<?>, List<?>>>>
                                           ^        ^
                                           1        2
            target: Envelope<? extends Box<? extends Pair<List<? extends Object>, List<? extends Object>>>>
                                                                         ^^^^^^                  ^^^^^^
                                                                         1                       2
         \s
            1. path: type argument for T of Envelope -> upper bound of wildcard -> type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of List -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for T of Envelope -> upper bound of wildcard -> type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair -> type argument for E of List -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        interface Pair<A, B> {}
        interface Box<T> {}
        interface Envelope<T> {}
        static <X> Envelope<Box<Pair<X, X>>> expand(X x) { throw new RuntimeException(); }
        static <X> void take(Envelope<? extends Box<? extends Pair<X, X>>> b) {}
        void test(List<?> l) {
          // BUG: Diagnostic matches: MESSAGE
          Test.<List<? extends Object>>take(Test.<List<?>>expand(l));
        }
        """);
  }

  @Test
  public void bothSourcePositionsAreMarkedWhenTheTargetHidesTheBound() {
    assertMessage(
        """
        incompatible nullability in type argument for X of Box -> type argument for E of W -> upper bound of wildcard and 2 other differing positions: source has @Nullable String where target requires String
            source: Box<W<? extends @Nullable String>, capture of ? extends Pair<W<? extends @Nullable String>, W<? extends @Nullable String>>>
                                    ^^^^^^^^^^^^^^^^                                         ^^^^^^^^^^^^^^^^               ^^^^^^^^^^^^^^^^
                                    1                                                        2                              3
            target: Box<W<? extends String>, ?>
                                    ^^^^^^   ^
                                    1        2,3
         \s
            1. path: type argument for X of Box -> type argument for E of W -> upper bound of wildcard
               source: @Nullable String
               target: String
         \s
            2. path: type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for E of W -> upper bound of wildcard
               source: @Nullable String
               target: String
               note: for the marked ? in the target, NullAway uses the upper bound Pair<W<? extends String>, W<? extends String>>
         \s
            3. path: type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair -> type argument for E of W -> upper bound of wildcard
               source: @Nullable String
               target: String
        """,
        """
        interface Pair<A, B> {}
        interface Box<X, T extends Pair<X, X>> {}
        interface W<E extends @Nullable Object> {}
        static <X> Box<X, ? extends Pair<X, X>> expand(X x) { throw new RuntimeException(); }
        static <X> void take(Box<X, ?> b) {}
        void test(W<? extends @Nullable String> w) {
          // BUG: Diagnostic matches: MESSAGE
          Test.<W<? extends String>>take(Test.<W<? extends @Nullable String>>expand(w));
        }
        """);
  }

  @Test
  public void sharedComparisonMarksTheSameResolvedPositionsOnce() {
    assertMessage(
        """
        incompatible nullability in type argument for X of Box -> type argument for X of W -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Box<W<?>, Dup<W<?>>>
                          ^         ^
                          1         2
            target: Box<W<? extends Object>, ?>
                                    ^^^^^^   ^
                                    1        2
         \s
            1. path: type argument for X of Box -> type argument for X of W -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in W<?> has the upper bound of type parameter X of W, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> type argument for X of W -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in W<?> has the upper bound of type parameter X of W, which is @Nullable Object (JLS 5.1.10)
               note: for the marked ? in the target, NullAway uses the upper bound Pair<W<? extends Object>, W<? extends Object>>
        """,
        """
        interface W<X extends @Nullable Object> {}
        interface Pair<A, B> {}
        interface Dup<X> extends Pair<X, X> {}
        interface Box<X, T extends Pair<X, X>> {}
        void take(Box<W<? extends Object>, ?> target) {}
        void test(Box<W<?>, Dup<W<?>>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void differentTracksThatLoseTheWrittenSourceMarkCountOnce() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> type argument for E of W -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
            source: Box<W<? extends List<String>>, Pair<Sub<String>, Sub<Integer>>>
            target: Box<W<? extends List<String>>, ?>
                                                   ^
            note: for the marked ? in the target, NullAway uses the upper bound Pair<? extends W<? extends List<String>>, ? extends W<? extends List<String>>>
        """,
        """
        interface Pair<A, B> {}
        interface Box<X, T extends Pair<? extends X, ? extends X>> {}
        interface W<E extends @Nullable Object> {}
        interface Sub<P> extends W<List<@Nullable String>> {}
        void take(Box<W<? extends List<String>>, ?> target) {}
        void test(Box<W<? extends List<String>>, Pair<Sub<String>, Sub<Integer>>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void substitutedAndWrittenBoundsReportTheSamePositions() {
    String bothPositions =
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard and 1 other differing position: source has @Nullable String where target requires String
            source: List<Dup<W<@Nullable String>>>
                               ^^^^^^^^^^^^^^^^
                               1,2
            target: List<? extends Pair<? extends W<? extends String>, ? extends W<? extends String>>>
                                                              ^^^^^^                         ^^^^^^
                                                              1                              2
         \s
            1. path: type argument for E of List -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard
               source: @Nullable String
               target: String
         \s
            2. path: type argument for E of List -> upper bound of wildcard -> type argument for B of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard
               source: @Nullable String
               target: String
        """;
    assertMessages(
        Map.of(
            "SUBSTITUTED",
            bothPositions,
            "WRITTEN",
            bothPositions,
            "SECOND_ONLY",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for B of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard: source has @Nullable String where target requires String
                source: List<Dup<W<@Nullable String>>>
                                   ^^^^^^^^^^^^^^^^
                target: List<? extends Pair<?, ? extends W<? extends String>>>
                                                                     ^^^^^^
            """,
            "WRAPPED",
            """
            incompatible nullability in type argument for V of Map -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard and 1 other differing position: source has @Nullable String where target requires String
                source: Map<Integer, Dup<W<@Nullable String>>>
                                           ^^^^^^^^^^^^^^^^
                                           1,2
                target: Map<Integer, ? extends Pair<? extends W<? extends String>, ? extends W<? extends String>>>
                                                                          ^^^^^^                         ^^^^^^
                                                                          1                              2
             \s
                1. path: type argument for V of Map -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for V of Map -> upper bound of wildcard -> type argument for B of Pair -> upper bound of wildcard -> type argument for T of W -> upper bound of wildcard
                   source: @Nullable String
                   target: String
            """),
        """
        static class W<T extends @Nullable Object> {}
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Dup<T extends @Nullable Object> extends Pair<T, T> {}
        static <X> void accept(List<? extends Pair<? extends X, ? extends X>> arg) {}
        static <X> void acceptSecond(List<? extends Pair<?, ? extends X>> arg) {}
        static void acceptWritten(
            List<? extends Pair<? extends W<? extends String>, ? extends W<? extends String>>> arg) {}
        static <X> void acceptWrapped(Map<Integer, ? extends Pair<? extends X, ? extends X>> arg) {}
        void test(List<Dup<W<@Nullable String>>> value) {
          // BUG: Diagnostic matches: SUBSTITUTED
          Test.<W<? extends String>>accept(value);
          // BUG: Diagnostic matches: SECOND_ONLY
          Test.<W<? extends String>>acceptSecond(value);
          // BUG: Diagnostic matches: WRITTEN
          acceptWritten(value);
        }
        void wrapped(Map<Integer, Dup<W<@Nullable String>>> value) {
          // BUG: Diagnostic matches: WRAPPED
          Test.<W<? extends String>>acceptWrapped(value);
        }
        """);
  }
}
