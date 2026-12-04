package com.uber.nullaway.jspecify.mismatchmessage;

import java.util.Locale;
import java.util.Map;
import org.junit.Test;

/**
 * The first line of a generic nullability message names the position of the first difference, how
 * many other positions differ, and the two types at the first one, so that it stands alone where a
 * tool shows only that line. Where there are several, each gets a numbered entry, five at most, and
 * a line after them counts the rest. A non-wildcard type argument must have the same nullability in
 * the source and the target, and the first line says so where the source is the less nullable side.
 */
public class SummaryAndNumberingTests extends MismatchMessageTestBase {

  @Test
  public void listsAtMostFiveMismatchesAndSaysHowManyMoreThereAre() {
    assertMessageInEnglishAndArabic(
        """
        incompatible nullability in type argument for A of Args -> upper bound of wildcard and 5 other differing positions: source has @Nullable Object where target requires Object
            source: Args<?, ?, ?, ?, ?, ?>
                         ^  ^  ^  ^  ^
                         1  2  3  4  5
            target: Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object>
                                   ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^
                                   1                 2                 3                 4                 5
         \s
            1. path: type argument for A of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<?, ..., ..., ..., ..., ...> has the upper bound of type parameter A of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for B of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ?, ..., ..., ..., ...> has the upper bound of type parameter B of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            3. path: type argument for C of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ?, ..., ..., ...> has the upper bound of type parameter C of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            4. path: type argument for D of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ?, ..., ...> has the upper bound of type parameter D of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            5. path: type argument for E of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ..., ?, ...> has the upper bound of type parameter E of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            and 1 more differing position, not listed
        """,
        """
        static class Args<A extends @Nullable Object, B extends @Nullable Object, C extends @Nullable Object, D extends @Nullable Object, E extends @Nullable Object, F extends @Nullable Object> {}
        static void take(Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object> args) {}
        void test(Args<?, ?, ?, ?, ?, ?> args) {
          // BUG: Diagnostic matches: MESSAGE
          take(args);
        }
        """);
  }

  @Test
  public void listsFiveMismatchesWithoutSayingThereAreMore() {
    assertMessage(
        """
        incompatible nullability in type argument for A of Args -> upper bound of wildcard and 4 other differing positions: source has @Nullable Object where target requires Object
            source: Args<?, ?, ?, ?, ?>
                         ^  ^  ^  ^  ^
                         1  2  3  4  5
            target: Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object>
                                   ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^
                                   1                 2                 3                 4                 5
         \s
            1. path: type argument for A of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<?, ..., ..., ..., ...> has the upper bound of type parameter A of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for B of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ?, ..., ..., ...> has the upper bound of type parameter B of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            3. path: type argument for C of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ?, ..., ...> has the upper bound of type parameter C of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            4. path: type argument for D of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ?, ...> has the upper bound of type parameter D of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            5. path: type argument for E of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ..., ?> has the upper bound of type parameter E of Args, which is @Nullable Object (JLS 5.1.10)
        """,
        """
        static class Args<A extends @Nullable Object, B extends @Nullable Object, C extends @Nullable Object, D extends @Nullable Object, E extends @Nullable Object> {}
        static void take(Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object> args) {}
        void test(Args<?, ?, ?, ?, ?> args) {
          // BUG: Diagnostic matches: MESSAGE
          take(args);
        }
        """);
  }

  @Test
  public void adjacentTypeArgumentsThatBothMismatchAreNumberedSideBySide() {
    assertMessageInEnglishAndArabic(
        """
        incompatible nullability in type argument for K of Map and 1 other differing position: source has @Nullable String where target requires String
            source: Map<@Nullable String, @Nullable String>
                        ^^^^^^^^^^^^^^^^  ^^^^^^^^^^^^^^^^
                        1                 2
            target: Map<String, String>
                        ^^^^^^  ^^^^^^
                        1       2
         \s
            1. path: type argument for K of Map
               source: @Nullable String
               target: String
         \s
            2. path: type argument for V of Map
               source: @Nullable String
               target: String
        """,
        """
        static void take(Map<String, String> m) {}
        void test(Map<@Nullable String, @Nullable String> m) {
          // BUG: Diagnostic matches: MESSAGE
          take(m);
        }
        """);
  }

