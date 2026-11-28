package com.uber.nullaway.jspecify.mismatchmessage;

import org.junit.Test;

/**
 * A caret marks, in both printed types, the smallest node that differs in nullness, and no node the
 * target accepts as it is. Differences below one printed node, such as a {@code ?} whose implicit
 * bound holds two of them, share its caret, which is numbered for each.
 */
public class CaretTests extends MismatchMessageTestBase {

  @Test
  public void onlyTheInnermostDifferingNodeIsMarkedInsideAWildcardBound() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
            source: List<? extends List<@Nullable String>>
                                        ^^^^^^^^^^^^^^^^
            target: List<? extends List<String>>
                                        ^^^^^^
        """,
        """
        static void take(List<? extends List<String>> l) {}
        void test(List<? extends List<@Nullable String>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void caretSkipsATypeArgumentTheTargetAccepts() {
    assertMessage(
        """
        incompatible nullability in type argument for V of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Map<? extends String, ? extends @Nullable Object>
                                                    ^^^^^^^^^^^^^^^^
            target: Map<? extends Object, ? extends Object>
                                                    ^^^^^^
        """,
        """
        static void take(Map<? extends Object, ? extends Object> m) {}
        void accepted(Map<? extends String, ? extends Object> m) {
          take(m);
        }
        void test(Map<? extends String, ? extends @Nullable Object> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void caretNamesTheConcreteArgumentWhenEveryWildcardIsAccepted() {
    assertMessage(
        """
        incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
            source: Map<? extends String, @Nullable String>
                                          ^^^^^^^^^^^^^^^^
            target: Map<? extends Object, String>
                                          ^^^^^^
        """,
        """
        static void take(Map<? extends Object, String> m) {}
        void accepted(Map<? extends String, String> m) {
          take(m);
        }
        void test(Map<? extends String, @Nullable String> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void caretMarksTheFailingArgumentWhereTheTargetRepeatsAType() {
    assertMessage(
        """
        incompatible nullability in type argument for C of Three: source has @Nullable String where target requires String
            source: Three<? extends String, String, @Nullable String>
                                                    ^^^^^^^^^^^^^^^^
            target: Three<? extends Object, String, String>
                                                    ^^^^^^
        """,
        """
        static class Three<A, B, C extends @Nullable Object> {}
        static void take(Three<? extends Object, String, String> t) {}
        void test(Three<? extends String, String, @Nullable String> t) {
          // BUG: Diagnostic matches: MESSAGE
          take(t);
        }
        """);
  }

  @Test
  public void onlyTheFailingArgumentIsNamedBesideAWildcardTheTargetAccepts() {
    assertMessage(
        """
        incompatible nullability in type argument for C of Three: source has @Nullable String where target requires String
            source: Three<?, String, @Nullable String>
                                     ^^^^^^^^^^^^^^^^
            target: Three<? extends @Nullable Object, String, String>
                                                              ^^^^^^
        """,
        """
        static class Three<A, B, C extends @Nullable Object> {}
        static void take(Three<? extends @Nullable Object, String, String> t) {}
        void test(Three<?, String, @Nullable String> t) {
          // BUG: Diagnostic matches: MESSAGE
          take(t);
        }
        """);
  }

  @Test
  public void bothPositionsAreMarkedWhereOneInstanceFillsTwoTypeArguments() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other position: source has @Nullable Object where target requires Object
            source: Map<capture of ?, capture of ?>
                        ^^^^^^^^^^^^  ^^^^^^^^^^^^
                        1             2
            target: Map<? extends Object, ? extends Object>
                                  ^^^^^^            ^^^^^^
                                  1                 2
         \s
            1. path: type argument for K of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the wildcard in the source is the type argument for E of List
         \s
            2. path: type argument for V of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the wildcard in the source is the type argument for E of List
        """,
        """
        static <T extends @Nullable Object> Map<T, T> duplicate(List<T> x) {
          throw new RuntimeException();
        }
        static void take(Map<? extends Object, ? extends Object> m) {}
        void test(List<?> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(duplicate(l));
        }
        """);
  }

  @Test
  public void aMismatchInsideAnArrayElementTypeArgumentIsMarked() {
    assertMessage(
        """
        incompatible nullability in component type -> type argument for E of List: source has @Nullable String where target requires String
            source: List<@Nullable String> []
                         ^^^^^^^^^^^^^^^^
            target: List<String> []
                         ^^^^^^
        """,
        """
        static void take(List<String>[] l) {}
        void test(List<@Nullable String>[] l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void aNullableArrayComponentTypeIsMarkedInsideATypeArgument() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> component type: source has @Nullable String where target requires String
            source: List<@Nullable String []>
                         ^^^^^^^^^^^^^^^^
            target: List<String []>
                         ^^^^^^
        """,
        """
        static void take(List<String[]> l) {}
        void test(List<@Nullable String[]> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void aNullableArrayTypeIsMarkedInsideATypeArgument() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List: source has String @Nullable [] where target requires String []
            source: List<String @Nullable []>
                         ^^^^^^^^^^^^^^^^^^^
            target: List<String []>
                         ^^^^^^^^^
        """,
        """
        static void take(List<String[]> l) {}
        void test(List<String @Nullable []> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void twoMismatchesUnderOneWildcardShareItsCaret() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Foo -> upper bound of wildcard -> type argument for K of Map and 1 other position: source has @Nullable String where target requires String
            source: Foo<?>
                        ^
                        1,2
            target: Foo<? extends Map<String, String>>
                                      ^^^^^^  ^^^^^^
                                      1       2
         \s
            1. path: type argument for T of Foo -> upper bound of wildcard -> type argument for K of Map
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is Map<@Nullable String, @Nullable String> (JLS 5.1.10)
         \s
            2. path: type argument for T of Foo -> upper bound of wildcard -> type argument for V of Map
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is Map<@Nullable String, @Nullable String> (JLS 5.1.10)
        """,
        """
        static class Foo<T extends Map<@Nullable String, @Nullable String>> {}
        static void take(Foo<? extends Map<String, String>> f) {}
        void test(Foo<?> f) {
          // BUG: Diagnostic matches: MESSAGE
          take(f);
        }
        """);
  }

  @Test
  public void twoMismatchesUnderOneNestedWildcardShareItsCaret() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for T of Foo -> upper bound of wildcard -> type argument for K of Map and 1 other position: source has @Nullable String where target requires String
            source: List<Foo<?>>
                             ^
                             1,2
            target: List<? extends Foo<? extends Map<String, String>>>
                                                     ^^^^^^  ^^^^^^
                                                     1       2
         \s
            1. path: type argument for E of List -> upper bound of wildcard -> type argument for T of Foo -> upper bound of wildcard -> type argument for K of Map
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is Map<@Nullable String, @Nullable String> (JLS 5.1.10)
         \s
            2. path: type argument for E of List -> upper bound of wildcard -> type argument for T of Foo -> upper bound of wildcard -> type argument for V of Map
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is Map<@Nullable String, @Nullable String> (JLS 5.1.10)
        """,
        """
        static class Foo<T extends Map<@Nullable String, @Nullable String>> {}
        static void take(List<? extends Foo<? extends Map<String, String>>> f) {}
        void test(List<Foo<?>> f) {
          // BUG: Diagnostic matches: MESSAGE
          take(f);
        }
        """);
  }
}
