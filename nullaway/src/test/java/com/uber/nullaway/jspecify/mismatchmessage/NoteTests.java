package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/**
 * A target wildcard note gives the upper bound used at a marked {@code ?}. A source note says where
 * the source takes a nullness its printed form does not show: the upper bound an unbounded or
 * lower-bounded wildcard takes from its type parameter, or the upper bound of a captured wildcard.
 * It prints the class the wildcard is a type argument of, with every other type argument whose
 * printed form contains {@code ?} or {@code <} written as {@code ...}. A source that prints its own
 * nullness gets no note.
 */
public class NoteTests extends MismatchMessageTestBase {

  @Test
  public void eachMarkedTargetWildcardGetsItsOwnBound() {
    assertMessage(
        """
        incompatible nullability in type argument for A of Trio -> upper bound of wildcard -> type argument for E of List and 2 other differing positions: source has @Nullable String where target requires String
            source: Trio<List<@Nullable String>, List<@Nullable Integer>, List<@Nullable String>>
                              ^^^^^^^^^^^^^^^^        ^^^^^^^^^^^^^^^^^        ^^^^^^^^^^^^^^^^
                              1                       2                        3
            target: Trio<?, ?, ?>
                         ^  ^  ^
                         1  2  3
         \s
            1. path: type argument for A of Trio -> upper bound of wildcard -> type argument for E of List
               source: @Nullable String
               target: String
               note: for the marked ? in the target, NullAway uses the upper bound List<String>
         \s
            2. path: type argument for B of Trio -> upper bound of wildcard -> type argument for E of List
               source: @Nullable Integer
               target: Integer
               note: for the marked ? in the target, NullAway uses the upper bound List<Integer>
         \s
            3. path: type argument for C of Trio -> upper bound of wildcard -> type argument for E of List
               source: @Nullable String
               target: String
               note: for the marked ? in the target, NullAway uses the upper bound List<String>
        """,
        """
        interface Trio<A extends List<String>, B extends List<Integer>, C extends List<String>> {}
        void take(Trio<?, ?, ?> target) {}
        void test(Trio<List<@Nullable String>, List<@Nullable Integer>, List<@Nullable String>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void targetWildcardWithAnExplicitLowerBoundGetsNoBareWildcardNote() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has Object where target requires a supertype of @Nullable Object
            source: List<? super List<? extends Object>>
                                                ^^^^^^
            target: List<? super List<? super String>>
                                      ^^^^^^^^^^^^^^
            reason: the target's ? super bound allows List<? super String> as input here. The source only guarantees it can accept List<? extends Object>.
        """,
        """
        void take(List<? super List<? super String>> target) {}
        void test(List<? super List<? extends Object>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void targetWildcardWhoseUpperBoundContainsACaptureGetsNoNote() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for B of Pair: source has @Nullable String where target requires String
            source: Box<Integer, Pair<Integer, @Nullable String>>
                                               ^^^^^^^^^^^^^^^^
            target: Box<?, ?>
                           ^
        """,
        """
        interface Pair<A, B extends @Nullable Object> {}
        interface Box<X, T extends Pair<X, String>> {}
        void take(Box<?, ?> target) {}
        void test(Box<Integer, Pair<Integer, @Nullable String>> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void distinctBoundsWithTheSameSimpleNameDoNotShareProvenance() {
    makeHelper()
        .addSourceLines("a/Bound.java", "package a; public class Bound {}")
        .addSourceLines("b/Bound.java", "package b; public class Bound extends a.Bound {}")
        .expectErrorMessage(
            "PACKAGE_SUBCLASS",
            messageIs(
                """
                incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Bound where target requires Bound
                    source: Sub<?>
                                ^
                    target: Base<? extends Bound>
                                           ^^^^^
                """))
        .expectErrorMessage(
            "PACKAGE_GRANDCHILD",
            messageIs(
                """
                incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Bound where target requires Bound
                    source: Child<?>
                                  ^
                    target: Base<? extends Bound>
                                           ^^^^^
                """))
        .expectErrorMessage(
            "EQUIVALENT_BOUND",
            messageIs(
                """
                incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Bound where target requires Bound
                    source: Same<?>
                                 ^
                    target: Base<? extends Bound>
                                           ^^^^^
                    note: the unbounded wildcard ? in Same<?> has the upper bound of type parameter U of Same, which is @Nullable Bound (JLS 5.1.10)
                """))
        .addSourceLines(
            "Test.java",
            nullMarkedClass(
                """
                static class Base<T extends a.@Nullable Bound> {}
                static class Sub<U extends b.@Nullable Bound> extends Base<U> {}
                static class Child<V extends b.@Nullable Bound> extends Sub<V> {}
                static class Same<U extends a.@Nullable Bound> extends Base<U> {}
                static void take(Base<? extends a.Bound> value) {}
                void direct(Sub<?> value) {
                  // BUG: Diagnostic matches: PACKAGE_SUBCLASS
                  take(value);
                }
                void transitive(Child<?> value) {
                  // BUG: Diagnostic matches: PACKAGE_GRANDCHILD
                  take(value);
                }
                void equivalent(Same<?> value) {
                  // BUG: Diagnostic matches: EQUIVALENT_BOUND
                  take(value);
                }
                """))
        .doTest();
  }

  @Test
  public void sameNamedBoundFromANestedSubclassDoesNotSupplyTheNote() {
    assertMessages(
        Map.of(
            "NESTED_SUBCLASS",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Limit where target requires Limit
                source: Sub<?>
                            ^
                target: Base<? extends Limit>
                                       ^^^^^
            """,
            "NESTED_GRANDCHILD",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable Limit where target requires Limit
                source: Child<?>
                              ^
                target: Base<? extends Limit>
                                       ^^^^^
            """),
        """
        static class One { static class Limit {} }
        static class Two { static class Limit extends One.Limit {} }
        static class Base<T extends One.@Nullable Limit> {}
        static class Sub<U extends Two.@Nullable Limit> extends Base<U> {}
        static class Child<V extends Two.@Nullable Limit> extends Sub<V> {}
        static void take(Base<? extends One.Limit> value) {}
        void direct(Sub<?> value) {
          // BUG: Diagnostic matches: NESTED_SUBCLASS
          take(value);
        }
        void transitive(Child<?> value) {
          // BUG: Diagnostic matches: NESTED_GRANDCHILD
          take(value);
        }
        """);
  }

  @Test
  public void omitsNoteWhenTheComparedSupertypeLeavesAnEnclosingParameterUnsubstituted() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable List<O> where target requires List<String>
            source: Sub<?>
                        ^
            target: Outer<String>.Base<? extends List<String>>
                                                 ^^^^^^^^^^^^
        """,
        """
        static class Outer<O> { class Base<T extends @Nullable List<O>> {} }
        static class Sub<U extends @Nullable List<String>> extends Outer<String>.Base<U> {
          Sub(Outer<String> outer) { outer.super(); }
        }
        static void take(Outer<String>.Base<? extends List<String>> value) {}
        void equivalent(Sub<?> value) {
          // BUG: Diagnostic matches: MESSAGE
          take(value);
        }
        """);
  }

