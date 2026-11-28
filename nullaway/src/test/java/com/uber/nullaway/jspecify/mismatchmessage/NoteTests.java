package com.uber.nullaway.jspecify.mismatchmessage;

import org.junit.Test;

/**
 * A {@code note:} line says where the source takes a nullness its printed form does not show: the
 * upper bound an unbounded or lower-bounded wildcard takes from its type parameter, or the type
 * parameter a captured wildcard instantiates. It prints the class the wildcard is a type argument
 * of, with the other type arguments that hold a wildcard or a type argument of their own written as
 * {@code ...}. A source that prints its own nullness gets no note.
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
            note: the unbounded wildcard ? in List<?> has no upper bound of its own; its upper bound is the bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare list as List<? extends Object>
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
            note: the unbounded wildcard ? in Triple<String, ?, ...> has no upper bound of its own; its upper bound is the bound of type parameter B of Triple, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare t as Triple<String, ? extends Object, List<String>>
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
            note: the unbounded wildcard ? in Foo<String, ?> has no upper bound of its own; its upper bound is the bound of type parameter B of Foo, which is @Nullable List<String> (JLS 5.1.10)
            possible fix: declare f as Foo<String, ? extends List<String>>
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
            note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is List<@Nullable String> (JLS 5.1.10)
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
            note: the unbounded wildcard ? in Foo<?> has no upper bound of its own; its upper bound is the bound of type parameter T of Foo, which is List<@Nullable String> (JLS 5.1.10)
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
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: List<? extends List<?>>
                                        ^
            target: List<? extends List<? extends Object>>
                                                  ^^^^^^
            note: the unbounded wildcard ? in List<?> has no upper bound of its own; its upper bound is the bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare l as List<? extends List<? extends Object>>
        """,
        """
        static void take(List<? extends List<? extends Object>> l) {}
        void test(List<? extends List<?>> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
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
            note: the unbounded wildcard ? in List<?> has no upper bound of its own; its upper bound is the bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
            possible fix: declare l as List<? extends List<? extends Object> []>
        """,
        """
        static void take(List<? extends List<? extends Object>[]> l) {}
        void test(List<? extends List<?>[]> l) {
          // BUG: Diagnostic matches: MESSAGE
          take(l);
        }
        """);
  }
}
