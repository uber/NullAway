package com.uber.nullaway.jspecify.mismatchmessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * A {@code possible fix:} line that names the variable the source reads offers the source type
 * rewritten with an explicit upper bound on each wildcard whose implicit bound the target rejects.
 * It appears only where the rewritten type removes every difference and prints without losing a
 * type-use annotation. {@link FixTests} checks the edit the fix makes.
 */
public class SourceFixTests extends MismatchMessageTestBase {

  @Test
  public void theFixRewritesEveryMismatchingWildcard() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Map<?, ?>
                        ^  ^
                        1  2
            target: Map<? extends Object, ? extends Object>
                                  ^^^^^^            ^^^^^^
                                  1                 2
         \s
            1. path: type argument for K of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Map<?, ...> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for V of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Map<..., ?> has the upper bound of type parameter V of Map, which is @Nullable Object (JLS 5.1.10)
         \s
            possible fix: declare m as Map<? extends Object, ? extends Object>
        """,
        """
        static void take(Map<? extends Object, ? extends Object> m) {}
        void fixedFormIsAccepted(Map<? extends Object, ? extends Object> m) {
          take(m);
        }
        void test(Map<?, ?> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void theFixLeavesAWildcardTheTargetAllowsToBeNullable() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Map<?, ?>
                        ^
            target: Map<? extends Object, ? extends @Nullable Object>
                                  ^^^^^^
            note: the unbounded wildcard ? in Map<?, ...> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare m as Map<? extends Object, ?>
        """,
        """
        static void take(Map<? extends Object, ? extends @Nullable Object> m) {}
        void fixedFormIsAccepted(Map<? extends Object, ?> m) {
          take(m);
        }
        void test(Map<?, ?> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void theFixSurvivesAMismatchInTheHarmlessDirection() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Box<?, ?>
                        ^
            target: Box<? extends Object, ? extends @Nullable Object>
                                  ^^^^^^
            note: the unbounded wildcard ? in Box<?, ...> has the upper bound of type parameter T of Box, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare b as Box<? extends Object, ?>
        """,
        """
        static class Box<T extends @Nullable Object, U> {}
        static void take(Box<? extends Object, ? extends @Nullable Object> b) {}
        void test(Box<?, ?> b) {
          // BUG: Diagnostic matches: MESSAGE
          take(b);
        }
        void fixedFormIsAccepted(Box<? extends Object, ?> b) {
          take(b);
        }
        """);
  }

  @Test
  public void theFixSurvivesASuperBoundedArgumentTheTargetAlsoDeclaresSuper() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Map<?, ? super String>
                        ^
            target: Map<? extends Object, ? super String>
                                  ^^^^^^
            note: the unbounded wildcard ? in Map<?, ...> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare m as Map<? extends Object, ? super String>
        """,
        """
        static void take(Map<? extends Object, ? super String> m) {}
        void fixedFormIsAccepted(Map<? extends Object, ? super String> m) {
          take(m);
        }
        void test(Map<?, ? super String> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void theFixRewritesAWildcardInsideAnArrayElement() {
    assertMessage(
        """
        incompatible nullability in component type -> type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<?> []
                         ^
            target: Collection<? extends Object> []
                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare lists as List<? extends Object>[]
        """,
        """
        static void takeArray(Collection<? extends Object>[] c) {}
        void fixedFormIsAccepted(List<? extends Object>[] lists) {
          takeArray(lists);
        }
        void test(List<?>[] lists) {
          // BUG: Diagnostic matches: MESSAGE
          takeArray(lists);
        }
        """);
  }

  @Test
  public void theFixRewritesAWildcardInsideANestedTypeArgument() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<List<?>>
                              ^
            target: Collection<? extends List<? extends Object>>
                                                        ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare lists as List<List<? extends Object>>
        """,
        """
        static void takeNested(Collection<? extends List<? extends Object>> c) {}
        void fixedFormIsAccepted(List<List<? extends Object>> lists) {
          takeNested(lists);
        }
        void test(List<List<?>> lists) {
          // BUG: Diagnostic matches: MESSAGE
          takeNested(lists);
        }
        """);
  }

  @Test
  public void theFixRewritesAWildcardInAnEnclosingTypeArgument() {
    assertMessage(
        """
        incompatible nullability in enclosing type -> type argument for T of Outer -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Outer<?>.Inner
                          ^
            target: Outer<? extends Object>.Inner
                                    ^^^^^^
            note: the unbounded wildcard ? in Outer<?> has the upper bound of type parameter T of Outer, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare inner as Outer<? extends Object>.Inner
        """,
        """
        static class Outer<T extends @Nullable Object> {
          class Inner {}
        }
        static void take(Outer<? extends Object>.Inner inner) {}
        void fixedFormIsAccepted(Outer<? extends Object>.Inner inner) {
          take(inner);
        }
        void test(Outer<?>.Inner inner) {
          // BUG: Diagnostic matches: MESSAGE
          take(inner);
        }
        """);
  }

