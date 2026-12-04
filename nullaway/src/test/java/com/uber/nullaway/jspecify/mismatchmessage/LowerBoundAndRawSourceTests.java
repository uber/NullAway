package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/**
 * A difference in a {@code ? super} bound is located like any other, and the target side reads as
 * {@code a supertype of} the bound the target states. A raw source has no type arguments to compare
 * and draws no message at all, and neither does an array of a raw target type.
 */
public class LowerBoundAndRawSourceTests extends MismatchMessageTestBase {

  @Test
  public void aLowerBoundDifferenceIsMarkedInBothTypes() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> lower bound of wildcard: source has String where target requires a supertype of @Nullable String
            source: List<? super String>
                                 ^^^^^^
            target: List<? super @Nullable String>
                                 ^^^^^^^^^^^^^^^^
            reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
        """,
        """
        static void takeNonNullLower(List<? super String> l) {}
        static void takeNullableLower(List<? super @Nullable String> l) {}
        void nullableSourceLowerBound(List<? super @Nullable String> l) {
          takeNonNullLower(l);
        }
        void nonNullSourceLowerBound(List<? super String> l) {
          // BUG: Diagnostic matches: MESSAGE
          takeNullableLower(l);
        }
        """);
  }

  @Test
  public void aLowerBoundDifferenceIsMarkedAcrossASupertypeView() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> lower bound of wildcard: source has String where target requires a supertype of @Nullable String
            source: Sub<? super String>
                                ^^^^^^
            target: Base<? super @Nullable String>
                                 ^^^^^^^^^^^^^^^^
            reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
        """,
        """
        static class Base<T extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> extends Base<T> {}
        static void take(Base<? super @Nullable String> b) {}
        void test(Sub<? super String> s) {
          // BUG: Diagnostic matches: MESSAGE
          take(s);
        }
        """);
  }

  @Test
  public void eachNumberedLowerBoundDifferenceSaysTheTargetRequiresASupertype() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> lower bound of wildcard and 1 other differing position: source has String where target requires a supertype of @Nullable String
            source: Map<? super String, ? super String>
                                ^^^^^^          ^^^^^^
                                1               2
            target: Map<? super @Nullable String, ? super @Nullable String>
                                ^^^^^^^^^^^^^^^^          ^^^^^^^^^^^^^^^^
                                1                         2
         \s
            1. path: type argument for K of Map -> lower bound of wildcard
               source: String
               target: a supertype of @Nullable String
               reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
         \s
            2. path: type argument for V of Map -> lower bound of wildcard
               source: String
               target: a supertype of @Nullable String
               reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
        """,
        """
        static void takeLower(Map<? super @Nullable String, ? super @Nullable String> m) {}
        void numberedLower(Map<? super String, ? super String> m) {
          // BUG: Diagnostic matches: MESSAGE
          takeLower(m);
        }
        """);
  }

  @Test
  public void twoDifferencesInsideOneLowerBoundShareAnExplanation() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for A of Box and 1 other differing position: source has @Nullable String where target requires String
            source: List<? super Box<@Nullable String, @Nullable Integer>>
                                     ^^^^^^^^^^^^^^^^  ^^^^^^^^^^^^^^^^^
                                     1                 2
            target: List<? super Box<String, Integer>>
                                     ^^^^^^  ^^^^^^^
                                     1       2
         \s
            1. path: type argument for E of List -> lower bound of wildcard -> type argument for A of Box
               source: @Nullable String
               target: String
               reason: the target's ? super bound allows Box<String, Integer> as input here. The source only guarantees it can accept Box<@Nullable String, @Nullable Integer>.
         \s
            2. path: type argument for E of List -> lower bound of wildcard -> type argument for B of Box
               source: @Nullable Integer
               target: Integer
        """,
        """
        interface Box<A extends @Nullable Object, B extends @Nullable Object> {}
        void take(List<? super Box<String, Integer>> target) {}
        void test(List<? super Box<@Nullable String, @Nullable Integer>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void aRawTypeOnEitherSideIsAcceptedWithNoMismatchToReport() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            nullMarkedClass(
                """
                @SuppressWarnings("rawtypes")
                void rawSource(List raw) {
                  List<String> typed = raw;
                  typed.hashCode();
                }
                @SuppressWarnings("rawtypes")
                void rawArrayTarget(List<@Nullable String>[] typed) {
                  List[] raw = typed;
                  raw.hashCode();
                }
                """))
        .doTest();
  }

  @Test
  public void underALowerBoundTheTargetIsTheSubtypeSide() {
    assertMessages(
        Map.of(
            "REORDERING_SUBCLASS",
            """
            incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for B of Pair: a non-wildcard type argument must have the same nullability in source and target; source has String where target requires @Nullable String
                source: List<capture of ? super Pair<Integer, String>>
                                                              ^^^^^^
                target: List<? super Rev<@Nullable String, Integer>>
                                         ^^^^^^^^^^^^^^^^
                reason: the target's ? super bound allows Rev<@Nullable String, Integer> as input here. The source only guarantees it can accept Pair<Integer, String>.
            """,
            "WILDCARD_ONLY_IN_SOURCE",
            """
            incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for T of Box: source has Object where target requires a supertype of @Nullable String
                source: List<capture of ? super Box<? extends Object>>
                                                              ^^^^^^
                target: List<? super Box<@Nullable String>>
                                         ^^^^^^^^^^^^^^^^
                reason: the target's ? super bound allows Box<@Nullable String> as input here. The source only guarantees it can accept Box<? extends Object>.
            """,
            "TWO_LOWER_BOUNDS",
            """
            incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for E of List -> lower bound of wildcard: source has @Nullable String where target requires String
                source: List<? super List<? super @Nullable String>>
                                                  ^^^^^^^^^^^^^^^^
                target: List<? super List<? super String>>
                                                  ^^^^^^
                reason: the target's ? super bound allows List<? super String> as input here. The source only guarantees it can accept List<? super @Nullable String>.
            """,
            "TWO_LOWER_BOUNDS_THEN_A_TYPE_ARGUMENT",
            """
            incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for E of List -> lower bound of wildcard -> type argument for T of Box: source has @Nullable String where target requires String
                source: List<? super List<? super Box<@Nullable String>>>
                                                      ^^^^^^^^^^^^^^^^
                target: List<? super List<? super Box<String>>>
                                                      ^^^^^^
                reason: the target's ? super bound allows List<? super Box<String>> as input here. The source only guarantees it can accept List<? super Box<@Nullable String>>.
            """),
        """
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Rev<X extends @Nullable Object, Y extends @Nullable Object> extends Pair<Y, X> {}
        static class Box<T extends @Nullable Object> {}
        static List<? super Pair<Integer, String>> pairs() { throw new RuntimeException(); }
        static List<? super Box<? extends Object>> boxes() { throw new RuntimeException(); }
        void reorderingSubclass() {
          // BUG: Diagnostic matches: REORDERING_SUBCLASS
          List<? super Rev<@Nullable String, Integer>> l = pairs();
          l.hashCode();
        }
        void wildcardOnlyInSource() {
          // BUG: Diagnostic matches: WILDCARD_ONLY_IN_SOURCE
          List<? super Box<@Nullable String>> l = boxes();
          l.hashCode();
        }
        static void takeTwo(List<? super List<? super String>> l) {}
        void twoLowerBounds(List<? super List<? super @Nullable String>> l) {
          // BUG: Diagnostic matches: TWO_LOWER_BOUNDS
          takeTwo(l);
        }
        static void takeTwoBoxes(List<? super List<? super Box<String>>> l) {}
        void twoLowerBoundsThenATypeArgument(List<? super List<? super Box<@Nullable String>>> l) {
          // BUG: Diagnostic matches: TWO_LOWER_BOUNDS_THEN_A_TYPE_ARGUMENT
          takeTwoBoxes(l);
        }
        """);
  }
}