  @Test
  public void
      everyPositionWhereTheSourceIsLessNullableSaysTheTypeArgumentMustHaveTheSameNullness() {
    assertMessages(
        Map.of(
            "ONLY",
            """
            incompatible nullability in type argument for E of List: a non-wildcard type argument must have the same nullability in source and target; source has String where target requires @Nullable String
                source: List<String>
                             ^^^^^^
                target: List<@Nullable String>
                             ^^^^^^^^^^^^^^^^
            """,
            "SECOND",
            """
            incompatible nullability in type argument for K of Map and 1 other differing position: source has @Nullable String where target requires String
                source: Map<@Nullable String, String>
                            ^^^^^^^^^^^^^^^^  ^^^^^^
                            1                 2
                target: Map<String, @Nullable String>
                            ^^^^^^  ^^^^^^^^^^^^^^^^
                            1       2
             \s
                1. path: type argument for K of Map
                   source: @Nullable String
                   target: String
             \s
                2. path: type argument for V of Map
                   source: String
                   target: @Nullable String (a non-wildcard type argument must have the same nullability in source and target)
            """),
        """
        static void takeMap(Map<String, @Nullable String> m) {}
        void only(List<String> source) {
          // BUG: Diagnostic matches: ONLY
          List<@Nullable String> target = source;
          target.hashCode();
        }
        void second(Map<@Nullable String, String> m) {
          // BUG: Diagnostic matches: SECOND
          takeMap(m);
        }
        """);
  }

  @Test
  public void countsSeveralUnlistedMismatchesInThePlural() {
    assertMessage(
        """
        incompatible nullability in type argument for A of Args -> upper bound of wildcard and 6 other differing positions: source has @Nullable Object where target requires Object
            source: Args<?, ?, ?, ?, ?, ?, ?>
                         ^  ^  ^  ^  ^
                         1  2  3  4  5
            target: Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object>
                                   ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^            ^^^^^^
                                   1                 2                 3                 4                 5
         \s
            1. path: type argument for A of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<?, ..., ..., ..., ..., ..., ...> has the upper bound of type parameter A of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            2. path: type argument for B of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ?, ..., ..., ..., ..., ...> has the upper bound of type parameter B of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            3. path: type argument for C of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ?, ..., ..., ..., ...> has the upper bound of type parameter C of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            4. path: type argument for D of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ?, ..., ..., ...> has the upper bound of type parameter D of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            5. path: type argument for E of Args -> upper bound of wildcard
               source: @Nullable Object
               target: Object
               note: the unbounded wildcard ? in Args<..., ..., ..., ..., ?, ..., ...> has the upper bound of type parameter E of Args, which is @Nullable Object (JLS 5.1.10)
         \s
            and 2 more differing positions, not listed
        """,
        """
        static class Args<A extends @Nullable Object, B extends @Nullable Object, C extends @Nullable Object, D extends @Nullable Object, E extends @Nullable Object, F extends @Nullable Object, G extends @Nullable Object> {}
        static void take(Args<? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object, ? extends Object> args) {}
        void test(Args<?, ?, ?, ?, ?, ?, ?> args) {
          // BUG: Diagnostic matches: MESSAGE
          take(args);
        }
        """);
  }

  /** Checks the full message under locales with different decimal digits. */
  private void assertMessageInEnglishAndArabic(String expected, String members) {
    Locale original = Locale.getDefault(Locale.Category.FORMAT);
    try {
      for (Locale locale : new Locale[] {Locale.US, Locale.forLanguageTag("ar-EG")}) {
        Locale.setDefault(Locale.Category.FORMAT, locale);
        assertMessage(expected, members);
      }
    } finally {
      Locale.setDefault(Locale.Category.FORMAT, original);
    }
  }
}
