package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Map;
import org.junit.Test;

/**
 * A {@code note:} line says where the source takes a nullness its printed form does not show: the
 * upper bound an unbounded or lower-bounded wildcard takes from its type parameter, or the upper
 * bound of a captured wildcard. It prints the class the wildcard is a type argument of, with every
 * other type argument whose printed form contains {@code ?} or {@code <} written as {@code ...}. A
 * source that prints its own nullness gets no note.
 */
public class NoteTests extends MismatchMessageTestBase {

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
  // bound of Box and reports a false positive (#2206), so CAPTURED_IN_A_SUBCLASS and
  // CAPTURED_TWO_SUBCLASSES_DOWN get no note, as a note naming their own T would contradict the
  // first line.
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
                note: capture of ? is the captured type argument for T of Legacy, whose upper bound is @Nullable Object (JLS 5.1.10), and Legacy is unannotated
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
  public void aNoteSaysTheClassOfTheTypeParameterItNamesIsUnannotatedForEveryKindOfWildcard() {
    assertMessages(
        Map.of(
            "UNBOUNDED",
            """
            incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Legacy<?>
                               ^
                target: Legacy<? extends Object>
                                         ^^^^^^
                note: the unbounded wildcard ? in Legacy<?> has the upper bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10), and Legacy is unannotated
            """,
            "UNBOUNDED_IN_AN_ASSIGNMENT",
            """
            incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Legacy<?>
                               ^
                target: Legacy<? extends Object>
                                         ^^^^^^
                note: the unbounded wildcard ? in Legacy<?> has the upper bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10), and Legacy is unannotated
            """,
            "SUPER_BOUNDED",
            """
            incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Legacy<? super String>
                               ^^^^^^^^^^^^^^
                target: Legacy<? extends Object>
                                         ^^^^^^
                note: the wildcard ? super String in Legacy<? super String> has no upper bound of its own; its upper bound is the bound of type parameter T of Legacy, which is @Nullable Object (JLS 5.1.10), and Legacy is unannotated
            """,
            "CAPTURED",
            """
            incompatible nullability in type argument for T of Legacy -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Legacy<capture of ?>
                               ^^^^^^^^^^^^
                target: Legacy<? extends Object>
                                         ^^^^^^
                note: capture of ? is the captured type argument for T of Legacy, whose upper bound is @Nullable Object (JLS 5.1.10), and Legacy is unannotated
            """,
            "ANNOTATED",
            """
            incompatible nullability in type argument for T of Box -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Box<?>
                            ^
                target: Box<? extends Object>
                                      ^^^^^^
                note: the unbounded wildcard ? in Box<?> has the upper bound of type parameter T of Box, which is @Nullable Object (JLS 5.1.10)
            """),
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

  // The check views SubL<?> as Base, where U is @Nullable, and reports a false positive (#2206); a
  // note giving the bound T of SubL declares would contradict the first line.
  // NO_NOTE_BELOW_AN_ENCLOSING_TYPE_OF_A_SUBCLASS_BOUND pins a known gap: the bound TopNested,
  // viewed as Nested, does hold @Nullable String at X, but the walk to the note takes the enclosing
  // type of TopNested itself, which has none, so no note is printed (#2224).
  @Test
  public void aHolderNoteIsPrintedOnlyWhereItsBoundHasTheNullnessTheCheckCompared() {
    assertMessages(
        Map.of(
            "SUBCLASS_BOUND_IS_NON_NULL",
            """
            incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires List<String>
                source: SubL<?>
                             ^
                target: Base<? extends List<String>>
                                       ^^^^^^^^^^^^
            """,
            "SUBCLASS_BOUND_INSIDE_A_LIST",
            """
            incompatible nullability in type argument for U of Base -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: SubW<?>
                             ^
                target: Base<? extends List<? extends Object>>
                                                      ^^^^^^
            """,
            "BOUND_HOLDS_A_WILDCARD",
            """
            incompatible nullability in type argument for T of Wild -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Wild<?>
                             ^
                target: Wild<? extends List<? extends Object>>
                                                      ^^^^^^
                note: the unbounded wildcard ? in Wild<?> has the upper bound of type parameter T of Wild, which is List<?> (JLS 5.1.10)
            """,
            "BOUND_HOLDS_AN_ARRAY",
            """
            incompatible nullability in type argument for T of Arr -> upper bound of wildcard -> type argument for E of List -> component type -> type argument for E of List: source has @Nullable String where target requires String
                source: Arr<?>
                            ^
                target: Arr<? extends List<List<String> []>>
                                                ^^^^^^
                note: the unbounded wildcard ? in Arr<?> has the upper bound of type parameter T of Arr, which is List<List<@Nullable String> []> (JLS 5.1.10)
            """,
            "BOUND_HOLDS_A_LOWER_BOUND",
            """
            incompatible nullability in type argument for T of Low -> upper bound of wildcard -> type argument for E of List -> lower bound of wildcard: source has String where target requires a supertype of @Nullable String
                source: Low<?>
                            ^
                target: Low<? extends List<? super @Nullable String>>
                                                   ^^^^^^^^^^^^^^^^
                note: the unbounded wildcard ? in Low<?> has the upper bound of type parameter T of Low, which is List<? super String> (JLS 5.1.10)
            """,
            "BOUND_HOLDS_AN_INNER_CLASS",
            """
            incompatible nullability in type argument for T of In -> upper bound of wildcard -> enclosing type -> type argument for E of Outer: source has @Nullable String where target requires String
                source: In<?>
                           ^
                target: In<? extends Test.Outer<String>.Inner>
                                                ^^^^^^
                note: the unbounded wildcard ? in In<?> has the upper bound of type parameter T of In, which is Test.Outer<@Nullable String>.Inner (JLS 5.1.10)
            """,
            "BOUND_IS_A_SUBCLASS_OF_THE_COMPARED_CLASS",
            """
            incompatible nullability in type argument for U of Coll -> upper bound of wildcard -> type argument for V of Map: source has @Nullable String where target requires String
                source: SubColl<?>
                                ^
                target: Coll<? extends Map<String, String>>
                                                   ^^^^^^
                note: the unbounded wildcard ? in SubColl<?> has the upper bound of type parameter T of SubColl, which is Reversed<@Nullable String, String> (JLS 5.1.10)
            """,
            "SUBCLASS_BOUND_STATES_A_TYPE_ARGUMENT",
            """
            incompatible nullability in type argument for U of Wide -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Narrow<?>
                               ^
                target: Wide<? extends List<? extends Object>>
                                                      ^^^^^^
            """,
            "SUBCLASS_BOUND_IS_NULLABLE",
            """
            incompatible nullability in type argument for U of Base -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Sub<?>
                            ^
                target: Base<? extends Object>
                                       ^^^^^^
                note: the unbounded wildcard ? in Sub<?> has the upper bound of type parameter T of Sub, which is @Nullable Object (JLS 5.1.10)
            """,
            "NO_NOTE_BELOW_AN_ENCLOSING_TYPE_OF_A_SUBCLASS_BOUND",
            """
            incompatible nullability in type argument for T of Holder -> upper bound of wildcard -> enclosing type -> type argument for X of Enclosing: source has @Nullable String where target requires String
                source: TopSub<?>
                               ^
                target: Holder<? extends Enclosing<String>.Nested<String>>
                                                   ^^^^^^
            """),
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
          // BUG: Diagnostic matches: NO_NOTE_BELOW_AN_ENCLOSING_TYPE_OF_A_SUBCLASS_BOUND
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