  @Test
  public void theSourceFixIsStillOfferedWhereTheTargetTypeIsNotEditable() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<?>
                         ^
            target: Collection<? extends Object>
                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare l as List<? extends Object>
        """,
        """
        static void take(Collection<? extends Object> c) {}
        void test(List<?> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void noFixWhenAnExplicitBoundMismatchRemains() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Map<?, ? extends @Nullable Object>
                        ^            ^^^^^^^^^^^^^^^^
                        1            2
            target: Map<? extends Object, ? extends Object>
                                  ^^^^^^            ^^^^^^
                                  1                 2
         \s
            1. path: type argument for K of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Map<?, ...> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for V of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
        """,
        """
        static void take(Map<? extends Object, ? extends Object> m) {}
        void test(Map<?, ? extends @Nullable Object> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void noFixWhenAConcreteTypeArgumentAlsoMismatches() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Map<?, @Nullable String>
                        ^  ^^^^^^^^^^^^^^^^
                        1  2
            target: Map<? extends Object, String>
                                  ^^^^^^  ^^^^^^
                                  1       2
         \s
            1. path: type argument for K of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Map<?, @Nullable String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for V of Map
               source: @Nullable String
               target: String
        """,
        """
        static void take(Map<? extends Object, String> m) {}
        void test(Map<?, @Nullable String> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void noFixWhenOneMismatchCannotBeRewritten() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
            source: Map<?, ? super String>
                        ^  ^^^^^^^^^^^^^^
                        1  2
            target: Map<? extends Object, ? extends Object>
                                  ^^^^^^            ^^^^^^
                                  1                 2
         \s
            1. path: type argument for K of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Map<?, ...> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for V of Map -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the wildcard ? super String in Map<..., ? super String> has no upper bound of its own; its upper bound is the bound of type parameter V of Map, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static void take(Map<? extends Object, ? extends Object> m) {}
        void test(Map<?, ? super String> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void noFixWhenBoundsDifferBelowTheTopLevel() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable Object where target requires Object
            source: Holder<?>
                           ^
            target: Holder<? extends List<Object>>
                                          ^^^^^^
            note: the unbounded wildcard ? in Holder<?> has the upper bound of type parameter E of Holder, which is List<@Nullable Object> (JLS 5.1.10)
        """,
        """
        static class Holder<E extends List<@Nullable Object>> {}
        static void take(Holder<? extends List<Object>> h) {}
        void test(Holder<?> h) {
          // BUG: Diagnostic matches: MESSAGE
          take(h);
        }
        """);
  }

  @Test
  public void noFixWhenTheRewrittenTypeHoldsACapture() {
    assertMessage(
        """
        incompatible nullability in type argument for K of Map -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Map<List<?>, capture of ?>
                             ^
            target: Map<? extends List<? extends Object>, ?>
                                                 ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static <T extends @Nullable Object> Map<List<?>, T> make(List<T> l) {
          throw new RuntimeException();
        }
        static void take(Map<? extends List<? extends Object>, ?> m) {}
        void test(List<?> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(make(l));
        }
        """);
  }

  @Test
  public void aPatternVariableGetsNoSourceFix() {
    assertMessages(
        Map.of(
            "NO_FIX",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "TARGET_FIX_ONLY",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fix: declare c as Collection<? extends @Nullable Object>
            """),
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void pattern(Object o) {
          if (o instanceof List<?> l) {
            // BUG: Diagnostic matches: NO_FIX
            take(l);
          }
        }
        void reassignedPattern(Object o) {
          if (o instanceof List<?> l) {
            l = make();
            // BUG: Diagnostic matches: NO_FIX
            take(l);
          }
        }
        void patternWithATargetFix(Object o) {
          if (o instanceof List<?> l) {
            // BUG: Diagnostic matches: TARGET_FIX_ONLY
            Collection<? extends Object> c = l;
            c.hashCode();
          }
        }
        """);
  }

  @Test
  public void aLambdaParameterGetsNoSourceFix() {
    assertMessages(
        Map.of(
            "NO_FIX",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "METHOD_PARAMETER",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fix: declare l as List<? extends Object>
            """),
        """
        interface Sink<T extends @Nullable Object> {
          void accept(T t);
        }
        static void take(Collection<? extends Object> c) {}
        // BUG: Diagnostic matches: NO_FIX
        Sink<List<?>> explicitlyTyped = (List<?> l) -> take(l);
        // BUG: Diagnostic matches: NO_FIX
        Sink<List<?>> implicitlyTyped = l -> take(l);
        Sink<List<?>> block =
            (List<?> l) -> {
              // BUG: Diagnostic matches: NO_FIX
              take(l);
            };
        void methodParameter(List<?> l) {
          // BUG: Diagnostic matches: METHOD_PARAMETER
          take(l);
        }
        """);
  }

