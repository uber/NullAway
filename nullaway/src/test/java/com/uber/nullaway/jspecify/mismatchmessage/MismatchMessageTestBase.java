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
 * not carry, such as a {@code possible fix:} line. A failure prints the expected message beside
 * every diagnostic the compilation reported.
 *
 * <p>Every diagnostic a test compares must also hold the invariants {@link #checkNotes} states,
 * whatever message the test expects.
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
   * that breaks the invariants {@link #checkNotes} states.
   */
  static Predicate<String> messageIs(String expected) {
    return new MessageIs(expected, null);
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
    boolean sourceNullable = firstLine.group(2).startsWith("@Nullable ");
    if (lastBound.startsWith("@Nullable ") != sourceNullable) {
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

  /**
   * Matches one diagnostic text exactly. Error Prone prints the matcher when no diagnostic on the
   * marked line matches it, so {@link #toString} is the expected message. The {@code Did you mean}
   * line Error Prone appends for an attached fix is part of the expected message, so a test that
   * expects none states that the diagnostic carries no edit; {@link FixTests} applies the edits.
   * What {@link #checkNotes} finds wrong in a diagnostic it is shown goes to {@code violations},
   * and where that is {@code null}, fails the test at once.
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
      int link = diagnostic.indexOf(LINK_LINE);
      if (link < 0) {
        return false;
      }
      // Error Prone appends "\n  Did you mean '...'?" after the link line; the expected message
      // carries it as its last line
      String edit = diagnostic.substring(link + LINK_LINE.length());
      String message = diagnostic.substring(PREFIX.length(), link);
      List<String> broken = checkNotes(message);
      if (violations != null) {
        violations.addAll(broken);
      } else if (!broken.isEmpty()) {
        throw new AssertionError(String.join("\n", broken));
      }
      return (message + (edit.isEmpty() ? "" : edit.substring(1) + "\n")).equals(expected);
    }

    @Override
    public String toString() {
      return "the message\n" + expected;
    }
  }
}