  @Test
  public void equivalentIntersectionBoundsKeepTheNoteRegardlessOfInterfaceOrder() {
    assertMessages(
        Map.of(
            "REORDERED_INTERFACES",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> component type: source has @Nullable String where target requires String
                source: Same<?>
                             ^
                target: Base<? extends Pair<? extends String [], ?>>
                                                      ^^^^^^
                note: the unbounded wildcard ? in Same<?> has the upper bound of type parameter U of Same, which is Pair<? extends @Nullable String [], ?> & Second & First (JLS 5.1.10)
            """,
            "NARROWER_ARRAY_COMPONENT",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> component type: source has @Nullable String where target requires String
                source: Narrow<?>
                               ^
                target: Base<? extends Pair<? extends String [], ?>>
                                                      ^^^^^^
            """,
            "ADDITIONAL_INTERSECTION_COMPONENT",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard -> type argument for A of Pair -> upper bound of wildcard -> component type: source has @Nullable String where target requires String
                source: Additional<?>
                                   ^
                target: Base<? extends Pair<? extends String [], ?>>
                                                      ^^^^^^
            """),
        """
        interface Pair<A extends @Nullable Object, B extends @Nullable Object> {}
        interface First {}
        interface Second {}
        interface Extra {}
        static class Base<T extends Pair<? extends @Nullable String[], ?> & First & Second> {}
        static class Same<U extends Pair<? extends @Nullable String[], ?> & Second & First> extends Base<U> {}
        static class Narrow<U extends Pair<? extends String[], ?> & First & Second> extends Base<U> {}
        static class Additional<U extends Pair<? extends @Nullable String[], ?> & First & Second & Extra>
            extends Base<U> {}
        static void take(Base<? extends Pair<? extends String[], ?>> value) {}
        void equivalent(Same<?> value) {
          // BUG: Diagnostic matches: REORDERED_INTERFACES
          take(value);
        }
        void narrower(Narrow<?> value) {
          // BUG: Diagnostic matches: NARROWER_ARRAY_COMPONENT
          take(value);
        }
        void extraComponent(Additional<?> value) {
          // BUG: Diagnostic matches: ADDITIONAL_INTERSECTION_COMPONENT
          take(value);
        }
        """);
  }

  @Test
  public void omitsNoteWhenStatedArgumentsWouldChangeTheComparedBound() {
    assertMessages(
        Map.of(
            "STATED_ENCLOSING_ARGUMENT",
            """
            incompatible nullability in type argument for T of Inner -> upper bound of wildcard: source has @Nullable List<A> where target requires Object
                source: Outer<String>.Inner<?>
                                            ^
                target: Outer<String>.Inner<? extends Object>
                                                      ^^^^^^
            """,
            "UNSTATED_ENCLOSING_ARGUMENT",
            """
            incompatible nullability in type argument for T of Inner -> upper bound of wildcard: source has @Nullable List<A> where target requires Object
                source: Outer<?>.Inner<?>
                                       ^
                target: Outer<?>.Inner<? extends Object>
                                                 ^^^^^^
                note: the unbounded wildcard ? in Inner<?> has the upper bound of type parameter T of Inner, which is @Nullable List<A> (JLS 5.1.10)
            """),
        """
        static class Outer<A extends @Nullable Object> {
          class Inner<T extends @Nullable List<A>> {}
        }
        static void takeInner(Outer<String>.Inner<? extends Object> value) {}
        static void takeUnstated(Outer<?>.Inner<? extends Object> value) {}
        void enclosed(Outer<String>.Inner<?> value) {
          // BUG: Diagnostic matches: STATED_ENCLOSING_ARGUMENT
          takeInner(value);
        }
        void unstated(Outer<?>.Inner<?> value) {
          // BUG: Diagnostic matches: UNSTATED_ENCLOSING_ARGUMENT
          takeUnstated(value);
        }
        """);
  }

  @Test
  public void omitsNotesWhenDependentNullnessDiffersFromTheComparedBound() {
    assertMessages(
        Map.of(
            "NONNULL_DEPENDENT_BOUND",
            """
            incompatible nullability in type argument for T of NonNullBound -> upper bound of wildcard: source has @Nullable String where target requires String
                source: NonNullBound<@Nullable String, ?>
                                                       ^
                target: NonNullBound<@Nullable String, ? extends String>
                                                                 ^^^^^^
            """,
            "NONNULL_ARGUMENT_IN_BOUND",
            """
            incompatible nullability in type argument for T of NonNullArgument -> upper bound of wildcard: source has @Nullable List<@Nullable String> where target requires List<String>
                source: NonNullArgument<@Nullable String, ?>
                                                          ^
                target: NonNullArgument<@Nullable String, ? extends List<String>>
                                                                    ^^^^^^^^^^^^
            """,
            "NULLABLE_ARGUMENT_IN_BOUND",
            """
            incompatible nullability in type argument for T of NullableArgument -> upper bound of wildcard: source has @Nullable List<String> where target requires List<String>
                source: NullableArgument<String, ?>
                                                 ^
                target: NullableArgument<String, ? extends List<String>>
                                                           ^^^^^^^^^^^^
            """),
        """
        static class NonNullBound<X extends @Nullable Object, T extends @NonNull X> {}
        static class NonNullArgument<X extends @Nullable Object, T extends @Nullable List<@NonNull X>> {}
        static class NullableArgument<X extends @Nullable Object, T extends @Nullable List<@Nullable X>> {}
        static class NullableBound<X extends @Nullable Object, T extends @Nullable X> {}
        void test(
            NonNullBound<@Nullable String, ?> a,
            NonNullArgument<@Nullable String, ?> b,
            NullableArgument<String, ?> c,
            NullableBound<String, ?> d) {
          // BUG: Diagnostic matches: NONNULL_DEPENDENT_BOUND
          NonNullBound<@Nullable String, ? extends String> at = a;
          // BUG: Diagnostic matches: NONNULL_ARGUMENT_IN_BOUND
          NonNullArgument<@Nullable String, ? extends List<String>> bt = b;
          // BUG: Diagnostic matches: NULLABLE_ARGUMENT_IN_BOUND
          NullableArgument<String, ? extends List<String>> ct = c;
          NullableBound<String, ? extends String> compatible = d;
        }
        """);
  }

  @Test
  public void aCaptureInSeveralBoundArgumentsKeepsItsParameterName() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Shared -> upper bound of wildcard: source has @Nullable Pair<capture of ?, capture of ?> where target requires Pair<?, ?>
            source: Shared<?>
                           ^
            target: Shared<? extends Pair<?, ?>>
                                     ^^^^^^^^^^
            note: the unbounded wildcard ? in Shared<?> has the upper bound of type parameter T of Shared, which is @Nullable Pair<T, T> (JLS 5.1.10)
        """,
        """
        interface Pair<A, B> {}
        static class Shared<T extends @Nullable Pair<T, T>> {}
        static void take(Shared<? extends Pair<?, ?>> value) {}
        void test(Shared<?> source) {
          // BUG: Diagnostic matches: MESSAGE
          take(source);
        }
        """);
  }

  @Test
  public void noteNamesAnAlreadySubstitutedBoundInAnInnerClass() {
    assertMessages(
        Map.of(
            "SAME_HOLDER",
            """
            incompatible nullability in type argument for U of Independent -> upper bound of wildcard: source has @Nullable List<Integer> where target requires Object
                source: Outer<String>.Independent<Integer, ?>
                                                           ^
                target: Outer<String>.Independent<Integer, ? extends Object>
                                                                     ^^^^^^
                note: the unbounded wildcard ? in Independent<Integer, ?> has the upper bound of type parameter U of Independent, which is @Nullable List<Integer> (JLS 5.1.10)
            """,
            "SUBCLASS_HOLDER",
            """
            incompatible nullability in type argument for U of Independent -> upper bound of wildcard: source has @Nullable List<Integer> where target requires Object
                source: Aligned<?>
                                ^
                target: Outer<String>.Independent<Integer, ? extends Object>
                                                                     ^^^^^^
                note: the unbounded wildcard ? in Aligned<?> has the upper bound of type parameter U of Aligned, which is @Nullable List<Integer> (JLS 5.1.10)
            """),
        """
        static class Outer<A extends @Nullable Object> {
          class Independent<B extends @Nullable Object, U extends @Nullable List<B>> {}
        }
        static class Aligned<U extends @Nullable List<Integer>>
            extends Outer<String>.Independent<Integer, U> {
          Aligned(Outer<String> outer) { outer.super(); }
        }
        static void take(Outer<String>.Independent<Integer, ? extends Object> value) {}
        void sameHolder(Outer<String>.Independent<Integer, ?> value) {
          // BUG: Diagnostic matches: SAME_HOLDER
          take(value);
        }
        void subclassHolder(Aligned<?> value) {
          // BUG: Diagnostic matches: SUBCLASS_HOLDER
          take(value);
        }
        """);
  }

  @Test
  public void boundProvenancePreservesParametricNullnessOfTypeVariableUses() {
    assertMessages(
        Map.of(
            "PROJECTED_NULLABLE_CAPABLE_VARIABLE",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable List<@Nullable String> where target requires List<@Nullable String>
                source: Sub<@Nullable String, ?>
                                              ^
                target: Base<@Nullable String, ? extends List<@Nullable String>>
                                                         ^^^^^^^^^^^^^^^^^^^^^^
            """,
            "UNPROJECTED_NULLABLE_CAPABLE_VARIABLE",
            """
            incompatible nullability in type argument for T of Base -> upper bound of wildcard: source has @Nullable List<@Nullable String> where target requires List<@Nullable String>
                source: Exact<@Nullable String, ?>
                                                ^
                target: Base<@Nullable String, ? extends List<@Nullable String>>
                                                         ^^^^^^^^^^^^^^^^^^^^^^
                note: the unbounded wildcard ? in Exact<@Nullable String, ?> has the upper bound of type parameter U of Exact, which is @Nullable List<@Nullable String> (JLS 5.1.10)
            """,
            "PROJECTED_NON_NULL_BOUNDED_VARIABLE",
            """
            incompatible nullability in type argument for T of NonNullBase -> upper bound of wildcard: source has @Nullable Map<String, String> where target requires Map<String, String>
                source: NonNullSub<String, ?>
                                           ^
                target: NonNullBase<String, ? extends Map<String, String>>
                                                      ^^^^^^^^^^^^^^^^^^^
                note: the unbounded wildcard ? in NonNullSub<String, ?> has the upper bound of type parameter U of NonNullSub, which is @Nullable Map<String, String> (JLS 5.1.10)
            """),
        """
        static class Base<A extends @Nullable Object, T extends @Nullable List<A>> {}
        static class Sub<A extends @Nullable Object, U extends @Nullable List<@NonNull A>>
            extends Base<A, U> {}
        static class Exact<A extends @Nullable Object, U extends @Nullable List<A>>
            extends Base<A, U> {}
        static void take(Base<@Nullable String, ? extends List<@Nullable String>> b) {}
        void projected(Sub<@Nullable String, ?> sub) {
          // BUG: Diagnostic matches: PROJECTED_NULLABLE_CAPABLE_VARIABLE
          take(sub);
        }
        void unprojected(Exact<@Nullable String, ?> exact) {
          // BUG: Diagnostic matches: UNPROJECTED_NULLABLE_CAPABLE_VARIABLE
          take(exact);
        }
        static class NonNullBase<A extends Object, T extends @Nullable Map<A, A>> {}
        static class NonNullSub<A extends Object, U extends @Nullable Map<@NonNull A, @NonNull A>>
            extends NonNullBase<A, U> {}
        static void takeNonNull(NonNullBase<String, ? extends Map<String, String>> b) {}
        void nonNullBounded(NonNullSub<String, ?> sub) {
          // BUG: Diagnostic matches: PROJECTED_NON_NULL_BOUNDED_VARIABLE
          takeNonNull(sub);
        }
        """);
  }

  @Test
  public void differingArgumentsOfAnEnclosingTypeChangeTheComparedBound() {
    assertMessage(
        """
        incompatible nullability in type argument for T of InnerBase -> upper bound of wildcard: source has Owner<@Nullable String>.@Nullable Child where target requires Owner<@Nullable String>.Child
            source: InnerSub<?>
                             ^
            target: InnerBase<? extends Owner<@Nullable String>.Child>
                                        ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
        """,
        """
        static class Owner<A extends @Nullable Object> { class Child {} }
        static class InnerBase<T extends Owner<@Nullable String>.@Nullable Child> {}
        static class InnerSub<U extends Owner<String>.@Nullable Child> extends InnerBase<U> {}
        static void takeInnerBase(InnerBase<? extends Owner<@Nullable String>.Child> b) {}
        void differingEnclosingType(InnerSub<?> sub) {
          // BUG: Diagnostic matches: MESSAGE
          takeInnerBase(sub);
        }
        """);
  }

  // A List<?> passed to Collection.addAll, as issue #1822 reported it. The message used to print
  // the two types and that List<?> is a subtype of Collection<?>, which read as a contradiction.
  @Test
  public void anUnboundedWildcardNamesTheTypeParameterItsUpperBoundComesFrom() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<?>
                         ^
            target: Collection<? extends Object>
                                         ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        Collection<Object> copy(List<?> list) {
          List<Object> result = new ArrayList<>();
          // BUG: Diagnostic matches: MESSAGE
          result.addAll(list);
          return result;
        }
        Collection<Object> copyNonNull(List<? extends Object> list) {
          List<Object> result = new ArrayList<>();
          result.addAll(list);
          return result;
        }
        static void takeNullable(Collection<? extends @Nullable Object> c) {}
        void nullableTarget(List<?> list) {
          takeNullable(list);
        }
        """);
  }

  @Test
  public void theNotePrintsOnlyTheWildcardItMeansAndSimpleTypeArguments() {
    assertMessage(
        """
        incompatible nullability in type argument for B of Triple -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Triple<String, ?, List<String>>
                                   ^
            target: Triple<String, ? extends Object, ?>
                                             ^^^^^^
            note: the unbounded wildcard ? in Triple<String, ?, ...> has the upper bound of type parameter B of Triple, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Triple<A extends @Nullable Object, B extends @Nullable Object, C extends @Nullable Object> {}
        static void take(Triple<String, ? extends Object, ?> t) {}
        void test(Triple<String, ?, List<String>> t) {
          // BUG: Diagnostic matches: MESSAGE
          take(t);
        }
        """);
  }

  @Test
  public void theNoteGivesTheBoundWithTheOtherTypeArgumentsSubstituted() {
    assertMessage(
        """
        incompatible nullability in type argument for B of Foo -> upper bound of wildcard: source has @Nullable List<String> where target requires List<String>
            source: Foo<String, ?>
                                ^
            target: Foo<String, ? extends List<String>>
                                          ^^^^^^^^^^^^
            note: the unbounded wildcard ? in Foo<String, ?> has the upper bound of type parameter B of Foo, which is @Nullable List<String> (JLS 5.1.10)
        """,
        """
        static class Foo<A extends @Nullable Object, B extends @Nullable List<A>> {}
        static void take(Foo<String, ? extends List<String>> f) {}
        void test(Foo<String, ?> f) {
          // BUG: Diagnostic matches: MESSAGE
          take(f);
        }
        """);
  }

  @Test
  public void aSuperBoundedWildcardNamesTheTypeParameterItsUpperBoundComesFrom() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<? super String>
                         ^^^^^^^^^^^^^^
            target: Collection<? extends Object>
                                         ^^^^^^
            note: the wildcard ? super String in List<? super String> has no upper bound of its own; its upper bound is the bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static void take(Collection<? extends Object> c) {}
        void test(List<? super String> list) {
          // BUG: Diagnostic matches: MESSAGE
          take(list);
        }
        """);
  }

  @Test
  public void anExplicitlyWrittenNullableBoundDrawsNoNote() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard: source has @Nullable String where target requires String
            source: List<? extends @Nullable String>
                                   ^^^^^^^^^^^^^^^^
            target: List<? extends String>
                                   ^^^^^^
        """,
        """
        static void take(List<? extends String> l) {}
        void test(List<? extends @Nullable String> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  @Test
  public void noNoteWhereTheUseStatesItsOwnNullness() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable T where target requires Object
            source: Box<@Nullable T>
                        ^^^^^^^^^^^
            target: Box<? extends Object>
                                  ^^^^^^
        """,
        """
        static class Box<T extends @Nullable Object> {}
        static void takeNonNull(Box<? extends Object> b) {}
        static <T> void theBoundAloneIsAccepted(Box<T> b) {
          takeNonNull(b);
        }
        static <T> void test(Box<@Nullable T> b) {
          // BUG: Diagnostic matches: MESSAGE
          takeNonNull(b);
        }
        """);
  }

