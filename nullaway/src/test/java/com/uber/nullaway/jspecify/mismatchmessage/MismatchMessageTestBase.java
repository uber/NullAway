package com.uber.nullaway.jspecify.mismatchmessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Compiles a {@code @NullMarked} class in JSpecify mode and compares the whole text of the generic
 * nullability diagnostic reported at one line of it.
 *
 * <p>The comparison is exact, so an expected message also states which lines the diagnostic does
 * not carry, such as a {@code note:} line. A failure prints the expected message beside every
 * diagnostic the compilation reported.
 *
 * <p>Every diagnostic a test compares must also hold the invariants {@link #checkInvariants}
 * states, whatever message the test expects.
 */
abstract class MismatchMessageTestBase extends NullAwayTestsBase {

  /** Returns a helper that runs NullAway in JSpecify mode over {@code @NullMarked} code only. */
  CompilationTestHelper makeHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(List.of("-XepOpt:NullAway:OnlyNullMarked=true")));
  }

  /**
   * Compiles {@code members} as the body of {@code @NullMarked class Test} and expects the line
   * after {@code // BUG: Diagnostic matches: MESSAGE} to report exactly {@code expected}.
   *
   * <p>The class imports {@code java.util.*} and the JSpecify annotations {@code NonNull}, {@code
   * NullMarked}, {@code NullUnmarked}, and {@code Nullable}. Every other line of {@code members}
   * must compile without a NullAway diagnostic.
   *
   * @param expected the message without the {@code [NullAway]} prefix and the link line, ending in
   *     a line break
   * @param members the declarations of {@code class Test}, one line of which carries the marker
   */
  void assertMessage(String expected, String members) {
    assertMessages(Map.of("MESSAGE", expected), members);
  }

  /**
   * Compiles {@code members} as the body of {@code @NullMarked class Test} and expects, for each
   * key of {@code expectedByKey}, the line after {@code // BUG: Diagnostic matches: KEY} to report
   * exactly the message mapped to that key. {@link #assertMessage} documents the rest.
   */
  void assertMessages(Map<String, String> expectedByKey, String members) {
    CompilationTestHelper helper = makeHelper();
    Set<String> violations = new LinkedHashSet<>();
    expectedByKey.forEach(
        (key, expected) -> helper.expectErrorMessage(key, new MessageIs(expected, violations)));
    AssertionError mismatch = null;
    try {
      helper.addSourceLines("Test.java", nullMarkedClass(members)).doTest();
    } catch (AssertionError e) {
      mismatch = e;
    }
    if (!violations.isEmpty()) {
      // a broken invariant usually also makes the text differ from the expected message; the
      // invariant names the defect, and the mismatch stays attached as suppressed
      AssertionError broken = new AssertionError(String.join("\n", violations));
      if (mismatch != null) {
        broken.addSuppressed(mismatch);
      }
      throw broken;
    }
    if (mismatch != null) {
      throw mismatch;
    }
  }

  /**
   * Returns the source of {@code @NullMarked class Test} with the given body and the imports {@link
   * #assertMessage} documents.
   */
  static String nullMarkedClass(String members) {
    return """
        import java.util.*;
        import org.jspecify.annotations.NonNull;
        import org.jspecify.annotations.NullMarked;
        import org.jspecify.annotations.NullUnmarked;
        import org.jspecify.annotations.Nullable;
        @NullMarked
        class Test {
        %s}
        """
        .formatted(members);
  }

  /**
   * Returns a matcher for a diagnostic whose text, without the {@code [NullAway]} prefix and the
   * link line, equals {@code expected}. The matcher throws {@link AssertionError} on a diagnostic
   * that breaks the invariants {@link #checkInvariants} states.
   */
  static Predicate<String> messageIs(String expected) {
    return new MessageIs(expected, null);
  }

  /**
   * Returns why {@code message} breaks the invariants every message holds, or an empty list where
   * it holds them all: those of {@link #checkNotes}, {@link #checkUnannotatedClassWasCompared}, and
   * {@link #checkCarets}.
   *
   * @param message the text of one diagnostic, without the {@code [NullAway]} prefix and the link
   *     line
   */
  static List<String> checkInvariants(String message) {
    List<String> violations = new ArrayList<>(checkNotes(message));
    violations.addAll(checkUnannotatedClassWasCompared(message));
    violations.addAll(checkCarets(message));
    return violations;
  }

  /** The first line of a message: the path to the mismatch and the type the source has there. */
  private static final Pattern FIRST_LINE =
      Pattern.compile("incompatible nullability in (.*?): source has (.*?) where target requires");

  /** A {@code note:} line, without its indentation. */
  private static final Pattern NOTE = Pattern.compile("(?m)^\\s*note: (.*)$");

  /** The citation every note about a wildcard's upper bound ends its bound with. */
  private static final String CITATION = " (JLS 5.1.10)";

  /**
   * Returns why {@code message} breaks the invariants below, or an empty list where it holds them:
   * every {@code note:} line states the upper bound of the source wildcard and cites JLS 5.1.10,
   * and the bound it states contains no captured type. Where the message has one note and the check
   * compared the source's wildcard bound itself, the last step of the first line's path, the bound
   * the note states must have the top-level nullness the first line gives the source.
   *
   * @param message the text of one diagnostic, without the {@code [NullAway]} prefix and the link
   *     line
   */
  static List<String> checkNotes(String message) {
    List<String> violations = new ArrayList<>();
    Matcher notes = NOTE.matcher(message);
    int noteCount = 0;
    String lastBound = null;
    while (notes.find()) {
      noteCount++;
      String note = notes.group(1);
      int citation = note.indexOf(CITATION);
      String bound = citation < 0 ? null : statedBound(note.substring(0, citation));
      if (bound == null) {
        violations.add("a note must state the upper bound and cite JLS 5.1.10, got:\n" + message);
        continue;
      }
      if (bound.contains("capture of")) {
        violations.add(
            "the bound a note states must not contain a captured type, got:\n" + message);
      }
      lastBound = bound;
    }
    Matcher firstLine = FIRST_LINE.matcher(message);
    if (noteCount != 1 || lastBound == null || !firstLine.find()) {
      return violations;
    }
    List<String> path = List.of(firstLine.group(1).split(" -> "));
    if (!path.get(path.size() - 1).equals("upper bound of wildcard")
        || path.indexOf("upper bound of wildcard") != path.size() - 1) {
      return violations;
    }
    boolean sourceNullable = isTopLevelNullable(firstLine.group(2));
    if (isTopLevelNullable(lastBound) != sourceNullable) {
      violations.add(
          "the bound a note states must have the nullness the first line gives the source, got:\n"
              + message);
    }
    return violations;
  }

  /**
   * Returns the upper bound a note states before its citation, or {@code null} where it states
   * none.
   */
  private static @Nullable String statedBound(String beforeCitation) {
    for (String lead : List.of(", which is ", "upper bound is ", "has the upper bound ")) {
      int at = beforeCitation.lastIndexOf(lead);
      if (at >= 0) {
        return beforeCitation.substring(at + lead.length());
      }
    }
    return null;
  }

  /** The path the first line names, without the count of the other differing positions. */
  private static final Pattern FIRST_LINE_PATH =
      Pattern.compile(
          "^incompatible nullability in (.*?)(?: and \\d+ other differing positions?)?:"
              + " (?:source has|a non-wildcard)");

  /** The {@code path:} line of a numbered entry. */
  private static final Pattern ENTRY_PATH = Pattern.compile("^\\s*\\d+\\. path: (.*)$");

  /** The class a note names as unannotated, which makes the bound it states {@code @Nullable}. */
  private static final Pattern UNANNOTATED_CLASS =
      Pattern.compile("the bound is @Nullable because (\\w+) is unannotated");

  /** The step of a path into a type argument, naming the type parameter there. */
  private static final String TYPE_ARGUMENT_STEP = "type argument for ";

  /** The step of a path into the upper bound of a wildcard. */
  private static final String UPPER_BOUND_STEP = "upper bound of wildcard";

  /**
   * Returns why {@code message} breaks this invariant, or an empty list where it holds it: a note
   * that blames an unannotated class for the {@code @Nullable} bound it states names the class of a
   * type parameter whose bound the check compared. Such a type parameter is one the path of the
   * note's mismatch steps into just before an {@code upper bound of wildcard} step. A note under a
   * numbered entry belongs to that entry's {@code path:}, and any other note to the path the first
   * line names. Such a note also states a bound that is {@code @Nullable} at its top level, since
   * an unannotated class keeps an explicit {@code @NonNull}, and belongs to a path that ends in the
   * {@code upper bound of wildcard} step, since NullAway's default for unannotated code makes only
   * the bound itself {@code @Nullable} and explains no difference below it.
   *
   * @param message the text of one diagnostic, without the {@code [NullAway]} prefix and the link
   *     line
   */
  static List<String> checkUnannotatedClassWasCompared(String message) {
    List<String> violations = new ArrayList<>();
    String[] lines = message.split("\n", -1);
    Matcher first = FIRST_LINE_PATH.matcher(lines[0]);
    String path = first.find() ? first.group(1) : "";
    for (String line : lines) {
      Matcher entry = ENTRY_PATH.matcher(line);
      if (entry.matches()) {
        path = entry.group(1);
        continue;
      }
      Matcher note = NOTE.matcher(line);
      Matcher blamed = UNANNOTATED_CLASS.matcher(line);
      if (!note.matches() || !blamed.find()) {
        continue;
      }
      List<String> compared = new ArrayList<>();
      List<String> steps = List.of(path.split(" -> "));
      for (int i = 1; i < steps.size(); i++) {
        if (steps.get(i).equals(UPPER_BOUND_STEP)
            && steps.get(i - 1).startsWith(TYPE_ARGUMENT_STEP)) {
          String parameter = steps.get(i - 1).substring(TYPE_ARGUMENT_STEP.length());
          compared.add(parameter.substring(parameter.indexOf(" of ") + " of ".length()));
        }
      }
      if (!steps.get(steps.size() - 1).equals(UPPER_BOUND_STEP)) {
        violations.add(
            "a note that says the bound is @Nullable must belong to a mismatch at the bound itself,"
                + " got:\n"
                + message);
      }
      if (!compared.contains(blamed.group(1))) {
        violations.add(
            String.format(
                "a note must blame only a class whose type parameter's bound the check compared,"
                    + " one of %s, and it blames %s:%n%s",
                compared, blamed.group(1), message));
      }
      int citation = note.group(1).indexOf(CITATION);
      String bound = citation < 0 ? null : statedBound(note.group(1).substring(0, citation));
      if (bound == null || !isTopLevelNullable(bound)) {
        violations.add(
            "a note that says the bound is @Nullable must state a @Nullable bound, got:\n"
                + message);
      }
    }
    return violations;
  }

  /**
   * Whether {@code printed}, a printed type, is {@code @Nullable} at its top level, where the
   * printer puts that annotation: before a class type, before the last simple name of an inner
   * class type ({@code Outer<String>.@Nullable Inner}), or, for an array type, on its last
   * dimension, which the printer writes outermost last ({@code String @Nullable []}); an annotation
   * anywhere else in an array type is on a component.
   */
  static boolean isTopLevelNullable(String printed) {
    if (printed.endsWith("[]")) {
      return printed.endsWith(" @Nullable []");
    }
    if (printed.startsWith("@Nullable ")) {
      return true;
    }
    // a qualified name is annotated at its innermost class where the last "." outside every type
    // argument list starts ".@Nullable "
    int depth = 0;
    int last = -1;
    for (int i = 0; i < printed.length(); i++) {
      char c = printed.charAt(i);
      if (c == '<') {
        depth++;
      } else if (c == '>') {
        depth--;
      } else if (depth == 0 && c == '.') {
        last = printed.startsWith(".@Nullable ", i) ? i : -1;
      }
    }
    return last >= 0;
  }

  /**
   * Whether {@code printed}, a printed type, is an intersection: it holds {@code &} outside the
   * angle brackets of every type argument list.
   */
  private static boolean isIntersection(String printed) {
    int depth = 0;
    for (int i = 0; i < printed.length(); i++) {
      char c = printed.charAt(i);
      if (c == '<') {
        depth++;
      } else if (c == '>') {
        depth--;
      } else if (c == '&' && depth == 0) {
        return true;
      }
    }
    return false;
  }

  /** A line that prints a type: the source, the supertype of it the check compared, the target. */
  private static final Pattern TYPE_LINE =
      Pattern.compile("^    (source supertype|source|target): ");

  /** A row of carets under a type line. */
  private static final Pattern CARET_ROW = Pattern.compile("^ +[\\^ ]*\\^[\\^ ]*$");

  /** A row of mismatch numbers under a row of carets. */
  private static final Pattern NUMBER_ROW = Pattern.compile("^ +[0-9][0-9, ]*$");

  /** A run of carets in a caret row. */
  private static final Pattern CARET_RUN = Pattern.compile("\\^+");

  /**
   * Returns why {@code message} breaks these invariants, or an empty list where it holds them:
   *
   * <ul>
   *   <li>a {@code source supertype} line carries a caret, since a caret is what it is printed for;
   *   <li>a message with one mismatch puts at most one caret run under each type line, and in a
   *       numbered message each number appears at most once under each type line, and at most once
   *       under the two source lines together, so one position gets one mark;
   *   <li>in a numbered message, every numbered entry has its number under the {@code target} line,
   *       except where the target is an intersection, which has no caret yet (#2202).
   * </ul>
   *
   * @param message the text of one diagnostic, without the {@code [NullAway]} prefix and the link
   *     line
   */
  static List<String> checkCarets(String message) {
    List<String> violations = new ArrayList<>();
    String[] lines = message.split("\n", -1);
    int entries = 0;
    for (String line : lines) {
      if (ENTRY_PATH.matcher(line).matches()) {
        entries++;
      }
    }
    List<String> sourceNumbers = new ArrayList<>();
    for (int i = 0; i < lines.length; i++) {
      Matcher typeLine = TYPE_LINE.matcher(lines[i]);
      if (!typeLine.find()) {
        continue;
      }
      String label = typeLine.group(1);
      int runs = 0;
      List<String> numbers = new ArrayList<>();
      for (int j = i + 1; j < lines.length; j++) {
        if (CARET_ROW.matcher(lines[j]).matches()) {
          Matcher run = CARET_RUN.matcher(lines[j]);
          while (run.find()) {
            runs++;
          }
        } else if (NUMBER_ROW.matcher(lines[j]).matches()) {
          for (String number : lines[j].trim().split("[ ,]+")) {
            numbers.add(number);
          }
        } else {
          break;
        }
      }
      if (label.equals("source supertype") && runs == 0) {
        violations.add("a source supertype line must carry a caret, got:\n" + message);
      }
      if (entries == 0 && runs > 1) {
        violations.add(
            String.format(
                "the %s line of a message with one mismatch must carry one caret run, got %d:%n%s",
                label, runs, message));
      }
      if (numbers.size() != new LinkedHashSet<>(numbers).size()) {
        violations.add(
            String.format(
                "each number must mark one position under the %s line, got %s:%n%s",
                label, numbers, message));
      }
      if (label.startsWith("source")) {
        sourceNumbers.addAll(numbers);
      } else if (isIntersection(lines[i].substring(typeLine.end()))) {
        // known gap #2202: the target line of an intersection has no caret under either component
        if (!numbers.isEmpty()) {
          violations.add(
              "an intersection target now carries numbers; drop the #2202 exception, got:\n"
                  + message);
        }
      } else {
        for (int number = 1; number <= entries; number++) {
          if (!numbers.contains(Integer.toString(number))) {
            violations.add(
                String.format(
                    "entry %d must have its caret under the target line, got %s:%n%s",
                    number, numbers, message));
          }
        }
      }
    }
    if (sourceNumbers.size() != new LinkedHashSet<>(sourceNumbers).size()) {
      violations.add(
          String.format(
              "each number must mark one position on the source lines together, got %s:%n%s",
              sourceNumbers, message));
    }
    return violations;
  }

  /**
   * Matches one diagnostic text exactly. Error Prone prints the matcher when no diagnostic on the
   * marked line matches it, so {@link #toString} is the expected message. What {@link
   * #checkInvariants} finds wrong in a diagnostic it is shown goes to {@code violations}, and where
   * that is {@code null}, fails the test at once.
   */
  private record MessageIs(String expected, @Nullable Set<String> violations)
      implements Predicate<String> {

    private static final String PREFIX = "[NullAway] ";
    private static final String LINK_LINE = "    (see http://t.uber.com/nullaway )";

    @Override
    public boolean test(String diagnostic) {
      if (!diagnostic.startsWith(PREFIX)) {
        return false;
      }
      if (!diagnostic.endsWith(LINK_LINE)) {
        return false;
      }
      int link = diagnostic.length() - LINK_LINE.length();
      String message = diagnostic.substring(PREFIX.length(), link);
      List<String> broken = checkInvariants(message);
      if (violations != null) {
        violations.addAll(broken);
      } else if (!broken.isEmpty()) {
        throw new AssertionError(String.join("\n", broken));
      }
      return message.equals(expected);
    }

    @Override
    public String toString() {
      return "the message\n" + expected;
    }
  }
}
