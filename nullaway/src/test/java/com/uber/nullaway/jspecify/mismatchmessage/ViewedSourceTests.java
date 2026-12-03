package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/**
 * Where the check views the source as a supertype of its own class, the one the target names, the
 * {@code path:} line names the position in that supertype. A caret goes under the node of the type
 * the reader wrote where the substitution carried that node into the view. A {@code source
 * supertype:} line appears when the listed positions without written-source carets share a single
 * top-level view and that view can mark at least one of them. Separate views still have numbered
 * paths.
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
                reason: the target's ? super bound allows Box<String> as input here. The source only guarantees it can accept Box<@Nullable String>.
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

  // The target lines of INTERSECTION and INTERSECTION_REVERSED have no caret (#2202).
  @Test
  public void aDifferenceIsMarkedOnTheWrittenSourceWhereItHoldsTheNodeAndOnTheSupertypeOtherwise() {
    assertMessages(
        Map.of(
            "SPLIT",
            """
            incompatible nullability in type argument for A of Pair and 1 other differing position: source has @Nullable String where target requires String
                source:           Sub<@Nullable String>
                                      ^^^^^^^^^^^^^^^^
                                      1
                source supertype: Pair<@Nullable String, List<@Nullable String>>
                                                              ^^^^^^^^^^^^^^^^
                                                              2
                target:           Pair<String, List<String>>
                                       ^^^^^^       ^^^^^^
                                       1            2
             \s
                1. path: type argument for A of Pair
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for B of Pair -> type argument for E of List
                   source: @Nullable String
                   target: String
            """,
            "SPLIT_ONE_LEVEL_DOWN",
            """
            incompatible nullability in type argument for A of Pair -> type argument for E of List and 1 other differing position: source has @Nullable String where target requires String
                source:           ListSub<@Nullable String>
                                          ^^^^^^^^^^^^^^^^
                                          1
                source supertype: Pair<List<@Nullable String>, List<@Nullable String>>
                                                                    ^^^^^^^^^^^^^^^^
                                                                    2
                target:           Pair<List<String>, List<String>>
                                            ^^^^^^        ^^^^^^
                                            1             2
             \s
                1. path: type argument for A of Pair -> type argument for E of List
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for B of Pair -> type argument for E of List
                   source: @Nullable String
                   target: String
            """,
            "INTERSECTION",
            """
            incompatible nullability in type argument for T of A and 1 other differing position: source has @Nullable String where target requires String
                source:           B<@Nullable String>
                                    ^^^^^^^^^^^^^^^^
                                    1
                source supertype: D<@Nullable String>
                                    ^^^^^^^^^^^^^^^^
                                    2
                target:           A<String> & D<String>
             \s
                1. path: type argument for T of A
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for T of D
                   source: @Nullable String
                   target: String
            """,
            "INTERSECTION_REVERSED",
            """
            incompatible nullability in type argument for T of D and 1 other differing position: source has @Nullable String where target requires String
                source:           C<@Nullable String>
                                    ^^^^^^^^^^^^^^^^
                                    2
                source supertype: D<@Nullable String>
                                    ^^^^^^^^^^^^^^^^
                                    1
                target:           D<String> & A<String>
             \s
                1. path: type argument for T of D
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for T of A
                   source: @Nullable String
                   target: String
            """),
        """
        interface Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Sub<T extends @Nullable Object> implements Pair<T, List<@Nullable String>> {}
        static void takePair(Pair<String, List<String>> p) {}
        void split(Sub<@Nullable String> s) {
          // BUG: Diagnostic matches: SPLIT
          takePair(s);
        }
        static class ListSub<T extends @Nullable Object>
            implements Pair<List<T>, List<@Nullable String>> {}
        static void takeListPair(Pair<List<String>, List<String>> p) {}
        void splitOneLevelDown(ListSub<@Nullable String> s) {
          // BUG: Diagnostic matches: SPLIT_ONE_LEVEL_DOWN
          takeListPair(s);
        }
        interface A<T extends @Nullable Object> {}
        interface D<T extends @Nullable Object> {}
        static class B<X extends @Nullable Object> implements A<X>, D<@Nullable String> {}
        static class C<X extends @Nullable Object> implements D<@Nullable String>, A<X> {}
        static void intersection(Object o) {
          var x = (A<String> & D<String>) o;
          // BUG: Diagnostic matches: INTERSECTION
          x = new B<@Nullable String>();
        }
        static void intersectionReversed(Object o) {
          var x = (D<String> & A<String>) o;
          // BUG: Diagnostic matches: INTERSECTION_REVERSED
          x = new C<@Nullable String>();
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

  // Below the root of the type, the source lines of the BELOW_ROOT keys get no caret and no
  // source supertype line (#2197).
  // The check compares the bound of BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS and
  // BELOW_ROOT_BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS as Holder declares it, where NonNullHolder
  // declares a non-null one, and reports a false positive (#2206).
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
            """,
            "BELOW_THE_IMPLICIT_BOUND",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source:           HolderSub
                source supertype: Base<Holder<?>>
                                              ^
                target:           Base<? extends Holder<? extends List<String>>>
                                                                       ^^^^^^
                note: the unbounded wildcard ? in Holder<?> has the upper bound of type parameter E of Holder, which is List<@Nullable String> (JLS 5.1.10)
            """,
            "BELOW_THE_IMPLICIT_BOUND_INSIDE_A_MAP",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for V of Map -> upper bound of wildcard -> type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source:           MapOfHolderSub
                source supertype: Base<Map<String, Holder<?>>>
                                                          ^
                target:           Base<? extends Map<String, ? extends Holder<? extends List<String>>>>
                                                                                             ^^^^^^
                note: the unbounded wildcard ? in Holder<?> has the upper bound of type parameter E of Holder, which is List<@Nullable String> (JLS 5.1.10)
            """,
            "BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source:           NonNullHolderSub
                source supertype: Base<NonNullHolder<?>>
                                                     ^
                target:           Base<? extends Holder<? extends List<String>>>
                                                                       ^^^^^^
            """,
            "BELOW_ROOT_BELOW_THE_IMPLICIT_BOUND",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for B of Base -> upper bound of wildcard -> type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: List<HolderSub>
                target: List<? extends Base<? extends Holder<? extends List<String>>>>
                                                                            ^^^^^^
                note: the unbounded wildcard ? in the source has the upper bound List<@Nullable String> (JLS 5.1.10)
            """,
            "BELOW_ROOT_BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for B of Base -> upper bound of wildcard -> type argument for E of Holder -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: List<NonNullHolderSub>
                target: List<? extends Base<? extends Holder<? extends List<String>>>>
                                                                            ^^^^^^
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
        static class Holder<E extends List<@Nullable String>> {}
        static class HolderSub extends Base<Holder<?>> {}
        static void takeHolder(Base<? extends Holder<? extends List<String>>> b) {}
        void belowTheImplicitBound(HolderSub s) {
          // BUG: Diagnostic matches: BELOW_THE_IMPLICIT_BOUND
          takeHolder(s);
        }
        static class MapOfHolderSub extends Base<Map<String, Holder<?>>> {}
        static void takeMapOfHolder(
            Base<? extends Map<String, ? extends Holder<? extends List<String>>>> b) {}
        void belowTheImplicitBoundInsideAMap(MapOfHolderSub s) {
          // BUG: Diagnostic matches: BELOW_THE_IMPLICIT_BOUND_INSIDE_A_MAP
          takeMapOfHolder(s);
        }
        static class NonNullHolder<E extends List<String>> extends Holder<E> {}
        static class NonNullHolderSub extends Base<NonNullHolder<?>> {}
        void belowTheImplicitBoundOfASubclass(NonNullHolderSub s) {
          // BUG: Diagnostic matches: BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS
          takeHolder(s);
        }
        static void takeListOfHolder(List<? extends Base<? extends Holder<? extends List<String>>>> l) {}
        void belowRootBelowTheImplicitBound(List<HolderSub> l) {
          // BUG: Diagnostic matches: BELOW_ROOT_BELOW_THE_IMPLICIT_BOUND
          takeListOfHolder(l);
        }
        void belowRootBelowTheImplicitBoundOfASubclass(List<NonNullHolderSub> l) {
          // BUG: Diagnostic matches: BELOW_ROOT_BELOW_THE_IMPLICIT_BOUND_OF_A_SUBCLASS
          takeListOfHolder(l);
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

  @Test
  public void aSupertypeLineIsPrintedOnlyWhereItCarriesACaret() {
    assertMessages(
        Map.of(
            "WRITTEN_NODE_AND_A_NODE_OF_A_NESTED_CLASS",
            """
            incompatible nullability in type argument for A of Base -> type argument for E of List and 1 other differing position: source has @Nullable String where target requires String
                source: Sub<List<@Nullable String>>
                                 ^^^^^^^^^^^^^^^^
                                 1
                target: Base<List<String>, ? extends Inner<List<String>>>
                                  ^^^^^^                        ^^^^^^
                                  1                             2
             \s
                1. path: type argument for A of Base -> type argument for E of List
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for B of Base -> upper bound of wildcard -> type argument for Y of Inner -> type argument for E of List
                   source: @Nullable String
                   target: String
            """,
            "ONLY_A_NODE_OF_A_NESTED_CLASS",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for Y of Inner -> type argument for E of List: source has @Nullable String where target requires String
                source: Sub<List<@Nullable String>>
                target: Base<?, ? extends Inner<List<String>>>
                                                     ^^^^^^
            """,
            "ONLY_A_NODE_OF_A_NESTED_CLASS_BELOW_A_LIST",
            """
            incompatible nullability in type argument for B of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard -> type argument for Y of Inner -> type argument for E of List: source has @Nullable String where target requires String
                source: ListSub<String>
                target: Base<?, ? extends List<? extends Inner<List<String>>>>
                                                                    ^^^^^^
            """,
            "A_NODE_OF_THE_SUBCLASS_DECLARATION",
            """
            incompatible nullability in type argument for B of Base -> type argument for E of List: source has @Nullable String where target requires String
                source:           Declared
                source supertype: Base<String, List<@Nullable String>>
                                                    ^^^^^^^^^^^^^^^^
                target:           Base<String, List<String>>
                                                    ^^^^^^
            """),
        """
        static class Base<A extends @Nullable Object, B extends @Nullable Object> {}
        static class Inner<Y extends @Nullable Object> {}
        static class SubInner extends Inner<List<@Nullable String>> {}
        static class Sub<X extends @Nullable Object> extends Base<X, SubInner> {}
        static void take(Base<List<String>, ? extends Inner<List<String>>> b) {}
        static void takeOne(Base<?, ? extends Inner<List<String>>> b) {}
        void writtenNodeAndANodeOfANestedClass(Sub<List<@Nullable String>> s) {
          // BUG: Diagnostic matches: WRITTEN_NODE_AND_A_NODE_OF_A_NESTED_CLASS
          take(s);
        }
        void onlyANodeOfANestedClass(Sub<List<@Nullable String>> s) {
          // BUG: Diagnostic matches: ONLY_A_NODE_OF_A_NESTED_CLASS
          takeOne(s);
        }
        static class ListSub<X extends @Nullable Object> extends Base<X, List<SubInner>> {}
        static void takeList(Base<?, ? extends List<? extends Inner<List<String>>>> b) {}
        void onlyANodeOfANestedClassBelowAList(ListSub<String> s) {
          // BUG: Diagnostic matches: ONLY_A_NODE_OF_A_NESTED_CLASS_BELOW_A_LIST
          takeList(s);
        }
        static class Declared extends Base<String, List<@Nullable String>> {}
        static void takeDeclared(Base<String, List<String>> b) {}
        void aNodeOfTheSubclassDeclaration(Declared d) {
          // BUG: Diagnostic matches: A_NODE_OF_THE_SUBCLASS_DECLARATION
          takeDeclared(d);
        }
        """);
  }
}
