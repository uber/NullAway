package com.uber.nullaway.jspecify.mismatchmessage;

import static com.google.common.truth.Truth.assertWithMessage;

import org.junit.Test;

/**
 * Building the message costs time linear in the bound graph the check walks, however many paths
 * reach a shared wildcard bound. Each {@code L<i>} bounds its type parameter by a pair of two
 * {@code L<i-1><?>}, so a walk that revisits a bound once per path takes time exponential in the
 * depth, and the timeout of each test is far below what depth 24 takes then.
 */
public class TraversalCostTests extends MismatchMessageTestBase {

  @Test(timeout = 30_000)
  public void aSharedBoundBesideTheMismatchIsWalkedOnce() {
    assertMessage(
        """
        incompatible nullability in type argument for A of P: source has @Nullable String where target requires String
            source: P<@Nullable String, L24<?>>
                      ^^^^^^^^^^^^^^^^
            target: P<String, L24<?>>
                      ^^^^^^
        """,
        """
        interface P<A extends @Nullable Object, B> {}
        interface L0<T> {}
        interface L1<T extends P<L0<?>, L0<?>>> {}
        interface L2<T extends P<L1<?>, L1<?>>> {}
        interface L3<T extends P<L2<?>, L2<?>>> {}
        interface L4<T extends P<L3<?>, L3<?>>> {}
        interface L5<T extends P<L4<?>, L4<?>>> {}
        interface L6<T extends P<L5<?>, L5<?>>> {}
        interface L7<T extends P<L6<?>, L6<?>>> {}
        interface L8<T extends P<L7<?>, L7<?>>> {}
        interface L9<T extends P<L8<?>, L8<?>>> {}
        interface L10<T extends P<L9<?>, L9<?>>> {}
        interface L11<T extends P<L10<?>, L10<?>>> {}
        interface L12<T extends P<L11<?>, L11<?>>> {}
        interface L13<T extends P<L12<?>, L12<?>>> {}
        interface L14<T extends P<L13<?>, L13<?>>> {}
        interface L15<T extends P<L14<?>, L14<?>>> {}
        interface L16<T extends P<L15<?>, L15<?>>> {}
        interface L17<T extends P<L16<?>, L16<?>>> {}
        interface L18<T extends P<L17<?>, L17<?>>> {}
        interface L19<T extends P<L18<?>, L18<?>>> {}
        interface L20<T extends P<L19<?>, L19<?>>> {}
        interface L21<T extends P<L20<?>, L20<?>>> {}
        interface L22<T extends P<L21<?>, L21<?>>> {}
        interface L23<T extends P<L22<?>, L22<?>>> {}
        interface L24<T extends P<L23<?>, L23<?>>> {}
        static P<@Nullable String, L24<?>> get() {
          throw new RuntimeException();
        }
        void test() {
          // BUG: Diagnostic matches: MESSAGE
          P<String, L24<?>> x = get();
        }
        """);
  }