  @Test
  public void aWildcardWhoseImplicitBoundHoldsTheMismatchNamesItsTypeParameter() {
    assertMessage(
        """
        incompatible nullability in type argument for T of Foo -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
            source: Foo<?>
                        ^
            target: Foo<? extends List<String>>
                                       ^^^^^^
            note: the unbounded wildcard ? in Foo<?> has the upper bound of type parameter T of Foo, which is List<@Nullable String> (JLS 5.1.10)
        """,
        """
        static class Foo<T extends List<@Nullable String>> {}
        static void take(Foo<? extends List<String>> f) {}
        void test(Foo<?> f) {
          // BUG: Diagnostic matches: MESSAGE
          take(f);
        }
        """);
  }

  @Test
  public void aNestedWildcardWhoseImplicitBoundHoldsTheMismatchNamesItsTypeParameter() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for T of Foo -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
            source: List<Foo<?>>
                             ^
            target: List<? extends Foo<? extends List<String>>>
                                                      ^^^^^^
            note: the unbounded wildcard ? in Foo<?> has the upper bound of type parameter T of Foo, which is List<@Nullable String> (JLS 5.1.10)
        """,
        """
        static class Foo<T extends List<@Nullable String>> {}
        static void take(List<? extends Foo<? extends List<String>>> f) {}
        void test(List<Foo<?>> f) {
          // BUG: Diagnostic matches: MESSAGE
          take(f);
        }
        """);
  }

  @Test
  public void aWildcardInsideAWildcardBoundNamesItsTypeParameter() {
    assertMessages(
        Map.of(
            "WRITTEN",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<? extends List<?>>
                                            ^
                target: List<? extends List<? extends Object>>
                                                      ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "CAPTURED",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<capture of ? extends List<?>>
                                                       ^
                target: List<? extends List<? extends Object>>
                                                      ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "CAPTURED_ONE_LEVEL_DOWN",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<List<capture of ? extends List<?>>>
                                                            ^
                target: List<? extends List<? extends List<? extends Object>>>
                                                                     ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """),
        """
        static void take(List<? extends List<? extends Object>> l) {}
        static void takeNested(List<? extends List<? extends List<? extends Object>>> l) {}
        static <T extends @Nullable Object> List<T> same(List<T> l) {
          throw new RuntimeException();
        }
        static <T extends @Nullable Object> List<T> wrap(T t) {
          throw new RuntimeException();
        }
        void written(List<? extends List<?>> l) {
          // BUG: Diagnostic matches: WRITTEN
          take(l);
        }
        void captured(List<? extends List<?>> l) {
          // BUG: Diagnostic matches: CAPTURED
          take(same(l));
        }
        void capturedOneLevelDown(List<? extends List<?>> l) {
          // BUG: Diagnostic matches: CAPTURED_ONE_LEVEL_DOWN
          takeNested(wrap(same(l)));
        }
        """);
  }

  @Test
  public void aWildcardInsideAnArrayInsideAWildcardBoundNamesItsTypeParameter() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> component type -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<? extends List<?> []>
                                        ^
            target: List<? extends List<? extends Object> []>
                                                  ^^^^^^
            note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static void take(List<? extends List<? extends Object>[]> l) {}
        void test(List<? extends List<?>[]> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }

  // SubBox and SubSubBox bound T by a non-null Object, while the check compares the @Nullable
  // bound of Box and reports a false positive (#2206). CAPTURED_IN_A_SUBCLASS and
  // CAPTURED_TWO_SUBCLASSES_DOWN get no note, since it would attribute the bound the check compared
  // to a T that declares another.
  @Test
  public void aCapturedWildcardNamesTheTypeParameterOnlyWhereItInstantiatesIt() {
    assertMessages(
        Map.of(
            "CAPTURED_FROM_AN_UNANNOTATED_CLASS",
            """
            incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Legacy<capture of ?>
                               ^^^^^^^^^^^^
                target: Legacy<? extends Object>
                                         ^^^^^^
                note: capture of ? is the captured type argument for T of Legacy, whose upper bound is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
            """,
            "CAPTURED_IN_A_SUBCLASS",
            """
            incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: SubBox<capture of ?>
                               ^^^^^^^^^^^^
                target: Box<? extends Object>
                                      ^^^^^^
            """,
            "CAPTURED_TWO_SUBCLASSES_DOWN",
            """
            incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: SubSubBox<capture of ?>
                                  ^^^^^^^^^^^^
                target: Box<? extends Object>
                                      ^^^^^^
            """,
            "CAPTURED_WHERE_WRITTEN",
            """
            incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Box<capture of ?>
                            ^^^^^^^^^^^^
                target: Box<? extends Object>
                                      ^^^^^^
                note: capture of ? is the captured type argument for T of Box, whose upper bound is @Nullable Object (JLS 5.1.10)
            """,
            "SUBSTITUTED_INTO_ANOTHER_CLASS",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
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
                   note: capture of ? is a captured wildcard whose upper bound is @Nullable Object (JLS 5.1.10)
             \s
                2. path: type argument for V of Map -> upper bound of wildcard
                   source: @Nullable Object
                   target: Object
                   note: capture of ? is a captured wildcard whose upper bound is @Nullable Object (JLS 5.1.10)
            """,
            "SUBSTITUTED_WITH_A_BOUND_ON_ANOTHER_CAPTURE",
            """
            incompatible nullability in type argument for V of Map -> upper bound of wildcard: source has @Nullable List<capture of ?> where target requires List<?>
                source: Map<capture of ?, capture of ?>
                                          ^^^^^^^^^^^^
                target: Map<?, ? extends List<?>>
                                         ^^^^^^^
            """,
            "SUBSTITUTED_WITH_A_BOUND_ON_A_METHOD_TYPE_VARIABLE",
            """
            incompatible nullability in type argument for V of Map -> upper bound of wildcard: source has @Nullable List<U> where target requires List<?>
                source: Map<U, capture of ?>
                               ^^^^^^^^^^^^
                target: Map<?, ? extends List<?>>
                                         ^^^^^^^
                note: capture of ? is a captured wildcard whose upper bound is @Nullable List<U> (JLS 5.1.10)
            """,
            "SUBSTITUTED_WITH_A_BOUND_ON_A_TYPE_VARIABLE_OF_A_CLASS_NOT_PRINTED",
            """
            incompatible nullability in type argument for V of Map -> upper bound of wildcard: source has @Nullable List<V> where target requires List<?>
                source: Map<V, capture of ?>
                               ^^^^^^^^^^^^
                target: Map<?, ? extends List<?>>
                                         ^^^^^^^
                note: capture of ? is a captured wildcard whose upper bound is @Nullable List<V> (JLS 5.1.10)
            """,
            "EARLIER_VIEW",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            """,
            "SUBSTITUTED_AFTER_AN_EARLIER_VIEW",
            """
            incompatible nullability in type argument for K of Map -> upper bound of wildcard and 1 other differing position: source has @Nullable Object where target requires Object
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
                   note: capture of ? is a captured wildcard whose upper bound is @Nullable Object (JLS 5.1.10)
             \s
                2. path: type argument for V of Map -> upper bound of wildcard
                   source: @Nullable Object
                   target: Object
                   note: capture of ? is a captured wildcard whose upper bound is @Nullable Object (JLS 5.1.10)
            """),
        """
        static class Box<T extends @Nullable Object> {}
        static void takeBox(Box<? extends Object> b) {}
        static Box<?> make() {
          throw new RuntimeException();
        }
        @NullUnmarked
        static class Legacy<T> {}
        @NullUnmarked
        static Legacy<?> makeLegacy() {
          throw new RuntimeException();
        }
        static void takeLegacy(Legacy<? extends Object> l) {}
        void capturedFromAnUnannotatedClass() {
          // BUG: Diagnostic matches: CAPTURED_FROM_AN_UNANNOTATED_CLASS
          takeLegacy(makeLegacy());
        }
        static class SubBox<T> extends Box<T> {}
        static SubBox<?> makeSubBox() {
          throw new RuntimeException();
        }
        void capturedInASubclass() {
          // BUG: Diagnostic matches: CAPTURED_IN_A_SUBCLASS
          takeBox(makeSubBox());
        }
        static class SubSubBox<T> extends SubBox<T> {}
        static SubSubBox<?> makeSubSubBox() {
          throw new RuntimeException();
        }
        void capturedTwoSubclassesDown() {
          // BUG: Diagnostic matches: CAPTURED_TWO_SUBCLASSES_DOWN
          takeBox(makeSubSubBox());
        }
        void capturedWhereWritten() {
          // BUG: Diagnostic matches: CAPTURED_WHERE_WRITTEN
          takeBox(make());
        }
        static <T extends @Nullable Object> Map<T, T> duplicate(List<T> x) {
          throw new RuntimeException();
        }
        static void takeMap(Map<? extends Object, ? extends Object> m) {}
        void substitutedIntoAnotherClass(List<?> l) {
          // BUG: Diagnostic matches: SUBSTITUTED_INTO_ANOTHER_CLASS
          takeMap(duplicate(l));
        }
        static class Dep<A extends @Nullable Object, B extends @Nullable List<A>> {}
        static Dep<?, ?> makeDep() {
          throw new RuntimeException();
        }
        static <X extends @Nullable Object, Y extends @Nullable List<X>> Map<X, Y> toMap(Dep<X, Y> d) {
          throw new RuntimeException();
        }
        static void takeMapOfLists(Map<?, ? extends List<?>> m) {}
        void substitutedWithABoundOnAnotherCapture() {
          // BUG: Diagnostic matches: SUBSTITUTED_WITH_A_BOUND_ON_ANOTHER_CAPTURE
          takeMapOfLists(toMap(makeDep()));
        }
        <U> void substitutedWithABoundOnAMethodTypeVariable(Dep<U, ?> d) {
          // BUG: Diagnostic matches: SUBSTITUTED_WITH_A_BOUND_ON_A_METHOD_TYPE_VARIABLE
          takeMapOfLists(toMap(d));
        }
        static class Host<V> {
          void substitutedWithABoundOnATypeVariableOfAClassNotPrinted(Dep<V, ?> d) {
            // BUG: Diagnostic matches: SUBSTITUTED_WITH_A_BOUND_ON_A_TYPE_VARIABLE_OF_A_CLASS_NOT_PRINTED
            takeMapOfLists(toMap(d));
          }
        }
        static void takeCollection(Collection<? extends Object> c) {}
        void substitutedAfterAnEarlierView(List<?> l) {
          // BUG: Diagnostic matches: EARLIER_VIEW
          takeCollection(l);
          // BUG: Diagnostic matches: SUBSTITUTED_AFTER_AN_EARLIER_VIEW
          takeMap(duplicate(l));
        }
        """);
  }

  @Test
  public void aNoteSaysTheBoundIsNullableBecauseTheClassWhoseBoundTheCheckComparedIsUnannotated() {
    assertMessages(
        Map.ofEntries(
            Map.entry(
                "UNANNOTATED_SUBCLASS_OF_AN_ANNOTATED_CLASS",
                """
                incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: LegacySub<?>
                                      ^
                    target: Box<? extends Object>
                                          ^^^^^^
                    note: the unbounded wildcard ? in LegacySub<?> has the upper bound of type parameter T of LegacySub, which is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "CAPTURED_IN_AN_UNANNOTATED_SUBCLASS_OF_AN_ANNOTATED_CLASS",
                """
                incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: LegacySub<capture of ?>
                                      ^^^^^^^^^^^^
                    target: Box<? extends Object>
                                          ^^^^^^
                    note: capture of ? is the captured type argument for T of LegacySub, whose upper bound is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "UNANNOTATED_SUBCLASS_WITH_A_PARAMETERIZED_BOUND",
                """
                incompatible nullability in type argument for T of ListBox -> upper bound of wildcard: source has @Nullable List<String> where target requires List<String>
                    source: LegacyListSub<?>
                                          ^
                    target: ListBox<? extends List<String>>
                                              ^^^^^^^^^^^^
                    note: the unbounded wildcard ? in LegacyListSub<?> has the upper bound of type parameter T of LegacyListSub, which is @Nullable List<String> (JLS 5.1.10)
                """),
            Map.entry(
                "ANNOTATED_SUBCLASS_OF_AN_UNANNOTATED_CLASS",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: NullableSub<?>
                                        ^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the unbounded wildcard ? in NullableSub<?> has the upper bound of type parameter T of NullableSub, which is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "UNANNOTATED_SUBCLASS_OF_AN_UNANNOTATED_CLASS",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: LegacySubOfLegacy<?>
                                              ^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the unbounded wildcard ? in LegacySubOfLegacy<?> has the upper bound of type parameter T of LegacySubOfLegacy, which is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
                """),
            Map.entry(
                "UNANNOTATED_CLASS_WITH_AN_EXPLICITLY_NULLABLE_BOUND",
                """
                incompatible nullability in type argument for T of ExplicitLegacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: ExplicitLegacy<?>
                                           ^
                    target: ExplicitLegacy<? extends Object>
                                                     ^^^^^^
                    note: the unbounded wildcard ? in ExplicitLegacy<?> has the upper bound of type parameter T of ExplicitLegacy, which is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "UNANNOTATED_SUBCLASS_WITH_AN_EXPLICITLY_NULLABLE_BOUND",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: ExplicitLegacySub<?>
                                              ^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the unbounded wildcard ? in ExplicitLegacySub<?> has the upper bound of type parameter T of ExplicitLegacySub, which is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "UNANNOTATED_CLASS_WITH_AN_IMPLICITLY_NULLABLE_INNER_CLASS_BOUND",
                """
                incompatible nullability in type argument for T of InnerLegacy -> upper bound of wildcard: source has Outer.@Nullable Inner where target requires Outer.Inner
                    source: InnerLegacy<?>
                                        ^
                    target: InnerLegacy<? extends Outer.Inner>
                                                  ^^^^^^^^^^^
                    note: the unbounded wildcard ? in InnerLegacy<?> has the upper bound of type parameter T of InnerLegacy, which is Outer.@Nullable Inner (JLS 5.1.10); the bound is @Nullable because InnerLegacy is unannotated
                """),
            Map.entry(
                "UNANNOTATED_CLASS_WITH_A_BOUND_ON_A_NULLABLE_TYPE_ARGUMENT",
                """
                incompatible nullability in type argument for B of DepLegacy -> upper bound of wildcard: source has @Nullable String where target requires Object
                    source: DepLegacy<@Nullable String, capture of ?>
                                                        ^^^^^^^^^^^^
                    target: DepLegacy<?, ? extends Object>
                                                   ^^^^^^
                    note: capture of ? is the captured type argument for B of DepLegacy, whose upper bound is @Nullable String (JLS 5.1.10)
                """),
            Map.entry(
                "UNANNOTATED_CLASS_WITH_A_BOUND_IN_A_GENERIC_ENCLOSING_TYPE",
                """
                incompatible nullability in type argument for T of GenericInnerLegacy -> upper bound of wildcard: source has GenericOuter<String>.@Nullable Inner where target requires GenericOuter<String>.Inner
                    source: GenericInnerLegacy<?>
                                               ^
                    target: GenericInnerLegacy<? extends GenericOuter<String>.Inner>
                                                         ^^^^^^^^^^^^^^^^^^^^^^^^^^
                    note: the unbounded wildcard ? in GenericInnerLegacy<?> has the upper bound of type parameter T of GenericInnerLegacy, which is GenericOuter<String>.@Nullable Inner (JLS 5.1.10); the bound is @Nullable because GenericInnerLegacy is unannotated
                """),
            Map.entry(
                "UNANNOTATED_CLASS_WITH_A_NON_NULL_BOUND",
                """
                incompatible nullability in type argument for T of NonNullLegacy -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                    source: NonNullLegacy<?>
                                          ^
                    target: NonNullLegacy<? extends List<String>>
                                                         ^^^^^^
                    note: the unbounded wildcard ? in NonNullLegacy<?> has the upper bound of type parameter T of NonNullLegacy, which is List<@Nullable String> (JLS 5.1.10)
                """),
            Map.entry(
                "UNBOUNDED",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Legacy<?>
                                   ^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the unbounded wildcard ? in Legacy<?> has the upper bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
                """),
            Map.entry(
                "UNBOUNDED_IN_AN_ASSIGNMENT",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Legacy<?>
                                   ^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the unbounded wildcard ? in Legacy<?> has the upper bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
                """),
            Map.entry(
                "SUPER_BOUNDED",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Legacy<? super String>
                                   ^^^^^^^^^^^^^^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: the wildcard ? super String in Legacy<? super String> has no upper bound of its own; its upper bound is the bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
                """),
            Map.entry(
                "CAPTURED",
                """
                incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Legacy<capture of ?>
                                   ^^^^^^^^^^^^
                    target: Legacy<? extends Object>
                                             ^^^^^^
                    note: capture of ? is the captured type argument for T of Legacy, whose upper bound is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy is unannotated
                """),
            Map.entry(
                "UNANNOTATED_CLASS_DIFFERING_BELOW_ITS_IMPLICITLY_NULLABLE_BOUND",
                """
                incompatible nullability in type argument for T of NestedLegacy -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                    source: NestedLegacy<?>
                                         ^
                    target: NestedLegacy<? extends @Nullable List<String>>
                                                                  ^^^^^^
                    note: the unbounded wildcard ? in NestedLegacy<?> has the upper bound of type parameter T of NestedLegacy, which is @Nullable List<@Nullable String> (JLS 5.1.10)
                """),
            Map.entry(
                "CAPTURED_IN_AN_UNANNOTATED_CLASS_DIFFERING_BELOW_ITS_IMPLICITLY_NULLABLE_BOUND",
                """
                incompatible nullability in type argument for T of NestedLegacy -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                    source: NestedLegacy<capture of ?>
                                         ^^^^^^^^^^^^
                    target: NestedLegacy<? extends @Nullable List<String>>
                                                                  ^^^^^^
                    note: capture of ? is the captured type argument for T of NestedLegacy, whose upper bound is @Nullable List<@Nullable String> (JLS 5.1.10)
                """),
            Map.entry(
                "ANNOTATED",
                """
                incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Box<?>
                                ^
                    target: Box<? extends Object>
                                          ^^^^^^
                    note: the unbounded wildcard ? in Box<?> has the upper bound of type parameter T of Box, which is @Nullable Object (JLS 5.1.10)
                """)),
        """
        @NullUnmarked
        static class Legacy<T> {}
        @NullUnmarked
        static Legacy<?> makeLegacy() {
          throw new RuntimeException();
        }
        static void takeLegacy(Legacy<? extends Object> l) {}
        void unbounded(Legacy<?> l) {
          // BUG: Diagnostic matches: UNBOUNDED
          takeLegacy(l);
        }
        void unboundedInAnAssignment(Legacy<?> l) {
          // BUG: Diagnostic matches: UNBOUNDED_IN_AN_ASSIGNMENT
          Legacy<? extends Object> x = l;
          x.hashCode();
        }
        void superBounded(Legacy<? super String> l) {
          // BUG: Diagnostic matches: SUPER_BOUNDED
          takeLegacy(l);
        }
        void captured() {
          // BUG: Diagnostic matches: CAPTURED
          takeLegacy(makeLegacy());
        }
        static class Box<T extends @Nullable Object> {}
        static void takeBox(Box<? extends Object> b) {}
        void annotated(Box<?> b) {
          // BUG: Diagnostic matches: ANNOTATED
          takeBox(b);
        }
        @NullUnmarked
        static class LegacySub<T> extends Box<T> {}
        void unannotatedSubclassOfAnAnnotatedClass(LegacySub<?> s) {
          // BUG: Diagnostic matches: UNANNOTATED_SUBCLASS_OF_AN_ANNOTATED_CLASS
          takeBox(s);
        }
        @NullUnmarked
        static LegacySub<?> makeLegacySub() {
          throw new RuntimeException();
        }
        void capturedInAnUnannotatedSubclassOfAnAnnotatedClass() {
          // BUG: Diagnostic matches: CAPTURED_IN_AN_UNANNOTATED_SUBCLASS_OF_AN_ANNOTATED_CLASS
          takeBox(makeLegacySub());
        }
        static class ListBox<T extends @Nullable List<String>> {}
        @NullUnmarked
        static class LegacyListSub<T extends List<String>> extends ListBox<T> {}
        static void takeListBox(ListBox<? extends List<String>> b) {}
        void unannotatedSubclassWithAParameterizedBound(LegacyListSub<?> s) {
          // BUG: Diagnostic matches: UNANNOTATED_SUBCLASS_WITH_A_PARAMETERIZED_BOUND
          takeListBox(s);
        }
        static class NullableSub<T extends @Nullable Object> extends Legacy<T> {}
        void annotatedSubclassOfAnUnannotatedClass(NullableSub<?> s) {
          // BUG: Diagnostic matches: ANNOTATED_SUBCLASS_OF_AN_UNANNOTATED_CLASS
          takeLegacy(s);
        }
        @NullUnmarked
        static class LegacySubOfLegacy<T> extends Legacy<T> {}
        @NullUnmarked
        static class NonNullLegacy<T extends @NonNull List<@Nullable String>> {}
        static void takeNonNullLegacy(NonNullLegacy<? extends List<String>> l) {}
        @NullUnmarked
        static class ExplicitLegacy<T extends @Nullable Object> {}
        static void takeExplicitLegacy(ExplicitLegacy<? extends Object> l) {}
        void unannotatedClassWithAnExplicitlyNullableBound(ExplicitLegacy<?> l) {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_WITH_AN_EXPLICITLY_NULLABLE_BOUND
          takeExplicitLegacy(l);
        }
        @NullUnmarked
        static class ExplicitLegacySub<T extends @Nullable Object> extends Legacy<T> {}
        void unannotatedSubclassWithAnExplicitlyNullableBound(ExplicitLegacySub<?> s) {
          // BUG: Diagnostic matches: UNANNOTATED_SUBCLASS_WITH_AN_EXPLICITLY_NULLABLE_BOUND
          takeLegacy(s);
        }
        static class Outer {
          class Inner {}
        }
        @NullUnmarked
        static class InnerLegacy<T extends Outer.Inner> {}
        static void takeInnerLegacy(InnerLegacy<? extends Outer.Inner> l) {}
        void unannotatedClassWithAnImplicitlyNullableInnerClassBound(InnerLegacy<?> l) {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_WITH_AN_IMPLICITLY_NULLABLE_INNER_CLASS_BOUND
          takeInnerLegacy(l);
        }
        @NullUnmarked
        static class DepLegacy<A, B extends A> {}
        static DepLegacy<@Nullable String, ?> makeDepLegacy() {
          throw new RuntimeException();
        }
        static void takeDepLegacy(DepLegacy<?, ? extends Object> d) {}
        void unannotatedClassWithABoundOnANullableTypeArgument() {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_WITH_A_BOUND_ON_A_NULLABLE_TYPE_ARGUMENT
          takeDepLegacy(makeDepLegacy());
        }
        static class GenericOuter<X> {
          class Inner {}
        }
        @NullUnmarked
        static class GenericInnerLegacy<T extends GenericOuter<String>.Inner> {}
        static void takeGenericInnerLegacy(
            GenericInnerLegacy<? extends GenericOuter<String>.Inner> l) {}
        void unannotatedClassWithABoundInAGenericEnclosingType(GenericInnerLegacy<?> l) {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_WITH_A_BOUND_IN_A_GENERIC_ENCLOSING_TYPE
          takeGenericInnerLegacy(l);
        }
        void unannotatedClassWithANonNullBound(NonNullLegacy<?> l) {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_WITH_A_NON_NULL_BOUND
          takeNonNullLegacy(l);
        }
        void unannotatedSubclassOfAnUnannotatedClass(LegacySubOfLegacy<?> s) {
          // BUG: Diagnostic matches: UNANNOTATED_SUBCLASS_OF_AN_UNANNOTATED_CLASS
          takeLegacy(s);
        }
        @NullUnmarked
        static class NestedLegacy<T extends List<@Nullable String>> {}
        @NullUnmarked
        static NestedLegacy<?> makeNestedLegacy() {
          throw new RuntimeException();
        }
        static void takeNestedLegacy(NestedLegacy<? extends @Nullable List<String>> l) {}
        void unannotatedClassDifferingBelowItsImplicitlyNullableBound(NestedLegacy<?> l) {
          // BUG: Diagnostic matches: UNANNOTATED_CLASS_DIFFERING_BELOW_ITS_IMPLICITLY_NULLABLE_BOUND
          takeNestedLegacy(l);
        }
        void capturedInAnUnannotatedClassDifferingBelowItsImplicitlyNullableBound() {
          // BUG: Diagnostic matches: CAPTURED_IN_AN_UNANNOTATED_CLASS_DIFFERING_BELOW_ITS_IMPLICITLY_NULLABLE_BOUND
          takeNestedLegacy(makeNestedLegacy());
        }
        """);
  }

  @Test
  public void aCapturedWildcardsBoundNamesTypeParametersRatherThanCaptures() {
    assertMessages(
        Map.of(
            "SELF",
            """
            incompatible nullability in type argument for T of Self -> upper bound of wildcard: source has @Nullable Comparable<capture of ?> where target requires Comparable<?>
                source: Self<capture of ?>
                             ^^^^^^^^^^^^
                target: Self<? extends Comparable<?>>
                                       ^^^^^^^^^^^^^
                note: capture of ? is the captured type argument for T of Self, whose upper bound is @Nullable Comparable<T> (JLS 5.1.10)
            """,
            "SUBCLASS_DECLARING_THE_SAME_BOUND",
            """
            incompatible nullability in type argument for T of Self -> upper bound of wildcard: source has @Nullable Comparable<capture of ?> where target requires Comparable<?>
                source: SubSelf<capture of ?>
                                ^^^^^^^^^^^^
                target: Self<? extends Comparable<?>>
                                       ^^^^^^^^^^^^^
                note: capture of ? is the captured type argument for U of SubSelf, whose upper bound is @Nullable Comparable<U> (JLS 5.1.10)
            """,
            "SUBCLASS_DECLARING_ANOTHER_BOUND",
            """
            incompatible nullability in type argument for T of Self -> upper bound of wildcard: source has @Nullable Comparable<capture of ?> where target requires Comparable<?>
                source: NonNullSubSelf<capture of ?>
                                       ^^^^^^^^^^^^
                target: Self<? extends Comparable<?>>
                                       ^^^^^^^^^^^^^
            """,
            "BELOW_ROOT_NAMES_NO_HOLDER",
            """
            incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for B of Base -> upper bound of wildcard -> type argument for T of Self -> upper bound of wildcard: source has @Nullable Comparable<capture of ?> where target requires Comparable<?>
                source: List<SelfSub>
                target: List<? extends Base<? extends Self<? extends Comparable<?>>>>
                                                                     ^^^^^^^^^^^^^
            """,
            "INNER",
            """
            incompatible nullability in type argument for I of Inner -> upper bound of wildcard: source has @Nullable List<O> where target requires List<?>
                source: Outer<capture of ?>.Inner<capture of ?>
                                                  ^^^^^^^^^^^^
                target: Outer<?>.Inner<? extends List<?>>
                                                 ^^^^^^^
                note: capture of ? is the captured type argument for I of Inner, whose upper bound is @Nullable List<O> (JLS 5.1.10)
            """,
            "INNER_SUBCLASS",
            """
            incompatible nullability in type argument for I of Inner -> upper bound of wildcard: source has @Nullable List<O> where target requires List<?>
                source: Outer<capture of ?>.NonNullInner<capture of ?>
                                                         ^^^^^^^^^^^^
                target: Outer<?>.Inner<? extends List<?>>
                                                 ^^^^^^^
            """,
            "WILDCARD_IN_BOUND",
            """
            incompatible nullability in type argument for B of Dep -> upper bound of wildcard: source has @Nullable List<? extends capture of ?> where target requires List<?>
                source: Dep<capture of ?, capture of ?>
                                          ^^^^^^^^^^^^
                target: Dep<?, ? extends List<?>>
                                         ^^^^^^^
                note: capture of ? is the captured type argument for B of Dep, whose upper bound is @Nullable List<? extends A> (JLS 5.1.10)
            """,
            "ARRAY_IN_BOUND",
            """
            incompatible nullability in type argument for B of ArrayDep -> upper bound of wildcard: source has @Nullable List<capture of ? []> where target requires List<?>
                source: ArrayDep<capture of ?, capture of ?>
                                               ^^^^^^^^^^^^
                target: ArrayDep<?, ? extends List<?>>
                                              ^^^^^^^
                note: capture of ? is the captured type argument for B of ArrayDep, whose upper bound is @Nullable List<A []> (JLS 5.1.10)
            """,
            "CAPTURE_OF_ANOTHER_TYPE_IN_BOUND",
            """
            incompatible nullability in type argument for B of Dep -> upper bound of wildcard: source has @Nullable List<? extends List<capture of ?>> where target requires List<?>
                source: Dep<List<capture of ?>, capture of ?>
                                                ^^^^^^^^^^^^
                target: Dep<?, ? extends List<?>>
                                         ^^^^^^^
            """),
        """
        static class Self<T extends @Nullable Comparable<T>> {}
        static Self<?> makeSelf() {
          throw new RuntimeException();
        }
        static void takeSelf(Self<? extends Comparable<?>> s) {}
        void self() {
          // BUG: Diagnostic matches: SELF
          takeSelf(makeSelf());
        }
        static class SubSelf<U extends @Nullable Comparable<U>> extends Self<U> {}
        static SubSelf<?> makeSubSelf() {
          throw new RuntimeException();
        }
        void subclassDeclaringTheSameBound() {
          // BUG: Diagnostic matches: SUBCLASS_DECLARING_THE_SAME_BOUND
          takeSelf(makeSubSelf());
        }
        static class NonNullSubSelf<U extends Comparable<U>> extends Self<U> {}
        static NonNullSubSelf<?> makeNonNullSubSelf() {
          throw new RuntimeException();
        }
        void subclassDeclaringAnotherBound() {
          // BUG: Diagnostic matches: SUBCLASS_DECLARING_ANOTHER_BOUND
          takeSelf(makeNonNullSubSelf());
        }
        static class Base<B> {}
        static class SelfSub extends Base<Self<?>> {}
        static void takeList(List<? extends Base<? extends Self<? extends Comparable<?>>>> l) {}
        void belowRootNamesNoHolder(List<SelfSub> l) {
          // BUG: Diagnostic matches: BELOW_ROOT_NAMES_NO_HOLDER
          takeList(l);
        }
        static class Outer<O extends @Nullable Object> {
          class Inner<I extends @Nullable List<O>> {}
          class NonNullInner<J extends List<O>> extends Inner<J> {}
        }
        static Outer<?>.NonNullInner<?> makeNonNullInner() {
          throw new RuntimeException();
        }
        static Outer<?>.Inner<?> makeInner() {
          throw new RuntimeException();
        }
        static void takeInner(Outer<?>.Inner<? extends List<?>> i) {}
        void inner() {
          // BUG: Diagnostic matches: INNER
          takeInner(makeInner());
        }
        void innerSubclass() {
          // BUG: Diagnostic matches: INNER_SUBCLASS
          takeInner(makeNonNullInner());
        }
        static class Dep<A extends @Nullable Object, B extends @Nullable List<? extends A>> {}
        static Dep<?, ?> makeDep() {
          throw new RuntimeException();
        }
        static void takeDep(Dep<?, ? extends List<?>> d) {}
        void wildcardInBound() {
          // BUG: Diagnostic matches: WILDCARD_IN_BOUND
          takeDep(makeDep());
        }
        static class ArrayDep<A extends @Nullable Object, B extends @Nullable List<A[]>> {}
        static ArrayDep<?, ?> makeArrayDep() {
          throw new RuntimeException();
        }
        static void takeArrayDep(ArrayDep<?, ? extends List<?>> d) {}
        void arrayInBound() {
          // BUG: Diagnostic matches: ARRAY_IN_BOUND
          takeArrayDep(makeArrayDep());
        }
        static <T extends @Nullable Object> Dep<T, ?> depOf(T t) {
          throw new RuntimeException();
        }
        static List<?> makeList() {
          throw new RuntimeException();
        }
        void captureOfAnotherTypeInBound() {
          // BUG: Diagnostic matches: CAPTURE_OF_ANOTHER_TYPE_IN_BOUND
          takeDep(depOf(makeList()));
        }
        """);
  }

  @Test
  public void
      aCapturedWildcardGetsNoNoteWhereItsBoundWouldPrintACaptureInsideAnArrayOrAnEnclosingType() {
    assertMessages(
        Map.of(
            "TYPE_PARAMETER_IN_AN_ARRAY",
            """
            incompatible nullability in type argument for B of ArrayDep -> upper bound of wildcard: source has @Nullable List<capture of ? []> where target requires List<?>
                source: ArrayDep<capture of ?, capture of ?>
                                               ^^^^^^^^^^^^
                target: ArrayDep<?, ? extends List<?>>
                                              ^^^^^^^
                note: capture of ? is the captured type argument for B of ArrayDep, whose upper bound is @Nullable List<A []> (JLS 5.1.10)
            """,
            "CAPTURE_IN_AN_ARRAY",
            """
            incompatible nullability in type argument for B of ArrayDep -> upper bound of wildcard: source has @Nullable List<List<capture of ?> []> where target requires List<?>
                source: ArrayDep<List<capture of ?>, capture of ?>
                                                     ^^^^^^^^^^^^
                target: ArrayDep<?, ? extends List<?>>
                                              ^^^^^^^
            """,
            "CAPTURE_IN_A_TWO_DIMENSIONAL_ARRAY",
            """
            incompatible nullability in type argument for B of Array2Dep -> upper bound of wildcard: source has @Nullable List<List<capture of ?> [] []> where target requires List<?>
                source: Array2Dep<List<capture of ?>, capture of ?>
                                                      ^^^^^^^^^^^^
                target: Array2Dep<?, ? extends List<?>>
                                               ^^^^^^^
            """,
            "CAPTURE_IN_AN_ENCLOSING_TYPE",
            """
            incompatible nullability in type argument for B of Dep2 -> upper bound of wildcard: source has Outer2<List<capture of ?>>.@Nullable In where target requires Outer2<?>.In
                source: Dep2<List<capture of ?>, capture of ?>
                                                 ^^^^^^^^^^^^
                target: Dep2<?, ? extends Outer2<?>.In>
                                          ^^^^^^^^^^^^
            """),
        """
        static class ArrayDep<A extends @Nullable Object, B extends @Nullable List<A[]>> {}
        static ArrayDep<?, ?> makeArrayDep() {
          throw new RuntimeException();
        }
        static void takeArrayDep(ArrayDep<?, ? extends List<?>> d) {}
        void typeParameterInAnArray() {
          // BUG: Diagnostic matches: TYPE_PARAMETER_IN_AN_ARRAY
          takeArrayDep(makeArrayDep());
        }
        static List<?> makeList() {
          throw new RuntimeException();
        }
        static <T extends @Nullable Object> ArrayDep<T, ?> arrayDepOf(T t) {
          throw new RuntimeException();
        }
        void captureInAnArrayInBound() {
          // BUG: Diagnostic matches: CAPTURE_IN_AN_ARRAY
          takeArrayDep(arrayDepOf(makeList()));
        }
        static class Array2Dep<A extends @Nullable Object, B extends @Nullable List<A[][]>> {}
        static <T extends @Nullable Object> Array2Dep<T, ?> array2DepOf(T t) {
          throw new RuntimeException();
        }
        static void takeArray2Dep(Array2Dep<?, ? extends List<?>> d) {}
        void captureInATwoDimensionalArrayInBound() {
          // BUG: Diagnostic matches: CAPTURE_IN_A_TWO_DIMENSIONAL_ARRAY
          takeArray2Dep(array2DepOf(makeList()));
        }
        static class Outer2<Q extends @Nullable Object> {
          class In {}
        }
        static class Dep2<A extends @Nullable Object, B extends Outer2<A>.@Nullable In> {}
        static <T extends @Nullable Object> Dep2<T, ?> dep2Of(T t) {
          throw new RuntimeException();
        }
        static void takeDep2(Dep2<?, ? extends Outer2<?>.In> d) {}
        void captureInAnEnclosingTypeInBound() {
          // BUG: Diagnostic matches: CAPTURE_IN_AN_ENCLOSING_TYPE
          takeDep2(dep2Of(makeList()));
        }
        """);
  }

  // The check views SubL<?> as Base and compares the @Nullable bound of U, so it reports a false
  // positive (#2206). There is a note naming the holder's own type parameter only where its bound
  // matches the compared bound's types and nullness after substituting type arguments.
  // A subtype of the compared bound with the same nullness, such as @Nullable List<String> for
  // @Nullable Object, gets no note, so TopSub, whose bound TopNested hides the @Nullable type
  // argument of Enclosing, gets none either (#2224).
  @Test
  public void aHolderNoteIsPrintedOnlyWhereItsBoundHasTheNullnessTheCheckCompared() {
    assertMessages(
        Map.ofEntries(
            Map.entry(
                "SUBCLASS_BOUND_IS_NON_NULL",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires List<String>
                    source: SubL<?>
                                 ^
                    target: Base<? extends List<String>>
                                           ^^^^^^^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_INSIDE_A_LIST",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: SubW<?>
                                 ^
                    target: Base<? extends List<? extends Object>>
                                                          ^^^^^^
                """),
            Map.entry(
                "BOUND_HOLDS_A_WILDCARD",
                """
                incompatible nullability in type argument for T of Wild -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Wild<?>
                                 ^
                    target: Wild<? extends List<? extends Object>>
                                                          ^^^^^^
                    note: the unbounded wildcard ? in Wild<?> has the upper bound of type parameter T of Wild, which is List<?> (JLS 5.1.10)
                """),
            Map.entry(
                "BOUND_HOLDS_AN_ARRAY",
                """
                incompatible nullability in type argument for T of Arr -> upper bound of wildcard -> type argument for E of List -> component type -> type argument for E of List: source has @Nullable String where target requires String
                    source: Arr<?>
                                ^
                    target: Arr<? extends List<List<String> []>>
                                                    ^^^^^^
                    note: the unbounded wildcard ? in Arr<?> has the upper bound of type parameter T of Arr, which is List<List<@Nullable String> []> (JLS 5.1.10)
                """),
            Map.entry(
                "BOUND_HOLDS_A_LOWER_BOUND",
                """
                incompatible nullability in type argument for T of Low -> upper bound of wildcard -> type argument for E of List -> lower bound of wildcard: source has String where target requires a supertype of @Nullable String
                    source: Low<?>
                                ^
                    target: Low<? extends List<? super @Nullable String>>
                                                       ^^^^^^^^^^^^^^^^
                    note: the unbounded wildcard ? in Low<?> has the upper bound of type parameter T of Low, which is List<? super String> (JLS 5.1.10)
                    reason: the target's ? super bound allows @Nullable String as input here. The source only guarantees it can accept String.
                """),
            Map.entry(
                "BOUND_HOLDS_AN_INNER_CLASS",
                """
                incompatible nullability in type argument for T of In -> upper bound of wildcard -> enclosing type -> type argument for E of Outer: source has @Nullable String where target requires String
                    source: In<?>
                               ^
                    target: In<? extends Test.Outer<String>.Inner>
                                                    ^^^^^^
                    note: the unbounded wildcard ? in In<?> has the upper bound of type parameter T of In, which is Test.Outer<@Nullable String>.Inner (JLS 5.1.10)
                """),
            Map.entry(
                "BOUND_IS_A_SUBCLASS_OF_THE_COMPARED_CLASS",
                """
                incompatible nullability in type argument for U of Coll -> upper bound of wildcard -> type argument for V of Map: source has @Nullable String where target requires String
                    source: SubColl<?>
                                    ^
                    target: Coll<? extends Map<String, String>>
                                                       ^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_STATES_A_TYPE_ARGUMENT",
                """
                incompatible nullability in type argument for U of Wide -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Narrow<?>
                                   ^
                    target: Wide<? extends List<? extends Object>>
                                                          ^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_IS_A_SUBTYPE_WITH_THE_SAME_NULLNESS",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: NullableListSub<?>
                                            ^
                    target: Base<? extends Object>
                                           ^^^^^^
                """),
            Map.entry(
                "SUBCLASS_TWO_LEVELS_DOWN_BOUND_IS_A_SUBTYPE_WITH_THE_SAME_NULLNESS",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: NullableListSubSub<?>
                                               ^
                    target: Base<? extends Object>
                                           ^^^^^^
                """),
            Map.entry(
                "SUPER_BOUNDED_IN_A_SUBCLASS_WHOSE_BOUND_IS_A_SUBTYPE",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: NullableListSub<? super ArrayList<String>>
                                            ^^^^^^^^^^^^^^^^^^^^^^^^^
                    target: Base<? extends Object>
                                           ^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_IS_A_SUBCLASS_OF_AN_INNER_CLASS_BOUND",
                """
                incompatible nullability in type argument for T of InnerBase -> upper bound of wildcard: source has InnerOuter.@Nullable Inner where target requires InnerOuter.Inner
                    source: InnerSub<?>
                                     ^
                    target: InnerBase<? extends InnerOuter.Inner>
                                                ^^^^^^^^^^^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_DIFFERS_IN_A_NESTED_ANNOTATION",
                """
                incompatible nullability in type argument for M of MapBase -> upper bound of wildcard: source has @Nullable Map<@Nullable String, String> where target requires Object
                    source: MapSub<?>
                                   ^
                    target: MapBase<? extends Object>
                                              ^^^^^^
                """),
            Map.entry(
                "SUBCLASS_BOUND_IS_NULLABLE",
                """
                incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
                    source: Sub<?>
                                ^
                    target: Base<? extends Object>
                                           ^^^^^^
                    note: the unbounded wildcard ? in Sub<?> has the upper bound of type parameter T of Sub, which is @Nullable Object (JLS 5.1.10)
                """),
            Map.entry(
                "SUBCLASS_BOUND_IS_A_SUBCLASS_OF_THE_COMPARED_BOUND",
                """
                incompatible nullability in type argument for T of Holder -> upper bound of wildcard -> enclosing type -> type argument for X of Enclosing: source has @Nullable String where target requires String
                    source: TopSub<?>
                                   ^
                    target: Holder<? extends Enclosing<String>.Nested<String>>
                                                       ^^^^^^
                """)),
        """
        static class Base<U extends @Nullable Object> {}
        static class SubL<T extends List<String>> extends Base<T> {}
        static class SubW<T> extends Base<List<T>> {}
        static class Sub<T extends @Nullable Object> extends Base<T> {}
        static void takeList(Base<? extends List<String>> b) {}
        static void takeListOfNonNull(Base<? extends List<? extends Object>> b) {}
        static void takeNonNull(Base<? extends Object> b) {}
        void subclassBoundIsNonNull(SubL<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_IS_NON_NULL
          takeList(s);
        }
        void subclassBoundInsideAList(SubW<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_INSIDE_A_LIST
          takeListOfNonNull(s);
        }
        static class Wild<T extends List<?>> {}
        void boundHoldsAWildcard(Wild<?> w, Wild<? extends List<? extends Object>> t) {
          // BUG: Diagnostic matches: BOUND_HOLDS_A_WILDCARD
          t = w;
        }
        static class Arr<T extends List<List<@Nullable String>[]>> {}
        void boundHoldsAnArray(Arr<?> a, Arr<? extends List<List<String>[]>> t) {
          // BUG: Diagnostic matches: BOUND_HOLDS_AN_ARRAY
          t = a;
        }
        static class Low<T extends List<? super String>> {}
        void boundHoldsALowerBound(Low<?> l, Low<? extends List<? super @Nullable String>> t) {
          // BUG: Diagnostic matches: BOUND_HOLDS_A_LOWER_BOUND
          t = l;
        }
        class Outer<E extends @Nullable Object> {
          class Inner {}
        }
        static class In<T extends Test.Outer<@Nullable String>.Inner> {}
        void boundHoldsAnInnerClass(In<?> i, In<? extends Test.Outer<String>.Inner> t) {
          // BUG: Diagnostic matches: BOUND_HOLDS_AN_INNER_CLASS
          t = i;
        }
        static class Reversed<B extends @Nullable Object, A extends @Nullable Object>
            extends HashMap<A, B> {}
        static class Coll<U extends Map<String, @Nullable String>> {}
        static class SubColl<T extends Reversed<@Nullable String, String>> extends Coll<T> {}
        static void takeCollection(Coll<? extends Map<String, String>> c) {}
        void boundIsASubclassOfTheComparedClass(SubColl<?> s) {
          // BUG: Diagnostic matches: BOUND_IS_A_SUBCLASS_OF_THE_COMPARED_CLASS
          takeCollection(s);
        }
        static class Wide<U extends List<? extends @Nullable Object>> {}
        static class Narrow<T extends List<String>> extends Wide<T> {}
        static void takeWide(Wide<? extends List<? extends Object>> w) {}
        void subclassBoundStatesATypeArgument(Narrow<?> n) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_STATES_A_TYPE_ARGUMENT
          takeWide(n);
        }
        void subclassBoundIsNullable(Sub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_IS_NULLABLE
          takeNonNull(s);
        }
        static class NullableListSub<T extends @Nullable List<String>> extends Base<T> {}
        static class NullableListSubSub<T extends @Nullable List<String>> extends NullableListSub<T> {}
        void subclassBoundIsASubtypeWithTheSameNullness(NullableListSub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_IS_A_SUBTYPE_WITH_THE_SAME_NULLNESS
          takeNonNull(s);
        }
        void subclassTwoLevelsDownBoundIsASubtypeWithTheSameNullness(NullableListSubSub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_TWO_LEVELS_DOWN_BOUND_IS_A_SUBTYPE_WITH_THE_SAME_NULLNESS
          takeNonNull(s);
        }
        void superBoundedInASubclassWhoseBoundIsASubtype(NullableListSub<? super ArrayList<String>> s) {
          // BUG: Diagnostic matches: SUPER_BOUNDED_IN_A_SUBCLASS_WHOSE_BOUND_IS_A_SUBTYPE
          takeNonNull(s);
        }
        static class InnerOuter {
          class Inner {}
        }
        static class SubInnerOfOuter extends InnerOuter.Inner {
          SubInnerOfOuter(InnerOuter o) {
            o.super();
          }
        }
        static class InnerBase<T extends InnerOuter.@Nullable Inner> {}
        static class InnerSub<T extends @Nullable SubInnerOfOuter> extends InnerBase<T> {}
        static void takeInnerBase(InnerBase<? extends InnerOuter.Inner> b) {}
        void subclassBoundIsASubclassOfAnInnerClassBound(InnerSub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_IS_A_SUBCLASS_OF_AN_INNER_CLASS_BOUND
          takeInnerBase(s);
        }
        static class MapBase<M extends @Nullable Map<@Nullable String, String>> {}
        static class MapSub<M extends @Nullable Map<String, String>> extends MapBase<M> {}
        static void takeMapBase(MapBase<? extends Object> b) {}
        void subclassBoundDiffersInANestedAnnotation(MapSub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_DIFFERS_IN_A_NESTED_ANNOTATION
          takeMapBase(s);
        }
        static class Enclosing<X extends @Nullable Object> {
          class Nested<Y> {}
        }
        static class TopNested extends Enclosing<@Nullable String>.Nested<String> {
          TopNested(Enclosing<@Nullable String> e) {
            e.super();
          }
        }
        static class Holder<T extends Enclosing<@Nullable String>.Nested<String>> {}
        static class TopSub<U extends TopNested> extends Holder<U> {}
        void subclassBoundHasNoEnclosingType(TopSub<?> s) {
          // BUG: Diagnostic matches: SUBCLASS_BOUND_IS_A_SUBCLASS_OF_THE_COMPARED_BOUND
          Holder<? extends Enclosing<String>.Nested<String>> h = s;
        }
        """);
  }

  @Test
  public void aBoundSubstitutesOnlyTheTypeArgumentsThatAreNotWildcards() {
    assertMessages(
        Map.of(
            "DEPENDS_ON_A_WILDCARD",
            """
            incompatible nullability in type argument for B of Dep -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Dep<?, ?>
                               ^
                target: Dep<?, ? extends List<? extends Object>>
                                                        ^^^^^^
                note: the unbounded wildcard ? in Dep<..., ?> has the upper bound of type parameter B of Dep, which is List<A> (JLS 5.1.10)
            """,
            "DEPENDS_ON_ITSELF",
            """
            incompatible nullability in type argument for T of Self -> upper bound of wildcard: source has @Nullable Comparable<capture of ?> where target requires Comparable<?>
                source: Self<?>
                             ^
                target: Self<? extends Comparable<?>>
                                       ^^^^^^^^^^^^^
                note: the unbounded wildcard ? in Self<?> has the upper bound of type parameter T of Self, which is @Nullable Comparable<T> (JLS 5.1.10)
            """,
            "DEPENDS_ON_A_WILDCARD_AND_A_STATED_ARGUMENT",
            """
            incompatible nullability in type argument for B of Tri -> upper bound of wildcard -> type argument for K of Map -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Tri<?, String, ?>
                                       ^
                target: Tri<?, String, ? extends Map<? extends Object, String>>
                                                               ^^^^^^
                note: the unbounded wildcard ? in Tri<..., String, ?> has the upper bound of type parameter B of Tri, which is Map<A, String> (JLS 5.1.10)
            """,
            "DEPENDS_ON_A_STATED_ARGUMENT",
            """
            incompatible nullability in type argument for B of Dep -> upper bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: Dep<@Nullable String, ?>
                                              ^
                target: Dep<@Nullable String, ? extends List<String>>
                                                             ^^^^^^
                note: the unbounded wildcard ? in Dep<@Nullable String, ?> has the upper bound of type parameter B of Dep, which is List<@Nullable String> (JLS 5.1.10)
            """),
        """
        static class Dep<A extends @Nullable Object, B extends List<A>> {}
        static class Self<T extends @Nullable Comparable<T>> {}
        static class Tri<A extends @Nullable Object, C, B extends Map<A, C>> {}
        static void takeDep(Dep<?, ? extends List<? extends Object>> d) {}
        static void takeSelf(Self<? extends Comparable<?>> s) {}
        static void takeTri(Tri<?, String, ? extends Map<? extends Object, String>> t) {}
        static void takeStatedDep(Dep<@Nullable String, ? extends List<String>> d) {}
        void dependsOnAWildcard(Dep<?, ?> d) {
          // BUG: Diagnostic matches: DEPENDS_ON_A_WILDCARD
          takeDep(d);
        }
        void dependsOnItself(Self<?> s) {
          // BUG: Diagnostic matches: DEPENDS_ON_ITSELF
          takeSelf(s);
        }
        void dependsOnAWildcardAndAStatedArgument(Tri<?, String, ?> t) {
          // BUG: Diagnostic matches: DEPENDS_ON_A_WILDCARD_AND_A_STATED_ARGUMENT
          takeTri(t);
        }
        void dependsOnAStatedArgument(Dep<@Nullable String, ?> d) {
          // BUG: Diagnostic matches: DEPENDS_ON_A_STATED_ARGUMENT
          takeStatedDep(d);
        }
        """);
  }

  @Test
  public void aWildcardInAnEnclosingTypeArgumentGetsANote() {
    assertMessage(
        """
        incompatible nullability in enclosing type -> type argument for T of Outer -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: Outer<?>.Inner
                          ^
            target: Outer<? extends Object>.Inner
                                    ^^^^^^
            note: the unbounded wildcard ? in Outer<?> has the upper bound of type parameter T of Outer, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Outer<T extends @Nullable Object> {
          class Inner {}
        }
        static void take(Outer<? extends Object>.Inner inner) {}
        void test(Outer<?>.Inner inner) {
          // BUG: Diagnostic matches: MESSAGE
          take(inner);
        }
        """);
  }
}
