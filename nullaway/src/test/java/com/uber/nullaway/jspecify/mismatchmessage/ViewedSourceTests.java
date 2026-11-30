package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/**
 * Where the check views the source as a supertype of its own class, the one the target names, the
 * {@code path:} line names the position in that supertype. A caret goes under the node of the type
 * the reader wrote where the substitution carried that node into the view. Where the source itself
 * is viewed as a supertype and the node at fault is not in the written type, the message prints the
 * view on a {@code source supertype:} line and draws the source carets under it.
 */
public class ViewedSourceTests extends MismatchMessageTestBase {

  @Test
  public void aCarriedOverNodeInsideAWildcardBoundIsMarkedOnTheWrittenSource() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
            source: Sub<? extends List<@Nullable String>>
                                       ^^^^^^^^^^^^^^^^
            target: Base<? extends List<String>>
                                        ^^^^^^
        """,
        """
        static class Base<T extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> extends Base<T> {}
        static void take(Base<? extends List<String>> b) {}
        void test(Sub<? extends List<@Nullable String>> s) {
          // BUG: Diagnostic matches: MESSAGE
          take(s);
        }
        """);
  }

  @Test
  public void aCarriedOverNodeInsideAnArrayElementIsMarkedOnTheWrittenSource() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> component type: source has @Nullable String where target requires String
            source: Sub<@Nullable String []>
                        ^^^^^^^^^^^^^^^^
            target: Base<String []>
                         ^^^^^^
        """,
        """
        static class Base<T extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> extends Base<T> {}
        static void take(Base<String[]> b) {}
        void test(Sub<@Nullable String[]> s) {
          // BUG: Diagnostic matches: MESSAGE
          take(s);
        }
        """);
  }

  @Test
  public void aCarriedOverCaptureIsMarkedOnTheWrittenSourceAndKeepsItsProvenance() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Sub<capture of ?>
                        ^^^^^^^^^^^^
            target: Base<? extends Object>
                                   ^^^^^^
            note: capture of ? is the captured type argument for T of Sub, whose upper bound is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Base<T extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> extends Base<T> {}
        static void take(Base<? extends Object> b) {}
        static Sub<?> make() {
          throw new RuntimeException();
        }
        void test() {
          // BUG: Diagnostic matches: MESSAGE
          take(make());
        }
        """);
  }

  @Test
  public void aNodeFromTheSubclassDeclarationIsMarkedOnTheViewedSource() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> type argument for E of List: source has @Nullable String where target requires String
            source:           Sub
            source supertype: Base<List<@Nullable String>>
                                        ^^^^^^^^^^^^^^^^
            target:           Base<List<String>>
                                        ^^^^^^
        """,
        """
        static class Base<T extends @Nullable Object> {}
        static class Sub extends Base<List<@Nullable String>> {}
        static void take(Base<List<String>> b) {}
        void test(Sub s) {
          // BUG: Diagnostic matches: MESSAGE
          take(s);
        }
        """);
  }

  @Test
  public void
      aTypeTheSubclassDeclarationWritesIsMarkedOnTheViewedSourceEvenWhereTheReaderWroteIt() {
    assertMessages(
        Map.of(
            "SELF",
            """
            incompatible nullability in type argument for T of Base: a non-wildcard type argument must have the same nullability in source and target; source has Sub where target requires @Nullable Sub
                source:           Sub
                source supertype: Base<Sub>
                                       ^^^
                target:           Base<@Nullable Sub>
                                       ^^^^^^^^^^^^^
            """,
            "ARGUMENT",
            """
            incompatible nullability in type argument for T of Base: a non-wildcard type argument must have the same nullability in source and target; source has Sub where target requires @Nullable Sub
                source:           Holder<Sub>
                source supertype: Base<Sub>
                                       ^^^
                target:           Base<@Nullable Sub>
                                       ^^^^^^^^^^^^^
            """),
        """
        interface Base<T extends @Nullable Object> {}
        static final class Sub implements Base<Sub> {}
        static final class Holder<H extends @Nullable Object> implements Base<Sub> {}
        static void take(Base<@Nullable Sub> b) {}
        void self(Sub s) {
          // BUG: Diagnostic matches: SELF
          take(s);
        }
        void argument(Holder<Sub> h) {
          // BUG: Diagnostic matches: ARGUMENT
          take(h);
        }
        """);
  }

  @Test
  public void anArrayTheSubclassDeclarationWritesIsFollowedIntoItsElement() {
    assertMessages(
        Map.of(
            "WRITTEN_ELEMENT",
            """
            incompatible nullability in type argument for T of Box -> component type: source has @Nullable String where target requires String
                source:           Strings
                source supertype: Box<@Nullable String []>
                                      ^^^^^^^^^^^^^^^^
                target:           Box<String []>
                                      ^^^^^^
            """,
            "PASSED_ELEMENT",
            """
            incompatible nullability in type argument for T of Box -> component type: source has @Nullable String where target requires String
                source: Elements<@Nullable String>
                                 ^^^^^^^^^^^^^^^^
                target: Box<String []>
                            ^^^^^^
            """),
        """
        interface Box<T extends @Nullable Object> {}
        static final class Strings implements Box<@Nullable String[]> {}
        static final class Elements<E extends @Nullable Object> implements Box<E[]> {}
        static void take(Box<String[]> b) {}
        void written(Strings s) {
          // BUG: Diagnostic matches: WRITTEN_ELEMENT
          take(s);
        }
        void passed(Elements<@Nullable String> e) {
          // BUG: Diagnostic matches: PASSED_ELEMENT
          take(e);
        }
        """);
  }

  @Test
  public void aViewNestedInADeclaredSupertypeStillReachesTheWrittenArgument() {
    assertMessages(
        Map.of(
            "PASSED",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: Sub<@Nullable String>
                            ^^^^^^^^^^^^^^^^
                target: Base<? extends List<String>>
                                            ^^^^^^
            """,
            "BELOW_ANNOTATED",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> type argument for E of List: source has @Nullable String where target requires String
                source: Annotated<List<@Nullable String>>
                                       ^^^^^^^^^^^^^^^^
                target: Base<? extends List<@Nullable List<String>>>
                                                           ^^^^^^
            """,
            "VIEWED_BELOW_ANNOTATED",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: Annotated<ArrayList<@Nullable String>>
                                            ^^^^^^^^^^^^^^^^
                target: Base<? extends List<? extends @Nullable List<String>>>
                                                                     ^^^^^^
            """,
            "WRITTEN",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source:           Strings
                source supertype: Base<ArrayList<@Nullable String>>
                                                 ^^^^^^^^^^^^^^^^
                target:           Base<? extends List<String>>
                                                      ^^^^^^
            """),
        """
        interface Base<B extends @Nullable Object> {}
        static final class Sub<T extends @Nullable Object> implements Base<ArrayList<T>> {}
        static final class Strings implements Base<ArrayList<@Nullable String>> {}
        static void take(Base<? extends List<String>> b) {}
        void passed(Sub<@Nullable String> s) {
          // BUG: Diagnostic matches: PASSED
          take(s);
        }
        static final class Annotated<A extends @Nullable Object> implements Base<List<@Nullable A>> {}
        static void takeNested(Base<? extends List<@Nullable List<String>>> b) {}
        void belowAnnotated(Annotated<List<@Nullable String>> a) {
          // BUG: Diagnostic matches: BELOW_ANNOTATED
          takeNested(a);
        }
        static void takeViewed(Base<? extends List<? extends @Nullable List<String>>> b) {}
        void viewedBelowAnnotated(Annotated<ArrayList<@Nullable String>> a) {
          // BUG: Diagnostic matches: VIEWED_BELOW_ANNOTATED
          takeViewed(a);
        }
        void written(Strings s) {
          // BUG: Diagnostic matches: WRITTEN
          take(s);
        }
        """);
  }

  @Test
  public void aTypeVariableBelowAWildcardBoundOfTheDeclaredSupertypeIsMarkedAtTheWrittenArgument() {
    assertMessages(
        Map.of(
            "UPPER_BOUND",
            """
            incompatible nullability in type argument for B of Base -> type argument for E of List -> upper bound of wildcard -> type argument for X of Box: source has @Nullable String where target requires String
                source: Sub<@Nullable String>
                            ^^^^^^^^^^^^^^^^
                target: Base<List<? extends Box<String>>>
                                                ^^^^^^
            """,
            "LOWER_BOUND",
            """
            incompatible nullability in type argument for B of Base -> type argument for E of List -> lower bound of wildcard -> type argument for X of Box: source has @Nullable String where target requires String
                source: SuperSub<@Nullable String>
                                 ^^^^^^^^^^^^^^^^
                target: Base<List<? super Box<String>>>
                                              ^^^^^^
            """,
            "WRITTEN",
            """
            incompatible nullability in type argument for B of Base -> type argument for E of List -> upper bound of wildcard -> type argument for X of Box: source has @Nullable String where target requires String
                source:           Strings
                source supertype: Base<List<? extends Box<@Nullable String>>>
                                                          ^^^^^^^^^^^^^^^^
                target:           Base<List<? extends Box<String>>>
                                                          ^^^^^^
            """),
        """
        static class Base<B extends @Nullable Object> {}
        static class Box<X extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> extends Base<List<? extends Box<T>>> {}
        static class SuperSub<T extends @Nullable Object> extends Base<List<? super Box<T>>> {}
        static class Strings extends Base<List<? extends Box<@Nullable String>>> {}
        static void take(Base<List<? extends Box<String>>> b) {}
        static void takeSuper(Base<List<? super Box<String>>> b) {}
        void upperBound(Sub<@Nullable String> s) {
          // BUG: Diagnostic matches: UPPER_BOUND
          take(s);
        }
        void lowerBound(SuperSub<@Nullable String> s) {
          // BUG: Diagnostic matches: LOWER_BOUND
          takeSuper(s);
        }
        void written(Strings s) {
          // BUG: Diagnostic matches: WRITTEN
          take(s);
        }
        """);
  }

  // The target line of an intersection has no caret under either differing position (#2202).
  @Test
  public void eachComponentOfAnIntersectionTargetIsComparedUnderItsOwnView() {
    assertMessage(
        """
        incompatible nullability in type argument for T of A and 1 other differing position: source has @Nullable String where target requires String
            source: B
            target: A<String> & D<String>
         \s
            1. path: type argument for T of A
               source: @Nullable String
               target: String
         \s
            2. path: type argument for T of D
               source: @Nullable String
               target: String
        """,
        """
        interface A<T extends @Nullable Object> {}
        interface D<T extends @Nullable Object> {}
        static class B implements A<@Nullable String>, D<@Nullable String> {}
        static void test(Object o) {
          var x = (A<String> & D<String>) o;
          // BUG: Diagnostic matches: MESSAGE
          x = new B();
        }
        """);
  }

  // The written source is the capture of ? extends A<@Nullable String>, while the comparison steps
  // into B; the type argument of A is not the one compared, so the source line gets no caret.
  @Test
  public void theTypeArgumentOfAnotherIntersectionComponentIsNotMarked() {
    assertMessage(
        """
        incompatible nullability in type argument for E of B: a non-wildcard type argument must have the same nullability in source and target; source has String where target requires @Nullable String
            source:           capture of ? extends A<@Nullable String>
            source supertype: B<String>
                                ^^^^^^
            target:           B<@Nullable String>
                                ^^^^^^^^^^^^^^^^
        """,
        """
        interface A<E extends @Nullable Object> { E a(); }
        interface B<E extends @Nullable Object> { E b(); }
        interface Holder<E extends @Nullable Object, T extends A<@Nullable E> & B<E>> {
          T get();
        }
        interface Factory<E extends @Nullable Object> {
          Holder<E, ? extends A<@Nullable E>> fromA();
        }
        static void test(Factory<String> factory) {
          // BUG: Diagnostic matches: MESSAGE
          B<@Nullable String> result = factory.fromA().get();
        }
        """);
  }

  // Below the root of the type, the source line of BELOW_ROOT gets no caret and no source supertype
  // line (#2197).
  @Test
  public void aWildcardFromTheSubclassDeclarationIsNamedOnlyWhereALinePrintsIt() {
    assertMessages(
        Map.of(
            "LIST",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source:           ListSub
                source supertype: Base<List<?>>
                                            ^
                target:           Base<? extends List<? extends Object>>
                                                                ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "MAP",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for V of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source:           MapSub
                source supertype: Base<Map<String, ?>>
                                                   ^
                target:           Base<? extends Map<String, ? extends Object>>
                                                                       ^^^^^^
                note: the unbounded wildcard ? in Map<String, ?> has the upper bound of type parameter V of Map, which is @Nullable Object (JLS 5.1.10)
            """,
            "BELOW_ROOT",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<ListSub>
                target: List<? extends Base<? extends List<? extends Object>>>
                                                                     ^^^^^^
                note: the unbounded wildcard ? in the source has the upper bound @Nullable Object (JLS 5.1.10)
            """),
        """
        static class Base<B> {}
        static class ListSub extends Base<List<?>> {}
        static class MapSub extends Base<Map<String, ?>> {}
        static void take(Base<? extends List<? extends Object>> b) {}
        static void takeMap(Base<? extends Map<String, ? extends Object>> b) {}
        static void takeList(List<? extends Base<? extends List<? extends Object>>> l) {}
        void list(ListSub s) {
          // BUG: Diagnostic matches: LIST
          take(s);
        }
        void map(MapSub s) {
          // BUG: Diagnostic matches: MAP
          takeMap(s);
        }
        void belowRoot(List<ListSub> l) {
          // BUG: Diagnostic matches: BELOW_ROOT
          takeList(l);
        }
        """);
  }

  @Test
  public void aPathAcrossAViewReachesIntoWhateverTheSubclassPassed() {
    assertMessage(
        """
        incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Indirect<?>
                             ^
            target: Base<? extends List<? extends Object>>
                                                  ^^^^^^
            note: the unbounded wildcard ? in Indirect<?> has the upper bound of type parameter X of Indirect, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Base<B> {}
        static class Indirect<X extends @Nullable Object> extends Base<List<X>> {}
        static void take(Base<? extends List<? extends Object>> b) {}
        void test(Indirect<?> i) {
          // BUG: Diagnostic matches: MESSAGE
          take(i);
        }
        """);
  }

  // b.Result extends a.Result, so the call reaches NullAway and both sides print as
  // "Result".
  @Test
  public void aSubclassOfTheSameSimpleNameIsMarkedOnTheWrittenSource() {
    makeHelper()
        .addSourceLines(
            "a/Result.java",
            """
            package a;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Result<T extends @Nullable Object> {}
            """)
        .addSourceLines(
            "b/Result.java",
            """
            package b;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Result<T extends @Nullable Object> extends a.Result<T> {}
            """)
        .expectErrorMessage(
            "MESSAGE",
            messageIs(
                """
                incompatible nullability in type argument for T of Result: source has @Nullable String where target requires String
                    source: Result<@Nullable String>
                                   ^^^^^^^^^^^^^^^^
                    target: Result<String>
                                   ^^^^^^
                """))
        .addSourceLines(
            "Test.java",
            nullMarkedClass(
                """
                static void take(a.Result<String> r) {}
                void test(b.Result<@Nullable String> r) {
                  // BUG: Diagnostic matches: MESSAGE
                  take(r);
                }
                """))
        .doTest();
  }

  @Test
  public void aReorderingSubclassIsMarkedAtTheArgumentItPassesOn() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for A of Pair: source has @Nullable String where target requires String
            source: List<Swap<String, @Nullable String>>
                                      ^^^^^^^^^^^^^^^^
            target: List<? extends Pair<String, String>>
                                        ^^^^^^
        """,
        """
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Swap<X extends @Nullable Object, Y extends @Nullable Object> extends Pair<Y, X> {}
        static void take(List<? extends Pair<String, String>> l) {}
        void test(List<Swap<String, @Nullable String>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void aReorderingSubclassInsideAnArrayIsMarkedAtTheArgumentItPassesOn() {
    assertMessage(
        """
        incompatible nullability in component type -> type argument for A of Pair: source has @Nullable String where target requires String
            source: Swap<String, @Nullable String> []
                                 ^^^^^^^^^^^^^^^^
            target: Pair<String, String> []
                         ^^^^^^
        """,
        """
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Swap<X extends @Nullable Object, Y extends @Nullable Object> extends Pair<Y, X> {}
        static void take(Pair<String, String>[] a) {}
        void test(Swap<String, @Nullable String>[] a) {
          // BUG: Diagnostic matches: MESSAGE
          take(a);
        }
        """);
  }

  @Test
  public void aReorderingSubclassTwoLevelsDownIsMarkedAtTheArgumentItPassesOn() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard -> type argument for A of Pair: source has @Nullable String where target requires String
            source: List<List<Swap<String, @Nullable String>>>
                                           ^^^^^^^^^^^^^^^^
            target: List<? extends List<? extends Pair<String, String>>>
                                                       ^^^^^^
        """,
        """
        static class Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Swap<X extends @Nullable Object, Y extends @Nullable Object> extends Pair<Y, X> {}
        static void take(List<? extends List<? extends Pair<String, String>>> l) {}
        void test(List<List<Swap<String, @Nullable String>>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void anEnclosingTypeArgumentOfASubclassIsMarkedOnTheWrittenSource() {
    assertMessage(
        """
        incompatible nullability in enclosing type -> type argument for T of Outer: source has @Nullable String where target requires String
            source: Outer<@Nullable String>.SubInner
                          ^^^^^^^^^^^^^^^^
            target: Outer<String>.Inner
                          ^^^^^^
        """,
        """
        static class Outer<T extends @Nullable Object> {
          class Inner {}
          class SubInner extends Inner {}
        }
        static void take(Outer<String>.Inner i) {}
        void test(Outer<@Nullable String>.SubInner s) {
          // BUG: Diagnostic matches: MESSAGE
          take(s);
        }
        """);
  }

  @Test
  public void eachOfTwoNestedNodesTheViewMarksGetsItsOwnCaretRow() {
    assertMessages(
        Map.of(
            "NESTED_PAIR",
            """
            incompatible nullability in type argument for A of Pair -> upper bound of wildcard and 1 other differing position: source has @Nullable List<@Nullable String> where target requires List<@Nullable String>
                source: Same<@Nullable List<@Nullable String>>
                             ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
                             1
                                            ^^^^^^^^^^^^^^^^
                                            2
                target: Pair<? extends List<@Nullable String>, ? extends @Nullable List<String>>
                                       ^^^^^^^^^^^^^^^^^^^^^^                           ^^^^^^
                                       1                                                2
             \s
                1. path: type argument for A of Pair -> upper bound of wildcard
                   source: @Nullable List<@Nullable String>
                   target: List<@Nullable String>
             \s
                2. path: type argument for B of Pair -> upper bound of wildcard -> type argument for E of List
                   source: @Nullable String
                   target: String
            """,
            "SIBLING_AFTER_A_NESTED_PAIR",
            """
            incompatible nullability in type argument for A of Triple -> upper bound of wildcard and 2 other differing positions: source has @Nullable List<@Nullable String> where target requires List<@Nullable String>
                source: SameThenOther<@Nullable List<@Nullable String>, @Nullable String>
                                      ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^  ^^^^^^^^^^^^^^^^
                                      1                                 3
                                                     ^^^^^^^^^^^^^^^^
                                                     2
                target: Triple<? extends List<@Nullable String>, ? extends @Nullable List<String>, String>
                                         ^^^^^^^^^^^^^^^^^^^^^^                           ^^^^^^   ^^^^^^
                                         1                                                2        3
             \s
                1. path: type argument for A of Triple -> upper bound of wildcard
                   source: @Nullable List<@Nullable String>
                   target: List<@Nullable String>
             \s
                2. path: type argument for B of Triple -> upper bound of wildcard -> type argument for E of List
                   source: @Nullable String
                   target: String
             \s
                3. path: type argument for C of Triple
                   source: @Nullable String
                   target: String
            """,
            "THREE_DEEP",
            """
            incompatible nullability in type argument for A of Triple -> upper bound of wildcard and 2 other differing positions: source has @Nullable List<@Nullable List<@Nullable String>> where target requires List<@Nullable List<@Nullable String>>
                source: Thrice<@Nullable List<@Nullable List<@Nullable String>>>
                               ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
                               1
                                              ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
                                              2
                                                             ^^^^^^^^^^^^^^^^
                                                             3
                target: Triple<? extends List<@Nullable List<@Nullable String>>, ? extends @Nullable List<List<@Nullable String>>, ? extends @Nullable List<@Nullable List<String>>>
                                         ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^                           ^^^^^^^^^^^^^^^^^^^^^^                                           ^^^^^^
                                         1                                                                2                                                                3
             \s
                1. path: type argument for A of Triple -> upper bound of wildcard
                   source: @Nullable List<@Nullable List<@Nullable String>>
                   target: List<@Nullable List<@Nullable String>>
             \s
                2. path: type argument for B of Triple -> upper bound of wildcard -> type argument for E of List
                   source: @Nullable List<@Nullable String>
                   target: List<@Nullable String>
             \s
                3. path: type argument for C of Triple -> upper bound of wildcard -> type argument for E of List -> type argument for E of List
                   source: @Nullable String
                   target: String
            """),
        """
        interface Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        interface Triple<A extends @Nullable Object, B extends @Nullable Object, C extends @Nullable Object> {}
        interface Same<T extends @Nullable Object> extends Pair<T, T> {}
        interface SameThenOther<T extends @Nullable Object, U extends @Nullable Object> extends Triple<T, T, U> {}
        interface Thrice<T extends @Nullable Object> extends Triple<T, T, T> {}
        static void takePair(Pair<? extends List<@Nullable String>, ? extends @Nullable List<String>> p) {}
        static void takeTriple(Triple<? extends List<@Nullable String>, ? extends @Nullable List<String>, String> t) {}
        static void takeThrice(Triple<? extends List<@Nullable List<@Nullable String>>, ? extends @Nullable List<List<@Nullable String>>, ? extends @Nullable List<@Nullable List<String>>> t) {}
        void nestedPair(Same<@Nullable List<@Nullable String>> s) {
          // BUG: Diagnostic matches: NESTED_PAIR
          takePair(s);
        }
        void siblingAfterANestedPair(SameThenOther<@Nullable List<@Nullable String>, @Nullable String> s) {
          // BUG: Diagnostic matches: SIBLING_AFTER_A_NESTED_PAIR
          takeTriple(s);
        }
        void threeDeep(Thrice<@Nullable List<@Nullable List<@Nullable String>>> s) {
          // BUG: Diagnostic matches: THREE_DEEP
          takeThrice(s);
        }
        """);
  }
}