  @Test(timeout = 30_000)
  public void aSharedBoundBesideANestedMismatchIsWalkedOnce() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List -> type argument for B of Box: source has @Nullable String where target requires String
            source: List<Box<L24<?>, @Nullable String>>
                                     ^^^^^^^^^^^^^^^^
            target: List<Box<L24<?>, String>>
                                     ^^^^^^
        """,
        """
        interface P<A extends @Nullable Object, B> {}
        interface L0<T> {}
        interface L1<T extends P<L0<?>, L0<?>>> {}
        interface L2<T extends P<L1<?>, L1<?>>> {}
        interface L3<T extends P<L2<?>, L2<?>>> {}
        interface L4<T extends P<L3<?>, L3<?>>> {}
        interface L5<T extends P<L4<?>, L4<?>>> {}
        interface L6<T extends P<L5<?>, L5<?>>> {}
        interface L7<T extends P<L6<?>, L6<?>>> {}
        interface L8<T extends P<L7<?>, L7<?>>> {}
        interface L9<T extends P<L8<?>, L8<?>>> {}
        interface L10<T extends P<L9<?>, L9<?>>> {}
        interface L11<T extends P<L10<?>, L10<?>>> {}
        interface L12<T extends P<L11<?>, L11<?>>> {}
        interface L13<T extends P<L12<?>, L12<?>>> {}
        interface L14<T extends P<L13<?>, L13<?>>> {}
        interface L15<T extends P<L14<?>, L14<?>>> {}
        interface L16<T extends P<L15<?>, L15<?>>> {}
        interface L17<T extends P<L16<?>, L16<?>>> {}
        interface L18<T extends P<L17<?>, L17<?>>> {}
        interface L19<T extends P<L18<?>, L18<?>>> {}
        interface L20<T extends P<L19<?>, L19<?>>> {}
        interface L21<T extends P<L20<?>, L20<?>>> {}
        interface L22<T extends P<L21<?>, L21<?>>> {}
        interface L23<T extends P<L22<?>, L22<?>>> {}
        interface L24<T extends P<L23<?>, L23<?>>> {}
        static class Box<A extends @Nullable Object, B extends @Nullable Object> {}
        void test(List<Box<L24<?>, @Nullable String>> l) {
          // BUG: Diagnostic matches: MESSAGE
          List<Box<L24<?>, String>> x = l;
        }
        """);
  }

  // Each L<i> passes its X on to both L<i-1> in its bound, so the two sides differ at every level
  // and no level shares a bound object with the other side.
  @Test(timeout = 30_000)
  public void aRejectedComparisonReachedAlongManyPathsIsWalkedOnce() {
    assertMessage(
        """
        incompatible nullability in type argument for X of L24 and 94 other differing positions: source has @Nullable String where target requires String
            source: L24<@Nullable String, ?>
                        ^^^^^^^^^^^^^^^^  ^
                        1                 2,3,4,5
            target: L24<String, ?>
                        ^^^^^^  ^
                        1       2,3,4,5
         \s
            1. path: type argument for X of L24
               source: @Nullable String
               target: String
         \s
            2. path: type argument for T of L24 -> upper bound of wildcard -> type argument for A of P -> type argument for X of L23
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in L24<@Nullable String, ?> has the upper bound of type parameter T of L24, which is P<L23<@Nullable String, ?>, L23<@Nullable String, ?>> (JLS 5.1.10)
               note: for the marked ? in the target, NullAway uses the upper bound P<L23<String, ?>, L23<String, ?>>
         \s
            3. path: type argument for T of L24 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L23 -> upper bound of wildcard -> type argument for A of P -> type argument for X of L22
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in L24<@Nullable String, ?> has the upper bound of type parameter T of L24, which is P<L23<@Nullable String, ?>, L23<@Nullable String, ?>> (JLS 5.1.10)
         \s
            4. path: type argument for T of L24 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L23 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L22 -> upper bound of wildcard -> type argument for A of P -> type argument for X of L21
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in L24<@Nullable String, ?> has the upper bound of type parameter T of L24, which is P<L23<@Nullable String, ?>, L23<@Nullable String, ?>> (JLS 5.1.10)
         \s
            5. path: type argument for T of L24 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L23 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L22 -> upper bound of wildcard -> type argument for A of P -> type argument for T of L21 -> upper bound of wildcard -> type argument for A of P -> type argument for X of L20
               source: @Nullable String
               target: String
               note: the unbounded wildcard ? in L24<@Nullable String, ?> has the upper bound of type parameter T of L24, which is P<L23<@Nullable String, ?>, L23<@Nullable String, ?>> (JLS 5.1.10)
         \s
            and 90 more differing positions, not listed
        """,
        """
        interface P<A extends @Nullable Object, B> {}
        interface L0<X extends @Nullable Object, T> {}
        interface L1<X extends @Nullable Object, T extends P<L0<X, ?>, L0<X, ?>>> {}
        interface L2<X extends @Nullable Object, T extends P<L1<X, ?>, L1<X, ?>>> {}
        interface L3<X extends @Nullable Object, T extends P<L2<X, ?>, L2<X, ?>>> {}
        interface L4<X extends @Nullable Object, T extends P<L3<X, ?>, L3<X, ?>>> {}
        interface L5<X extends @Nullable Object, T extends P<L4<X, ?>, L4<X, ?>>> {}
        interface L6<X extends @Nullable Object, T extends P<L5<X, ?>, L5<X, ?>>> {}
        interface L7<X extends @Nullable Object, T extends P<L6<X, ?>, L6<X, ?>>> {}
        interface L8<X extends @Nullable Object, T extends P<L7<X, ?>, L7<X, ?>>> {}
        interface L9<X extends @Nullable Object, T extends P<L8<X, ?>, L8<X, ?>>> {}
        interface L10<X extends @Nullable Object, T extends P<L9<X, ?>, L9<X, ?>>> {}
        interface L11<X extends @Nullable Object, T extends P<L10<X, ?>, L10<X, ?>>> {}
        interface L12<X extends @Nullable Object, T extends P<L11<X, ?>, L11<X, ?>>> {}
        interface L13<X extends @Nullable Object, T extends P<L12<X, ?>, L12<X, ?>>> {}
        interface L14<X extends @Nullable Object, T extends P<L13<X, ?>, L13<X, ?>>> {}
        interface L15<X extends @Nullable Object, T extends P<L14<X, ?>, L14<X, ?>>> {}
        interface L16<X extends @Nullable Object, T extends P<L15<X, ?>, L15<X, ?>>> {}
        interface L17<X extends @Nullable Object, T extends P<L16<X, ?>, L16<X, ?>>> {}
        interface L18<X extends @Nullable Object, T extends P<L17<X, ?>, L17<X, ?>>> {}
        interface L19<X extends @Nullable Object, T extends P<L18<X, ?>, L18<X, ?>>> {}
        interface L20<X extends @Nullable Object, T extends P<L19<X, ?>, L19<X, ?>>> {}
        interface L21<X extends @Nullable Object, T extends P<L20<X, ?>, L20<X, ?>>> {}
        interface L22<X extends @Nullable Object, T extends P<L21<X, ?>, L21<X, ?>>> {}
        interface L23<X extends @Nullable Object, T extends P<L22<X, ?>, L22<X, ?>>> {}
        interface L24<X extends @Nullable Object, T extends P<L23<X, ?>, L23<X, ?>>> {}
        void test(L24<@Nullable String, ?> l) {
          // BUG: Diagnostic matches: MESSAGE
          L24<String, ?> x = l;
        }
        """);
  }

  @Test(timeout = 30_000)
  public void equivalentTypesRebuiltBySubstitutionShareAComparison() {
    for (int depth : new int[] {4, 20}) {
      assertRebuiltTypeArgumentSharesAComparison(depth, "List<X>", 4 * depth - 1);
      assertRebuiltTypeArgumentSharesAComparison(depth, "List<X>[]", 4 * depth - 1);
    }
  }

  @Test(timeout = 30_000)
  public void equivalentTypesRebuiltWithNestedWildcardsShareAComparison() {
    assertRebuiltTypeArgumentSharesAComparison(4, "List<? extends X>", 3);
    assertRebuiltTypeArgumentSharesAComparison(20, "List<? extends X>", 3);
  }

  @Test(timeout = 30_000)
  public void annotatedTypeVariableUsesShareAComparisonAfterSubstitution() {
    assertTypeVariableUsesShareAComparison(4, "X");
    assertTypeVariableUsesShareAComparison(4, "@NonNull X");
    assertTypeVariableUsesShareAComparison(20, "@NonNull X");
  }

  @Test(timeout = 30_000)
  public void annotatedCopiesOfACaptureShareAComparisonAfterSubstitution() {
    for (int depth : new int[] {4, 20}) {
      assertMismatchCount(
          4 * depth - 1,
          repeatedVariableBounds(depth, "@NonNull X")
              + """
              interface Source<X extends @Nullable Object> { L%d<X, @Nullable String, ?> asL(); }
              void test(Source<?> source) {
                // BUG: Diagnostic matches: MESSAGE
                L%d<?, String, ?> target = source.asL();
              }
              """
                  .formatted(depth, depth));
    }
  }

  /** Checks the hidden mismatch count when each bound reuses a use of the method type variable. */
  private void assertTypeVariableUsesShareAComparison(int depth, String argument) {
    assertMismatchCount(
        4 * depth - 1,
        repeatedVariableBounds(depth, argument)
            + """
            <X extends @Nullable Object> void test(L%d<X, @Nullable String, ?> source) {
              // BUG: Diagnostic matches: MESSAGE
              L%d<X, String, ?> target = source;
            }
            <X extends @Nullable Object> void compatible(L4<X, @Nullable String, ?> source) {
              L4<X, @Nullable String, ?> target = source;
            }
            """
                .formatted(depth, depth));
  }

  /** Declares a shared bound graph that carries a projected use and a mismatching argument. */
  private static String repeatedVariableBounds(int depth, String argument) {
    StringBuilder members =
        new StringBuilder(
            """
            interface P<A, B> {}
            interface L0<X extends @Nullable Object, Y extends @Nullable Object, T> {}
            """);
    for (int i = 1; i <= depth; i++) {
      members.append(
          """
          interface L%d<X extends @Nullable Object, Y extends @Nullable Object,
              T extends P<L%d<%s, Y, ?>, L%d<%s, Y, ?>>> {}
          """
              .formatted(i, i - 1, argument, i - 1, argument));
    }
    return members.toString();
  }

  /**
   * Checks the number of hidden mismatches after javac substitutes {@code argument} at each level.
   */
  private void assertRebuiltTypeArgumentSharesAComparison(
      int depth, String argument, int expectedPositions) {
    assertMismatchCount(
        expectedPositions,
        """
        interface P<A, B> {}
        interface L0<X extends @Nullable Object, T> {}
        """
            + repeatedBounds(depth, argument)
            + """
            void test(L%d<@Nullable String, ?> source) {
              // BUG: Diagnostic matches: MESSAGE
              L%d<String, ?> target = source;
            }
            """
                .formatted(depth, depth));
  }

  @Test(timeout = 30_000)
  public void aSharedBoundCanBeProjectedThroughDeclaredSupertypes() {
    for (int depth : new int[] {4, 24}) {
      StringBuilder members =
          new StringBuilder(
              """
              interface Pair<A, B> {}
              interface Box<T> {}
              interface L0<T extends @Nullable Object> {}
              interface V0 extends L0<@Nullable String> {}
              """);
      for (int i = 1; i <= depth; i++) {
        String target = i == 1 ? "L0<? extends Object>" : "L" + (i - 1) + "<?>";
        members.append(
            """
            interface L%d<T extends Pair<? extends %s, ? extends %s>> {}
            interface P%d extends Pair<V%d, V%d> {}
            interface V%d extends L%d<P%d> {}
            """
                .formatted(i, target, target, i, i - 1, i - 1, i, i, i));
      }
      members.append(
          """
          interface Written extends Box<V%d> {}
          static void take(Box<? extends L%d<?>> b) {}
          void test(Written source) {
            // BUG: Diagnostic matches: MESSAGE
            take(source);
          }
          """
              .formatted(depth, depth));
      assertMismatchCount(2, members.toString());
    }
  }

  @Test(timeout = 30_000)
  public void aSharedBoundCanBeProjectedIntoASupertypeViewWithoutAWrittenCaret() {
    int depth = 20;
    assertMismatchCount(
        4 * depth - 1,
        """
        interface P<A, B> {}
        interface Box<T> {}
        interface L0<X extends @Nullable Object, T> {}
        """
            + repeatedBounds(depth, "X")
            + """
            interface Written<X extends @Nullable Object> extends Box<L%d<X, ?>> {}
            void test(Written<@Nullable String> source) {
              // BUG: Diagnostic matches: MESSAGE
              Box<L%d<String, ?>> target = source;
            }
            """
                .formatted(depth, depth));
  }

  /** Declares bounds with two branches to each preceding level. */
  private static String repeatedBounds(int depth, String argument) {
    StringBuilder members = new StringBuilder();
    for (int i = 1; i <= depth; i++) {
      members.append(
          """
          interface L%d<X extends @Nullable Object, T extends P<L%d<%s, ?>, L%d<%s, ?>>> {}
          """
              .formatted(i, i - 1, argument, i - 1, argument));
    }
    return members.toString();
  }

  /** Checks the full number of positions the diagnostic counts, including the first position. */
  private void assertMismatchCount(int positions, String members) {
    var helper = makeHelper();
    helper.expectErrorMessage(
        "MESSAGE",
        diagnostic -> {
          String firstLine = diagnostic.lines().findFirst().orElseThrow();
          int others = positions - 1;
          assertWithMessage("diagnostic for:\n%s", members)
              .that(firstLine)
              .contains(
                  " and " + others + " other differing position" + (others == 1 ? "" : "s") + ":");
          return true;
        });
    helper.addSourceLines("Test.java", nullMarkedClass(members)).doTest();
  }
}