  // The printer drops @Tainted and the custom nullable @CanBeNull from the printed types, so
  // TAINTED and CUSTOM_NULLABLE differ from PLAIN only by the missing fix line.
  @Test
  public void theFixIsWithheldWhereItsPrintedFormWouldDropAnAnnotation() {
    CompilationTestHelper helper =
        makeTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                List.of(
                    "-XepOpt:NullAway:OnlyNullMarked=true",
                    "-XepOpt:NullAway:CustomNullableAnnotations=Test.CanBeNull,p.Nullable")));
    Map.of(
            "NULLABLE_WITH_A_VALUE",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, @Nullable String>
                            ^
                target: Map<? extends Object, @Nullable String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, @Nullable String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "ANNOTATED_WILDCARD",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String>
                            ^
                target: Map<? extends Object, String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "NULLABLE_WILDCARD",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String>
                            ^
                target: Map<? extends Object, String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "PLAIN",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String>
                            ^
                target: Map<? extends Object, String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
                possible fix: declare plain as Map<? extends Object, String>
            """,
            "TAINTED",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String>
                            ^
                target: Map<? extends Object, String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "TAINTED_ARRAY_ELEMENT",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String []>
                            ^
                target: Map<? extends Object, String []>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String []> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "CUSTOM_NULLABLE",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Map<?, String>
                            ^
                target: Map<? extends Object, String>
                                      ^^^^^^
                note: the unbounded wildcard ? in Map<?, String> has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
            """)
        .forEach((key, expected) -> helper.expectErrorMessage(key, messageIs(expected)));
    helper
        .addSourceLines(
            "Test.java",
            nullMarkedClass(
                """
        @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
        @interface Tainted {}
        @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
        @interface CanBeNull {}
        static void takeCustom(Map<? extends Object, @CanBeNull String> m) {}
        void customNullable(Map<?, @CanBeNull String> custom) {
          // BUG: Diagnostic matches: CUSTOM_NULLABLE
          takeCustom(custom);
        }
        static void take(Map<? extends Object, String> m) {}
        static void takeArrays(Map<? extends Object, @Tainted String[]> m) {}
        void plain(Map<?, String> plain) {
          // BUG: Diagnostic matches: PLAIN
          take(plain);
        }
        void tainted(Map<?, @Tainted String> tainted) {
          // BUG: Diagnostic matches: TAINTED
          take(tainted);
        }
        void taintedArrayElement(Map<?, @Tainted String[]> m) {
          // BUG: Diagnostic matches: TAINTED_ARRAY_ELEMENT
          takeArrays(m);
        }
        static void takeNullableValues(Map<? extends Object, @Nullable String> m) {}
        void nullableWithAValue(Map<?, @p.Nullable("x") String> m) {
          // BUG: Diagnostic matches: NULLABLE_WITH_A_VALUE
          takeNullableValues(m);
        }
        void annotatedWildcard(Map<@Tainted ?, String> m) {
          // BUG: Diagnostic matches: ANNOTATED_WILDCARD
          take(m);
        }
        // BUG: Diagnostic contains: nullness annotations cannot be written directly on a wildcard
        void nullableWildcard(Map<@Nullable ?, String> m) {
          // BUG: Diagnostic matches: NULLABLE_WILDCARD
          take(m);
        }
        """))
        .addSourceLines(
            "p/Nullable.java",
            """
            package p;
            @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
            public @interface Nullable {
              String value();
            }
            """)
        .doTest();
  }

  @Test
  public void aLocalClassIsPrintedUnderItsSimpleName() {
    String expected =
        """
        incompatible nullability in type argument for T of Local -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Local<?>
                          ^
            target: Local<? extends Object>
                                    ^^^^^^
            note: the unbounded wildcard ? in Local<?> has the upper bound of type parameter T of Local, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare l as Local<? extends Object>
          Did you mean 'Local<? extends Object> l = new Local<String>();'?
        """;
    assertMessages(
        Map.of("INSTANCE_METHOD", expected, "STATIC_METHOD", expected),
        """
        void instanceMethod() {
          class Local<T extends @Nullable Object> {}
          Local<? extends Object> t = new Local<String>();
          Local<?> l = new Local<String>();
          // BUG: Diagnostic matches: INSTANCE_METHOD
          t = l;
        }
        static void staticMethod() {
          class Local<T extends @Nullable Object> {}
          Local<? extends Object> t = new Local<String>();
          Local<?> l = new Local<String>();
          // BUG: Diagnostic matches: STATIC_METHOD
          t = l;
        }
        """);
  }

  @Test
  public void theFixNamesTheFieldItRewrites() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<?>
                         ^
            target: Collection<? extends Object>
                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare field as List<? extends Object>
        """,
        """
        List<?> field = new ArrayList<>();
        void test(List<Object> result) {
          // BUG: Diagnostic matches: MESSAGE
          result.addAll(field);
        }
        """);
  }

  @Test
  public void noFixForAMemberReadThroughAParameterizedReceiver() {
    assertMessage(
        """
        incompatible nullability in type argument for V of Map -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Map<String, List<?>>
                                     ^
            target: Map<String, ? extends List<? extends Object>>
                                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Box<T extends @Nullable Object> {
          Map<T, List<?>> field = new HashMap<>();
        }
        static void takeMap(Map<String, ? extends List<? extends Object>> m) {}
        void test(Box<String> b) {
          // BUG: Diagnostic matches: MESSAGE
          takeMap(b.field);
        }
        """);
  }
}
