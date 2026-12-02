package com.uber.nullaway.jspecify.mismatchmessage;

import static com.google.common.truth.Truth.assertWithMessage;
import static com.uber.nullaway.jspecify.mismatchmessage.MismatchMessageTestBase.checkCarets;
import static com.uber.nullaway.jspecify.mismatchmessage.MismatchMessageTestBase.checkUnannotatedClassWasCompared;

import org.junit.Test;

/** Checks that diagnostic fixtures reject misplaced marks and bound attributions. */
public class MismatchMessageInvariantTests {

  private static final String NUMBERED_MAP =
      """
      incompatible nullability in type argument for K of Map and 1 other differing position: source has @Nullable String where target requires String
          source: Map<@Nullable String, @Nullable String>
                      ^^^^^^^^^^^^^^^^  ^^^^^^^^^^^^^^^^
                      1                 2
          target: Map<String, String>
                      ^^^^^^  ^^^^^^
                      1       2

          1. path: type argument for K of Map
             source: @Nullable String
             target: String

          2. path: type argument for V of Map
             source: @Nullable String
             target: String
      """;

  private static final String NESTED_BOUND_PATH =
      "type argument for E of List -> upper bound of wildcard -> type argument for T of Legacy"
          + " -> upper bound of wildcard";

  private static final String LEGACY_NOTE =
      "note: the unbounded wildcard ? in Legacy<?> has the upper bound of type parameter T of"
          + " Legacy, which is @Nullable Object (JLS 5.1.10); the bound is @Nullable because Legacy"
          + " is unannotated";

  @Test
  public void eachNumberCanMarkItsOwnCaret() {
    assertWithMessage("diagnostic with both target caret runs\n%s", NUMBERED_MAP)
        .that(checkCarets(NUMBERED_MAP))
        .isEmpty();
  }

  @Test
  public void numberedEntriesDoNotReplaceTheTargetTypeLine() {
    String missingTarget =
        NUMBERED_MAP.replace(
            """
                target: Map<String, String>
                            ^^^^^^  ^^^^^^
                            1       2
            """,
            "");
    assertWithMessage("diagnostic with only detail target lines\n%s", missingTarget)
        .that(checkCarets(missingTarget))
        .hasSize(1);
  }

  @Test
  public void aNumberedIntersectionStillNeedsATargetTypeLine() {
    String message =
        """
        incompatible nullability in type argument for T of A and 1 other differing position: source has @Nullable String where target requires String
            source: B
            target: A<String> & D<String>

            1. path: type argument for T of A
               source: @Nullable String
               target: String

            2. path: type argument for T of D
               source: @Nullable String
               target: String
        """;
    assertWithMessage("diagnostic with an unmarked intersection target\n%s", message)
        .that(checkCarets(message))
        .isEmpty();
    String missingTarget = message.replace("    target: A<String> & D<String>\n", "");
    assertWithMessage("diagnostic missing the intersection target\n%s", missingTarget)
        .that(checkCarets(missingTarget))
        .hasSize(1);
    String markedTarget =
        message.replace(
            "    target: A<String> & D<String>\n",
            "    target: A<String> & D<String>\n              ^^^^^^\n");
    assertWithMessage("diagnostic with a caret under the intersection target\n%s", markedTarget)
        .that(checkCarets(markedTarget))
        .hasSize(1);
  }

  @Test
  public void numbersAloneDoNotMarkTargetMismatches() {
    String unmarked = NUMBERED_MAP.replace("                ^^^^^^  ^^^^^^\n", "");
    assertWithMessage("diagnostic with no target caret row\n%s", unmarked)
        .that(checkCarets(unmarked))
        .hasSize(2);
  }

  @Test
  public void aMissingCaretLeavesItsEntryUnmarked() {
    String missingSecond =
        NUMBERED_MAP.replace("                ^^^^^^  ^^^^^^\n", "                ^^^^^^\n");
    assertWithMessage("diagnostic with one missing target caret run\n%s", missingSecond)
        .that(checkCarets(missingSecond))
        .hasSize(1);
  }

  @Test
  public void aNumberCannotUseACaretFromAnEarlierRow() {
    String message =
        """
        incompatible nullability in type argument for T of Box and 1 other differing position: source has @Nullable List<String> where target requires List<String>
            target: Box<List<String>>
                        ^^^^^^^^^^^^
                        1
                             ^^^^^^
                        2

            1. path: type argument for T of Box
            2. path: type argument for T of Box -> type argument for E of List
        """;
    assertWithMessage("second number aligns only with the first caret row\n%s", message)
        .that(checkCarets(message))
        .hasSize(1);
  }

  @Test
  public void numberedMarksCanShareOneCaret() {
    String message =
        """
        incompatible nullability in type argument for T of Box -> upper bound of wildcard -> type argument for K of Map and 1 other differing position: source has @Nullable String where target requires String
            target: Box<?>
                        ^
                        1,2

            1. path: type argument for T of Box -> upper bound of wildcard -> type argument for K of Map
            2. path: type argument for T of Box -> upper bound of wildcard -> type argument for V of Map
        """;
    assertWithMessage("diagnostic with a shared target caret\n%s", message)
        .that(checkCarets(message))
        .isEmpty();
  }

  @Test
  public void aSingleNoteMustBlameTheFinalWildcardHolder() {
    String message =
        """
        incompatible nullability in %s: source has @Nullable Object where target requires Object
            %s
        """
            .formatted(NESTED_BOUND_PATH, LEGACY_NOTE);
    assertWithMessage("note naming the final wildcard holder\n%s", message)
        .that(checkUnannotatedClassWasCompared(message))
        .isEmpty();
    String earlierHolder = message.replace("because Legacy", "because List");
    assertWithMessage("note blaming the first wildcard holder\n%s", earlierHolder)
        .that(checkUnannotatedClassWasCompared(earlierHolder))
        .hasSize(1);
  }

  @Test
  public void aNumberedNoteMustBlameItsOwnFinalWildcardHolder() {
    String message =
        """
        incompatible nullability in type argument for K of Map and 1 other differing position: source has @Nullable String where target requires String

            1. path: type argument for K of Map
               source: @Nullable String
               target: String

            2. path: type argument for V of Map -> %s
               source: @Nullable Object
               target: Object
               %s
        """
            .formatted(NESTED_BOUND_PATH, LEGACY_NOTE);
    assertWithMessage("numbered note naming its final wildcard holder\n%s", message)
        .that(checkUnannotatedClassWasCompared(message))
        .isEmpty();
    String earlierHolder = message.replace("because Legacy", "because List");
    assertWithMessage("numbered note blaming an earlier wildcard holder\n%s", earlierHolder)
        .that(checkUnannotatedClassWasCompared(earlierHolder))
        .hasSize(1);
  }
}
