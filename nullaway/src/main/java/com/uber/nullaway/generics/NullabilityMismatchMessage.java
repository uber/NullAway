package com.uber.nullaway.generics;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Joiner;
import com.google.common.base.Verify;
import com.google.errorprone.VisitorState;
import com.google.errorprone.util.ASTHelpers;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import com.sun.tools.javac.util.ListBuffer;
import com.uber.nullaway.Config;
import com.uber.nullaway.handlers.Handler;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Renders the diagnostic for a pseudo-assignment whose source type does not have the nullness its
 * target type requires.
 *
 * <p>For {@code take(m)} with {@code m} a {@code Map<?, String>} and {@code take} requiring {@code
 * Map<? extends Object, String>}, the text reads:
 *
 * <pre>
 * incompatible nullability in type argument for K of Map -&gt; upper bound of wildcard: source has @Nullable Object where target requires Object
 *     source: Map&lt;?, String&gt;
 *                 ^
 *     target: Map&lt;? extends Object, String&gt;
 *                           ^^^^^^
 *     note: the unbounded wildcard ? in Map&lt;?, String&gt; has the upper bound of type parameter K of Map, which is @Nullable Object (JLS 5.1.10)
 * </pre>
 *
 * <p>The message is built from the positions the check itself rejected, which {@link
 * NullabilityMismatches} records while {@link CheckIdenticalNullabilityVisitor} runs, and this
 * class decides what a reader is told about them. The rules below are the contract every such
 * message follows, and a new reporter that reaches this class inherits them; a reporter that builds
 * its own message text is not bound by them.
 *
 * <h2>The vocabulary</h2>
 *
 * <p>Each line opens with a key that means the same thing wherever it appears: {@code source} is
 * the source type, {@code source supertype} the supertype of it the check compared, {@code target}
 * the target type, {@code path} where in the type one difference sits, {@code reason} why a lower
 * bound requires the source to accept a particular input type, and {@code note} a fact about a type
 * that its printed form does not show. Java constructs are named in the terms of the JLS, as {@code
 * type argument for K of Map}, {@code upper bound of wildcard}, and {@code component type}, and
 * nullness in those of JSpecify. Where there are several differences, each gets a numbered entry
 * with its own {@code path}, {@code source}, and {@code target}, five at most, and {@code and N
 * more differing positions, not listed} counts the rest. The keys of the type lines are padded to
 * one width, so the types of one message start in the same column.
 *
 * <h2>The first line</h2>
 *
 * <p>It stands alone, since a tool may show only that line: {@code incompatible nullability in},
 * the path of the first difference, {@code and N other differing positions} where there are more,
 * and then the two nodes there. It states the two nodes rather than calling the source unassignable
 * to the target, because the difference runs both ways: a type argument the source states outright
 * has to match, so {@code String} fails against {@code @Nullable String} as surely as the reverse.
 * That direction is the one a reader can misread as a false subtype claim, since every {@code
 * String} is a {@code @Nullable String}, so there the line says first that a non-wildcard type
 * argument or array component must have the same nullability in source and target. Each descent
 * into a {@code ? super} bound reverses the direction of subtyping. Where the check requires the
 * source node to be a supertype of the target node, the target side reads {@code a supertype of}
 * the target node. An invariant comparison still requires equal nullness, and a second lower-bound
 * descent restores the original subtype direction. The first listed difference under each outer
 * {@code ? super} comparison gives the input types it compares, even when the difference itself
 * lies inside an invariant type argument.
 *
 * <h2>The caret</h2>
 *
 * <p>A caret marks the smallest node whose nullness differs, {@code @Nullable String} rather than
 * the {@code Collection<@Nullable String>} around it, and it marks that node in both printed types.
 * The check compares the source viewed as the target's class, which is the source's own class or a
 * supertype of it, and the source caret goes into the type the reader wrote. Where the view is the
 * source's own class, the caret goes at the same position. Where the view is a supertype, it goes
 * only under a node the substitution carried over from the written type. Viewing an {@code
 * ArrayList<@Nullable String>} as a {@code List} carries the {@code @Nullable String} over; for
 * {@code class Sub extends Base<List<@Nullable String>>}, viewing a {@code Sub} as a {@code Base}
 * rebuilds the {@code List<@Nullable String>} from the declaration of {@code Sub}, which the
 * written type does not hold. A {@code source supertype} line appears when the listed positions
 * without written-source carets share a single top-level view and that view can mark at least one
 * of them. A node in the written type keeps its caret on the {@code source} line. Separate views,
 * such as the views for different components of an intersection, are represented by their numbered
 * paths. A node from a view below the root, as for an element of {@code List<Sub>}, has no source
 * caret unless the written type holds it. Two differences below one printed node share its caret,
 * numbered for each. A caret marks a captured wildcard or intersection as one node. Numbers follow
 * the order of the entries. A higher number can appear before a lower number on any type line.
 * Where a marked node holds another marked node, as where a supertype view puts one type argument
 * of the source at two positions, each node gets its own caret run, on one row per level of nesting
 * with the outermost row first, and its number in a row below its run. A number starts under the
 * first column of its run, and where it would run into the number before it, it goes on another row
 * below, still above the carets of the next level.
 *
 * <p>When a marked {@code ?} in the target hides an upper bound the check compared, its first
 * listed difference with a printable bound gives that bound.
 *
 * <p>A source note explains itself in the entities the message already shows. Where the source
 * wildcard is marked on a printed type, the type the reader wrote or the {@code source supertype}
 * line, the note prints the class the wildcard is a type argument of, names the type parameter the
 * wildcard takes its upper bound from, and substitutes the stated type arguments of the class and
 * its enclosing types into that bound. A written wildcard gets a note only when this bound agrees
 * with the bound the check compared. A type parameter filled by a wildcard keeps its name when the
 * comparison created a capture for it. Every other type argument whose printed form contains {@code
 * ?} or {@code <}, such as a wildcard or a parameterized type, is printed as {@code ...}, so the
 * one {@code ?} printed is the wildcard meant and a long type is not repeated.
 *
 * <p>A note ends by saying that the bound is {@code @Nullable} because the class of the compared
 * type parameter is unannotated where three things hold. The types differ at the bound itself, not
 * below it. The compared bound is {@code @Nullable} solely through NullAway's default for
 * unannotated code, which it loses where capture conversion replaces it with a type argument, as
 * for {@code B extends A}. The bound of the type parameter the note names is {@code @Nullable} the
 * same way. A bound with a nullness annotation of its own gets no such ending.
 *
 * <p>Where the wildcard is marked on neither printed type, as below the root of a supertype view,
 * the type parameter belongs to a declaration this message never prints, and the note states the
 * bound and stops.
 *
 * <p>The check takes the wildcard's bound from the type parameter at its position in the class the
 * check compared there, which is the class the target type names, not the class that holds the
 * wildcard on the printed type (#2206). For {@code Base<U extends @Nullable Object>} and {@code
 * SubL<T extends List<String>> extends Base<T>}, a {@code SubL<?>} compared with {@code Base<?
 * extends List<String>>} takes the {@code @Nullable Object} bound of {@code U}, while {@code T}
 * declares {@code List<String>}. A note would attribute the compared bound to the wildcard's own
 * type parameter, so there is a note only where its declared bound denotes the same type with the
 * same nullness at every position after substituting type arguments. A subtype with the same
 * nullness, such as {@code @Nullable List<String>} for {@code @Nullable Object}, gets no note. This
 * holds for a written and a captured wildcard alike. A note for a captured wildcard states the
 * upper bound the check compared, and names a type parameter only where the caret's position on a
 * printed type is the one the capture instantiates. In {@code Map<capture of ?, capture of ?>},
 * from a {@code List<?>} passed to {@code <T> Map<T, T> duplicate(List<T>)}, each capture
 * instantiates {@code E} of {@code List} while the caret's step is {@code K} or {@code V} of {@code
 * Map}, so the note names no type parameter. The note requires every capture in the bound to be
 * printable as a type parameter. If the bound refers to a type parameter of the capture's holder or
 * an enclosing class, the note must identify the holder. Type parameters from other classes can
 * appear by name. Where the node is one a side does not print, as with the bound an unbounded
 * wildcard leaves implicit, the caret rises to the deepest node that side does print, and for the
 * source a {@code note} says what the reader cannot see there.
 */
final class NullabilityMismatchMessage {

  private final GenericsChecks checks;
  private final Config config;
  private final Handler handler;
  private final VisitorState state;

  NullabilityMismatchMessage(
      GenericsChecks checks, Config config, Handler handler, VisitorState state) {
    this.checks = checks;
    this.config = config;
    this.handler = handler;
    this.state = state;
  }

  /**
   * How many mismatches a message lists before it says only how many more there are. Each listed
   * mismatch is a marked path, so it is at most {@link
   * GenericTypePrettyPrintingVisitor#MAX_MARKED_PATHS}.
   */
  private static final int MAX_LISTED_MISMATCHES = 5;

  /**
   * The key of the line that prints the source type, and of the source node in a numbered entry.
   */
  private static final String SOURCE_LABEL = "source";

  /** The key of the line that prints the supertype of the source type the check compared. */
  private static final String SOURCE_SUPERTYPE_LABEL = "source supertype";

  /**
   * The key of the line that prints the target type, and of the target node in a numbered entry.
   */
  private static final String TARGET_LABEL = "target";

  /**
   * The width the keys of the type lines are padded to where no viewed source is printed: the
   * length of {@link #SOURCE_LABEL} and {@link #TARGET_LABEL}, which is the same.
   */
  private static final int TYPE_LABEL_WIDTH = SOURCE_LABEL.length();

  /**
   * Called each time {@link #build} starts, or {@code null} where nobody listens. A test sets it to
   * count the messages built, since building one reruns the nullability check over both types.
   */
  @VisibleForTesting static volatile @Nullable Runnable buildListener;

  /** Receives the label of each marked type row the renderer builds. */
  @VisibleForTesting static volatile @Nullable Consumer<String> markedTypeListener;

  /**
   * Builds the diagnostic for an assignment, a return, or an argument the nullability check
   * rejected.
   *
   * @param targetType the type the pseudo-assignment assigns to
   * @param sourceType the type of the value assigned
   */
  String build(Type targetType, Type sourceType) {
    Runnable listener = buildListener;
    if (listener != null) {
      listener.run();
    }
    NullabilityMismatches recorded =
        new NullabilityMismatches(targetType, sourceType, state.getTypes(), config);
    new CheckIdenticalNullabilityVisitor(state, checks, config, handler, recorded)
        .isSubtype(targetType, sourceType);
    List<NullabilityMismatches.Mismatch> mismatches = recorded.mismatches();
    // the visitor returns false only after a reject call, and the caller saw it return false
    Verify.verify(
        !mismatches.isEmpty(),
        "the check rejected %s for %s without recording a position",
        sourceType,
        targetType);
    List<NullabilityMismatches.Mismatch> listed =
        mismatches.size() > MAX_LISTED_MISMATCHES
            ? mismatches.subList(0, MAX_LISTED_MISMATCHES)
            : mismatches;
    boolean numbered = listed.size() > 1;
    StringBuilder message = new StringBuilder(summaryLine(mismatches));
    Type viewedSource = sharedView(listed);
    // a node the check compared can be at no position of the type the reader wrote, and then the
    // view of the source the check did compare carries its caret. The view is printed only where
    // it marks a node, since that is all it is printed for
    MarkedType view =
        viewedSource == null
            ? null
            : markedTypeLines(
                SOURCE_SUPERTYPE_LABEL,
                SOURCE_SUPERTYPE_LABEL.length(),
                viewedSource,
                carets(listed, mismatch -> printedViewCaret(mismatch, viewedSource)),
                numbered);
    if (view != null && view.spans().isEmpty()) {
      view = null;
    }
    int labelWidth = view == null ? TYPE_LABEL_WIDTH : SOURCE_SUPERTYPE_LABEL.length();
    message.append(
        markedTypeLines(
                SOURCE_LABEL,
                labelWidth,
                sourceType,
                carets(listed, NullabilityMismatches.Mismatch::sourceCaret),
                numbered)
            .lines());
    Type printedView = null;
    if (view != null) {
      message.append(view.lines());
      printedView = viewedSource;
    }
    MarkedType target =
        markedTypeLines(
            TARGET_LABEL,
            labelWidth,
            targetType,
            carets(listed, NullabilityMismatches.Mismatch::targetCaret),
            numbered);
    message.append(target.lines());
    Map<Integer, String> targetBounds = targetWildcardBounds(target, listed);
    Set<NullabilityMismatches.LowerBoundComparison> explainedLowerBounds =
        Collections.newSetFromMap(new IdentityHashMap<>());
    for (int i = 0; i < listed.size(); i++) {
      message.append(
          mismatchDetail(
              listed.get(i),
              numbered ? i + 1 : 0,
              sourceType,
              printedView,
              recorded,
              targetBounds.get(i),
              explainedLowerBounds));
    }
    if (mismatches.size() > listed.size()) {
      // a numbered entry stands apart from the next, so the list stays readable, and the count
      // after the list stands apart from it in the same way
      message.append(
          String.format(
              Locale.ROOT,
              "%s\n  and %d more differing position%s, not listed",
              numbered ? "\n" : "",
              mismatches.size() - listed.size(),
              mismatches.size() - listed.size() == 1 ? "" : "s"));
    }
    return message.toString();
  }

  /**
   * The line a reader sees first, and the only one some tools show, so it stands alone: it names
   * where the first difference sits, how many other positions differ, and the pair at the first.
   */
  private String summaryLine(List<NullabilityMismatches.Mismatch> mismatches) {
    NullabilityMismatches.Mismatch first = mismatches.get(0);
    int others = mismatches.size() - 1;
    String where =
        others == 0
            ? first.path().describe()
            : String.format(
                Locale.ROOT,
                "%s and %d other differing position%s",
                first.path().describe(),
                others,
                others == 1 ? "" : "s");
    String requirement = equalityRequirement(first);
    return String.format(
        "incompatible nullability in %s: %ssource has %s where target requires %s",
        where,
        requirement == null ? "" : requirement + "; ",
        GenericsChecks.prettyTypeForError(first.sourceNode(), state),
        targetRequirement(first));
  }

  /**
   * Explains the equality requirement when the source node is less nullable than the target node.
   * In that direction the two nodes alone would suggest that the comparison should succeed. Returns
   * {@code null} where no explanation is needed.
   */
  private @Nullable String equalityRequirement(NullabilityMismatches.Mismatch mismatch) {
    if (mismatch.relation() != NullabilityMismatches.Relation.SAME
        || !checks.isNullableAnnotated(mismatch.targetNode())) {
      return null;
    }
    TypePath.Step step = mismatch.path().lastStep();
    String subject =
        step != null && step.kind() == TypePath.Step.Kind.ARRAY_ELEMENT
            ? "an array component"
            : "a non-wildcard type argument";
    return subject + " must have the same nullability in source and target";
  }

  /**
   * Names what the target requires of the source at {@code mismatch}. A subtype comparison with the
   * sides swapped names {@code a supertype of} the target node. An equality comparison or a subtype
   * comparison in the original direction names the target node itself.
   */
  private String targetRequirement(NullabilityMismatches.Mismatch mismatch) {
    String target = GenericsChecks.prettyTypeForError(mismatch.targetNode(), state);
    return mismatch.relation() == NullabilityMismatches.Relation.SUPERTYPE
        ? "a supertype of " + target
        : target;
  }

  /**
   * Returns the view of the source that every mismatch in {@code listed} without a caret in the
   * written source was compared under, or {@code null} where one of them has no view or two have
   * different ones, as the components of an intersection target do.
   */
  private @Nullable Type sharedView(List<NullabilityMismatches.Mismatch> listed) {
    Type shared = null;
    for (NullabilityMismatches.Mismatch mismatch : listed) {
      if (mismatch.sourceCaret() != null) {
        continue;
      }
      Type view = mismatch.viewedSource();
      if (view == null || (shared != null && !ASTHelpers.isSameType(shared, view, state))) {
        return null;
      }
      shared = view;
    }
    return shared;
  }

  /** Returns the caret {@code caret} gives each mismatch, in order. */
  private static List<@Nullable TypePath> carets(
      List<NullabilityMismatches.Mismatch> mismatches,
      Function<NullabilityMismatches.Mismatch, @Nullable TypePath> caret) {
    List<@Nullable TypePath> paths = new ArrayList<>();
    for (NullabilityMismatches.Mismatch mismatch : mismatches) {
      paths.add(caret.apply(mismatch));
    }
    return paths;
  }

  /**
   * Prints {@code type} on a line keyed {@code label}, padded to {@code labelWidth} so that the
   * types of one message start in the same column, with a caret run under each position in {@code
   * paths} and, where {@code numbered}, the index of each under its caret.
   *
   * <p>Pointing at the position is what naming the type variable cannot do. One type may hold
   * several arguments for identically named variables — {@code Map<List<Long>, List<Float>>} has
   * two for {@code E} of {@code List} — so a name leaves the reader to work out which occurrence is
   * meant, and even a unique name makes them map it back onto the printed type themselves.
   */
  private MarkedType markedTypeLines(
      String label, int labelWidth, Type type, List<@Nullable TypePath> paths, boolean numbered) {
    Consumer<String> listener = markedTypeListener;
    if (listener != null) {
      listener.accept(label);
    }
    String printed = type.accept(new GenericTypePrettyPrintingVisitor(state, paths), null);
    StringBuilder stripped = new StringBuilder();
    // marks nest where a marked node holds another, so each open mark waits on a stack for its end
    ArrayDeque<OpenMark> open = new ArrayDeque<>();
    List<MarkSpan> spans = new ArrayList<>();
    int i = 0;
    while (i < printed.length()) {
      char c = printed.charAt(i);
      if (c == GenericTypePrettyPrintingVisitor.MARK_START) {
        // one node may carry several indices, where two mismatches share its caret
        List<Integer> indices = new ArrayList<>();
        i++;
        while (i < printed.length()
            && printed.charAt(i) != GenericTypePrettyPrintingVisitor.MARK_TEXT) {
          indices.add(printed.charAt(i) - '0' + 1);
          i++;
        }
        // the loop's own i++ steps over MARK_TEXT
        open.push(new OpenMark(stripped.length(), indices));
      } else if (c == GenericTypePrettyPrintingVisitor.MARK_END) {
        // the printer closes every mark it opens, inside the mark around it
        OpenMark mark = open.pop();
        boolean bareWildcard =
            stripped.length() == mark.start() + 1 && stripped.charAt(mark.start()) == '?';
        spans.add(
            new MarkSpan(
                mark.start(), stripped.length(), open.size(), mark.indices(), bareWildcard));
      } else {
        stripped.append(c);
      }
      i++;
    }
    // each depth of nesting, outermost first, gets a caret row and, where numbered, number rows
    // under it, so a node marked inside a marked node still gets a run of its own. A label goes on
    // the first number row of its depth that leaves a space before it, so two labels never run
    // together, and a depth's number rows all come before the next depth's caret row
    spans.sort(Comparator.comparingInt(MarkSpan::depth).thenComparingInt(MarkSpan::start));
    List<StringBuilder> rows = new ArrayList<>();
    StringBuilder carets = new StringBuilder();
    List<StringBuilder> numberRows = new ArrayList<>();
    int depth = -1;
    for (MarkSpan span : spans) {
      if (span.depth() != depth) {
        addDepthRows(rows, carets, numberRows, numbered);
        depth = span.depth();
        carets = new StringBuilder();
        numberRows = new ArrayList<>();
      }
      padTo(carets, span.start()).append("^".repeat(Math.max(span.end() - span.start(), 1)));
      StringBuilder numbers = null;
      for (StringBuilder row : numberRows) {
        if (row.length() < span.start()) {
          numbers = row;
          break;
        }
      }
      if (numbers == null) {
        numbers = new StringBuilder();
        numberRows.add(numbers);
      }
      padTo(numbers, span.start()).append(Joiner.on(',').join(span.indices()));
    }
    addDepthRows(rows, carets, numberRows, numbered);
    String prefix = "  " + padTo(new StringBuilder(label + ":"), labelWidth + 1) + " ";
    String line = "\n" + prefix + stripped;
    for (StringBuilder row : rows) {
      line += "\n" + " ".repeat(prefix.length()) + row;
    }
    return new MarkedType(line, spans);
  }

  /**
   * Adds the rows of one depth of nesting to {@code rows}: its caret row and, where {@code
   * numbered}, its number rows. Adds nothing where the depth has no caret.
   */
  private static void addDepthRows(
      List<StringBuilder> rows,
      StringBuilder carets,
      List<StringBuilder> numberRows,
      boolean numbered) {
    if (carets.length() == 0) {
      return;
    }
    rows.add(carets);
    if (numbered) {
      rows.addAll(numberRows);
    }
  }

  /** A mark whose start the parse has passed and whose end it has not reached yet. */
  private record OpenMark(int start, List<Integer> indices) {}

  /**
   * The columns of one marked node in the printed type, from {@code start} to {@code end}, the
   * number of marked nodes around it, and the one-based numbers of the mismatches it marks.
   */
  private record MarkSpan(
      int start, int end, int depth, List<Integer> indices, boolean bareWildcard) {}

  /** The rendered type lines and the marked spans they show. */
  private record MarkedType(String lines, List<MarkSpan> spans) {}

  /**
   * Maps the first listed mismatch with a printable upper bound at each target wildcard to its
   * bound.
   */
  private Map<Integer, String> targetWildcardBounds(
      MarkedType target, List<NullabilityMismatches.Mismatch> listed) {
    Map<Integer, String> bounds = new HashMap<>();
    for (MarkSpan span : target.spans()) {
      for (int number : span.indices()) {
        int index = number - 1;
        Type bound = listed.get(index).targetHiddenBound();
        if (bound != null && span.bareWildcard()) {
          String printed = printedCapturedBound(bound, null, null);
          if (printed != null) {
            bounds.put(index, printed);
            break;
          }
        }
      }
    }
    return bounds;
  }

  /** Pads {@code line} with spaces up to {@code column}, so the next run starts there. */
  private static StringBuilder padTo(StringBuilder line, int column) {
    if (line.length() < column) {
      line.append(" ".repeat(column - line.length()));
    }
    return line;
  }

  /**
   * Returns where {@code mismatch} is marked on the {@code source supertype} line that prints
   * {@code printedView}, or {@code null} where it is not marked there. A mismatch with a caret in
   * the written source is marked on the {@code source} line only, so each mismatch is marked on one
   * source line, and its note describes the node marked there.
   */
  private @Nullable TypePath printedViewCaret(
      NullabilityMismatches.Mismatch mismatch, @Nullable Type printedView) {
    Type view = mismatch.viewedSource();
    return mismatch.sourceCaret() == null
            && printedView != null
            && view != null
            && ASTHelpers.isSameType(view, printedView, state)
        ? mismatch.viewCaret()
        : null;
  }

  /**
   * Returns the lines that describe one mismatch below the two types: for a numbered entry its
   * position and the pair the first line names only for the first entry, and for any mismatch the
   * applicable wildcard notes and lower-bound explanation.
   *
   * @param sourceType the source type the {@code source} line prints
   * @param printedView the view of the source the {@code source supertype} line prints, or {@code
   *     null} where no such line is printed
   */
  private String mismatchDetail(
      NullabilityMismatches.Mismatch mismatch,
      int number,
      Type sourceType,
      @Nullable Type printedView,
      NullabilityMismatches recorded,
      @Nullable String targetBound,
      Set<NullabilityMismatches.LowerBoundComparison> explainedLowerBounds) {
    String header = number == 0 ? "  " : "  " + number + ". ";
    String body = " ".repeat(header.length());
    StringBuilder detail = new StringBuilder();
    if (number != 0) {
      detail.append("\n\n").append(header).append("path: ").append(mismatch.path().describe());
      detail.append("\n").append(body).append(SOURCE_LABEL).append(": ");
      detail.append(GenericsChecks.prettyTypeForError(mismatch.sourceNode(), state));
      detail.append("\n").append(body).append(TARGET_LABEL).append(": ");
      detail.append(targetRequirement(mismatch));
      String requirement = equalityRequirement(mismatch);
      if (requirement != null) {
        detail.append(" (").append(requirement).append(')');
      }
    }
    String note = boundOriginNote(mismatch, sourceType, printedView, recorded);
    if (note != null) {
      detail.append("\n").append(body).append("note: ").append(note);
    }
    if (targetBound != null) {
      detail
          .append("\n")
          .append(body)
          .append("note: for the marked ? in the target, NullAway uses the upper bound ")
          .append(targetBound);
    }
    var lowerBound = mismatch.lowerBound();
    if (lowerBound != null && explainedLowerBounds.add(lowerBound)) {
      detail
          .append("\n")
          .append(body)
          .append("reason: the target's ? super bound allows ")
          .append(GenericsChecks.prettyTypeForError(lowerBound.targetInput(), state))
          .append(" as input here. The source only guarantees it can accept ")
          .append(GenericsChecks.prettyTypeForError(lowerBound.sourceInput(), state))
          .append('.');
    }
    return detail.toString();
  }

  /**
   * Says what upper bound the source wildcard has and, where the message prints the type parameter
   * it comes from, names that parameter; returns {@code null} where the printed node is not a
   * wildcard, its bound is written out, the check compared no bound below it, the wildcard's own
   * type parameter declares a different bound (#2206), the rendered bound of a written wildcard
   * differs from the compared bound, or {@link #printedCapturedBound} cannot render the bound of a
   * capture.
   *
   * <p>A wildcard with no explicit upper bound and a captured one both take a bound the printed
   * type does not state, and a reader who is not told what it is reads the two bounds as a
   * contradiction. Both kinds take the same decision of where the bound comes from: the type
   * parameter at the wildcard's position on the printed type that marks it, which for a capture
   * must also be the one the capture instantiates. Where the class's default explains the
   * difference, as {@link #boundOrigin} decides, the note says that the bound is {@code @Nullable}
   * because the class is unannotated: that is the one thing about the situation a reader can go and
   * change. Unannotated is NullAway's own sense of the word: a class outside {@code @NullMarked}
   * code, and also one the configuration names as unannotated.
   */
  private @Nullable String boundOriginNote(
      NullabilityMismatches.Mismatch mismatch,
      Type sourceType,
      @Nullable Type printedView,
      NullabilityMismatches recorded) {
    // the node the caret sits on, not the one that differs: the note answers a reader who is
    // looking at a wildcard and reading that the source has a bound the wildcard does not print
    Type printedNode = mismatch.sourcePrintedNode();
    Type.WildcardType wildcard = GenericsUtils.asWildcard(printedNode);
    // the note states the bound the check compared, so it has nothing to say where the check did
    // not go below the wildcard
    NullabilityMismatches.HiddenBound hidden = mismatch.sourceHiddenBound();
    if (wildcard == null || hidden == null) {
      return null;
    }
    // the step that reached the wildcard in the printed type that marks it names the type parameter
    // it instantiates there; javac's own link, WildcardType.bound, names a type parameter of
    // whatever supertype the wildcard was last substituted into, which an unrelated earlier
    // statement can change
    TypePath caret = mismatch.sourceCaret();
    Type printed = sourceType;
    if (caret == null) {
      caret = printedViewCaret(mismatch, printedView);
      printed = printedView;
    }
    TypePath.Step reachingStep = caret == null ? null : caret.lastStep();
    // the class the wildcard is a type argument of, printed so the reader can find that ?
    PrintedHolder holder = null;
    if (printed != null
        && caret != null
        && reachingStep != null
        && reachingStep.kind() == TypePath.Step.Kind.TYPE_ARGUMENT
        && nodeAt(printed, Objects.requireNonNull(caret.parent()).steps())
            instanceof Type.ClassType holderClass) {
      holder =
          new PrintedHolder(
              holderClass,
              reachingStep.index(),
              reachingStep.formal(),
              boundWithStatedArgumentsSubstituted(holderClass, reachingStep.index()));
    }
    // compared: the type parameter whose bound the check compared, recorded where it compared it.
    // own: the wildcard's own type parameter, the one at its position on the printed type that
    // marks it, or, where no printed type does, the one javac links the wildcard to
    Type.TypeVar compared = hidden.formal();
    Type.TypeVar own = holder != null && holder.formal() != null ? holder.formal() : wildcard.bound;
    if (own != null && compared != null && !boundsAgree(own, compared)) {
      // the note would attribute the compared bound to a type parameter that declares another
      // (#2206)
      return null;
    }
    BoundOrigin origin =
        compared == null ? null : boundOrigin(holder, compared, wildcard, printedNode, hidden);
    if (printedNode instanceof Type.CapturedType) {
      return capturedWildcardNote(
          wildcard, holder == null ? null : holder.type(), origin, hidden.bound());
    }
    if (wildcard.kind == BoundKind.EXTENDS) {
      return null; // diff-coverage: ignore -- a caret goes below a written bound
    }
    // ? has an upper bound, Object as the JLS writes it (4.5.1), and ? super X has none of its
    // own; capture conversion gives both the bound of the type parameter (5.1.10)
    boolean unbounded = wildcard.kind == BoundKind.UNBOUND;
    String source =
        unbounded
            ? "the unbounded wildcard ?"
            : "the wildcard ? super " + GenericsChecks.prettyTypeForError(wildcard.type, state);
    String hasBound =
        unbounded ? " has the upper bound" : " has no upper bound of its own; its upper bound is";
    if (origin == null) {
      // no type parameter this message prints stands behind the bound: the wildcard sits at no
      // position of a printed type, as below the root of a supertype view (#2197), or the variable
      // it instantiates has no named owner. The note says what the bound is and leaves where it
      // came from alone. "in the source" tells it from a wildcard of the target; below the root the
      // ? itself is in a declaration this message does not print
      Type upperBound = hidden.bound();
      if (printsTypeVariable(upperBound, Type.CapturedType.class::isInstance)) {
        return null;
      }
      return String.format(
          "%s in the source%s %s (JLS 5.1.10)",
          source, hasBound, GenericsChecks.prettyTypeForError(upperBound, state));
    }
    if (!new BoundTypeComparison(recorded)
        .matches(origin.holder().declaredBound(), hidden.bound())) {
      return null;
    }
    return String.format(
        "%s in %s%s %s type parameter %s, which is %s (JLS 5.1.10)%s",
        source,
        withOtherTypeArgumentsElided(origin.holder().type(), origin.holder().index()),
        hasBound,
        unbounded ? "of" : "the bound of",
        origin.named(),
        GenericsChecks.prettyTypeForError(origin.holder().declaredBound(), state),
        origin.unannotatedEnding());
  }

  /**
   * A printed class type that holds the source wildcard as a type argument.
   *
   * @param type the printed class type
   * @param index the position of the wildcard among the type arguments of {@code type}
   * @param formal the type parameter at {@code index}, where the caret's step records it
   * @param declaredBound the upper bound the type parameter at {@code index} declares, with the
   *     type arguments of {@code type} that are neither wildcards nor captures substituted
   */
  private record PrintedHolder(
      Type.ClassType type, int index, Type.@Nullable TypeVar formal, Type declaredBound) {}

  /**
   * The type parameter a note names as where the source wildcard takes its upper bound from.
   *
   * @param holder the printed class type that holds the wildcard at that type parameter's position
   * @param formal the type parameter
   * @param owner the class of {@code formal}
   * @param unannotatedClass the class of the type parameter whose bound the check compared, where
   *     NullAway's default for unannotated code explains the difference, as {@link #boundOrigin}
   *     decides; {@code null} otherwise
   */
  private record BoundOrigin(
      PrintedHolder holder,
      Type.TypeVar formal,
      Symbol.ClassSymbol owner,
      Symbol.@Nullable ClassSymbol unannotatedClass) {

    /** Names the type parameter as {@code T of Map}. */
    String named() {
      return formal.tsym.getSimpleName() + " of " + owner.getSimpleName();
    }

    /**
     * Returns the ending a note takes where {@link #unannotatedClass} is set, or an empty string.
     */
    String unannotatedEnding() {
      return unannotatedClass == null
          ? ""
          : String.format(
              "; the bound is @Nullable because %s is unannotated",
              unannotatedClass.getSimpleName());
    }
  }

  /**
   * Returns the type parameter of {@code holder} that the source wildcard takes its upper bound
   * from, or {@code null} where no type parameter the message prints is that one: {@code holder} is
   * {@code null}, its step records no type parameter, the type parameter has no named class, or
   * {@code printedNode} is a capture that does not instantiate the type parameter at the caret's
   * position, because javac records no type parameter for its wildcard or records another one.
   *
   * <p>The type parameter carries the class of {@code compared} as the class to call unannotated
   * where three things hold: the types differ at {@code hidden.bound()} itself, not below it; that
   * bound keeps the class {@code compared} declares, so capture conversion did not replace it; and
   * both it and the declared bound of the named type parameter are {@code @Nullable} solely through
   * the annotation NullAway adds for unannotated code.
   *
   * @param compared the type parameter whose bound the check compared for the wildcard, which the
   *     caller has found to declare the bound the type parameter of {@code holder} declares
   * @param printedNode the wildcard or capture under the caret
   * @param wildcard {@code printedNode} as a wildcard, the captured one for a capture
   * @param hidden the bound the check compared for the wildcard, and the steps from it to the node
   *     where the two types differ
   */
  private @Nullable BoundOrigin boundOrigin(
      @Nullable PrintedHolder holder,
      Type.TypeVar compared,
      Type.WildcardType wildcard,
      Type printedNode,
      NullabilityMismatches.HiddenBound hidden) {
    if (holder == null) {
      return null;
    }
    Type.TypeVar formal = holder.formal();
    Symbol.ClassSymbol owner = typeVariableOwner(formal);
    if (formal == null || owner == null) {
      return null;
    }
    // a capture made elsewhere can stand at this position, as where duplicate(List<T>) substitutes
    // a capture of List<?> for K of Map. WildcardType.bound names the type parameter the wildcard
    // was last substituted for, which need not be the one at this position, so it only confirms
    // the caret's type parameter and never names one by itself
    Type.TypeVar instantiated = wildcard.bound;
    if (printedNode instanceof Type.CapturedType
        && (instantiated == null || !instantiated.tsym.equals(formal.tsym))) {
      return null;
    }
    // the ending says why the compared bound is @Nullable, so that @Nullable has to be the one
    // NullAway adds for unannotated code, both on the bound the check compared and on the bound of
    // the type parameter the note names. NullAway adds that default only to a bound that keeps the
    // class its type parameter declares; a bound capture conversion replaced, as B extends A with
    // A instantiated, takes its nullness from the type argument, written or inferred. That default
    // sits on the bound itself, so it explains the mismatch only where the types differ there
    Type comparedBound = hidden.bound();
    Symbol.ClassSymbol comparedClass = typeVariableOwner(compared);
    boolean unannotated =
        comparedClass != null
            && hidden.steps().isRoot()
            && GenericsUtils.fromUnannotatedMethodOrClass(compared.tsym, config, handler, state)
            && comparedBound.tsym.equals(compared.getUpperBound().tsym)
            && GenericsUtils.hasSyntheticNullable(comparedBound, state)
            && GenericsUtils.hasSyntheticNullable(
                GenericsUtils.declaredUpperBound(formal, state, config, handler), state);
    return new BoundOrigin(holder, formal, owner, unannotated ? comparedClass : null);
  }

  /**
   * Whether {@code named}, the type parameter a note would name, declares the bound the check
   * compared for {@code compared}. The declaration and nullness of each node must agree. Where the
   * class of {@code named} extends the class of {@code compared}, the latter's type parameters and
   * those of its enclosing types are replaced by the corresponding supertype arguments, as {@code
   * SubSelf<U extends Comparable<U>> extends Self<U>} passes {@code U} for the {@code T} of {@code
   * Self<T extends Comparable<T>>}.
   */
  private boolean boundsAgree(Type.TypeVar named, Type.TypeVar compared) {
    if (named.tsym.equals(compared.tsym)) {
      return true;
    }
    Types types = state.getTypes();
    Type namedBound = GenericsUtils.declaredUpperBound(named, state, config, handler);
    Type comparedBound = GenericsUtils.declaredUpperBound(compared, state, config, handler);
    if (compared.tsym.owner instanceof Symbol.ClassSymbol comparedClass
        && named.tsym.owner instanceof Symbol.ClassSymbol namedClass) {
      Type passed = TypeSubstitutionUtils.asSuper(types, namedClass.type, comparedClass, config);
      if (passed != null) {
        comparedBound = substituteStatedArguments(comparedBound, passed);
      }
    }
    return new BoundTypeComparison(null).matches(namedBound, comparedBound);
  }

  /**
   * Compares bound structure, declaration identity, and nullness without expanding type variables.
   */
  private final class BoundTypeComparison {
    private final @Nullable NullabilityMismatches recorded;
    private final IdentityHashMap<Type, Set<Type>> visited = new IdentityHashMap<>();
    private final Set<Symbol.TypeSymbol> checkedProjections = new HashSet<>();

    private BoundTypeComparison(@Nullable NullabilityMismatches recorded) {
      this.recorded = recorded;
    }

    /**
     * Checks that {@code declared} denotes {@code compared}. A capture created by this comparison
     * can stand for the declared parameter it instantiates. An explicit non-null use distinguishes
     * uses of the same type variable when its upper bound permits nullable instantiations.
     */
    @SuppressWarnings({"ReferenceEquality", "TypeEquals"}) // deliberate reference equality check
    private boolean matches(Type declared, Type compared) {
      if (declared == compared) {
        return true;
      }
      if (!visited
          .computeIfAbsent(declared, unused -> Collections.newSetFromMap(new IdentityHashMap<>()))
          .add(compared)) {
        return true;
      }
      if (declared.getTag() != compared.getTag()
          || checks.isNullableAnnotated(declared) != checks.isNullableAnnotated(compared)) {
        return false;
      }
      if (declared instanceof Type.IntersectionClassType intersection) {
        return compared instanceof Type.IntersectionClassType other
            && matchesIntersection(intersection, other);
      }
      if (compared instanceof Type.IntersectionClassType
          || !Objects.equals(declared.tsym, comparedDeclaration(declared, compared))) {
        return false;
      }
      if (declared instanceof Type.TypeVar variable
          && GenericsUtils.isAnnotatedAsNonNull(declared, config)
              != GenericsUtils.isAnnotatedAsNonNull(compared, config)
          && checkedProjections.add(variable.tsym)
          && GenericsUtils.upperBoundIsNullable(variable.asElement(), config, handler, state)) {
        return false;
      }
      if (declared instanceof Type.ArrayType array && compared instanceof Type.ArrayType other) {
        return matches(array.elemtype, other.elemtype);
      }
      if (declared instanceof Type.WildcardType wildcard
          && compared instanceof Type.WildcardType other) {
        return wildcard.kind == other.kind
            && (wildcard.kind == BoundKind.UNBOUND || matches(wildcard.type, other.type));
      }
      if (declared instanceof Type.ClassType classType
          && compared instanceof Type.ClassType other) {
        Iterator<Type> arguments = classType.getTypeArguments().iterator();
        Iterator<Type> otherArguments = other.getTypeArguments().iterator();
        while (arguments.hasNext() && otherArguments.hasNext()) {
          if (!matches(arguments.next(), otherArguments.next())) {
            return false;
          }
        }
        return !arguments.hasNext()
            && !otherArguments.hasNext()
            && matches(classType.getEnclosingType(), other.getEnclosingType());
      }
      return true;
    }

    /** Resolves a recorded capture to its declaration when the note uses a type parameter. */
    private Symbol.@Nullable TypeSymbol comparedDeclaration(Type declared, Type compared) {
      if (recorded != null
          && declared instanceof Type.TypeVar
          && !(declared instanceof Type.CapturedType)
          && compared instanceof Type.CapturedType capture) {
        Type.TypeVar formal = recorded.formalOfCapture(capture);
        if (formal != null) {
          return formal.tsym;
        }
      }
      return compared.tsym;
    }

    /** Matches intersection components by declaration, independent of their order. */
    private boolean matchesIntersection(
        Type.IntersectionClassType declared, Type.IntersectionClassType compared) {
      IdentityHashMap<Symbol.TypeSymbol, Type> components = new IdentityHashMap<>();
      for (Type component : declared.getExplicitComponents()) {
        components.put(component.tsym, component);
      }
      for (Type component : compared.getExplicitComponents()) {
        Type counterpart = components.remove(component.tsym);
        if (counterpart == null || !matches(counterpart, component)) {
          return false;
        }
      }
      return components.isEmpty();
    }
  }

  /**
   * Returns the note for a captured wildcard. It states the compared upper bound and identifies the
   * type parameter when {@code origin} names one. Returns {@code null} if {@link
   * #printedCapturedBound} cannot render the bound.
   *
   * <p>The bound of a capture refers to the captures the class holds as its type arguments, its own
   * included where the type parameter's bound refers to it, as in {@code Self<T extends
   * Comparable<T>>}. Each capture among the type arguments of {@code holder} is printed as the type
   * parameter it instantiates.
   *
   * @param wildcard the wildcard the capture was made from
   * @param holder the printed class type that holds the capture as a type argument, or {@code null}
   *     where the wildcard sits at no position of a printed type
   * @param origin the type parameter the capture takes its bound from, or {@code null} where the
   *     message prints none
   * @param comparedBound the upper bound of the capture the check compared
   */
  private @Nullable String capturedWildcardNote(
      Type.WildcardType wildcard,
      Type.@Nullable ClassType holder,
      @Nullable BoundOrigin origin,
      Type comparedBound) {
    String captured = "capture of " + GenericsChecks.prettyTypeForError(wildcard, state);
    String bound =
        printedCapturedBound(comparedBound, holder, origin == null ? null : origin.owner());
    if (bound == null) {
      return null;
    }
    return origin == null
        ? String.format(
            "%s is a captured wildcard whose upper bound is %s (JLS 5.1.10)", captured, bound)
        : String.format(
            "%s is the captured type argument for %s, whose upper bound is %s (JLS 5.1.10)%s",
            captured, origin.named(), bound, origin.unannotatedEnding());
  }

  /**
   * Returns {@code bound} printed with each capture among the type arguments of {@code holder}
   * replaced by the type parameter it instantiates, or {@code null} where the result still prints a
   * capture, or prints a type parameter of {@code holder}'s class or of a class enclosing it while
   * {@code namedClass} is another class or {@code null}.
   *
   * @param holder the printed class type whose captures are replaced, or {@code null} for none
   * @param namedClass the class the note names, or {@code null} where it names none
   */
  private @Nullable String printedCapturedBound(
      Type bound, Type.@Nullable ClassType holder, Symbol.@Nullable ClassSymbol namedClass) {
    Type printed = bound;
    if (holder != null) {
      ListBuffer<Type> from = new ListBuffer<>();
      ListBuffer<Type> to = new ListBuffer<>();
      Iterator<Type> formal = holder.tsym.type.getTypeArguments().iterator();
      for (Type argument : holder.getTypeArguments()) {
        Type parameter = formal.next();
        if (argument instanceof Type.CapturedType) {
          from.append(argument);
          to.append(parameter);
        }
      }
      // Types.subst finds a capture by identity, ignoring its annotations, and does not descend
      // into its bound
      printed =
          TypeSubstitutionUtils.subst(state.getTypes(), bound, from.toList(), to.toList(), config);
      Symbol holderClass = holder.tsym;
      if (!holderClass.equals(namedClass)
          && printsTypeVariable(
              printed,
              t ->
                  !(t instanceof Type.CapturedType)
                      && t.tsym.owner instanceof Symbol.ClassSymbol declaring
                      && holderClass.isEnclosedBy(declaring))) {
        return null;
      }
    }
    if (printsTypeVariable(printed, Type.CapturedType.class::isInstance)) {
      return null;
    }
    return GenericsChecks.prettyTypeForError(printed, state);
  }

  /**
   * Returns whether {@code type} prints a type variable for which {@code matches} holds, a capture
   * included. A type variable prints as its name, so its bounds are not searched.
   */
  private static boolean printsTypeVariable(Type type, Predicate<Type.TypeVar> matches) {
    return type.accept(
        new Types.DefaultTypeVisitor<Boolean, @Nullable Void>() {
          @Override
          public Boolean visitClassType(Type.ClassType t, @Nullable Void unused) {
            if (t instanceof Type.IntersectionClassType intersection) {
              return anyPrints(intersection.getComponents());
            }
            return anyPrints(t.getTypeArguments()) || t.getEnclosingType().accept(this, null);
          }

          private boolean anyPrints(List<? extends Type> types) {
            for (Type component : types) {
              if (component.accept(this, null)) {
                return true;
              }
            }
            return false;
          }

          @Override
          public Boolean visitWildcardType(Type.WildcardType t, @Nullable Void unused) {
            return t.type.accept(this, null);
          }

          @Override
          public Boolean visitArrayType(Type.ArrayType t, @Nullable Void unused) {
            return t.elemtype.accept(this, null);
          }

          @Override
          public Boolean visitTypeVar(Type.TypeVar t, @Nullable Void unused) {
            return matches.test(t);
          }

          @Override
          public Boolean visitCapturedType(Type.CapturedType t, @Nullable Void unused) {
            return matches.test(t);
          }

          @Override
          public Boolean visitType(Type t, @Nullable Void unused) {
            return false;
          }
        },
        null);
  }

  /**
   * Returns the declared upper bound at {@code index} with the stated arguments of {@code holder}
   * and its enclosing types substituted.
   */
  private Type boundWithStatedArgumentsSubstituted(Type.ClassType holder, int index) {
    Type declared =
        GenericsUtils.declaredUpperBound(
            (Type.TypeVar) holder.tsym.type.getTypeArguments().get(index), state, config, handler);
    return substituteStatedArguments(declared, holder);
  }

  /**
   * Substitutes the non-wildcard, non-capture type arguments of {@code holder} and its enclosing
   * types into {@code bound}. Pairs arguments with their own declaration at each level.
   */
  private Type substituteStatedArguments(Type bound, Type holder) {
    ListBuffer<Type> from = new ListBuffer<>();
    ListBuffer<Type> to = new ListBuffer<>();
    for (Type level = holder;
        level instanceof Type.ClassType classType;
        level = classType.getEnclosingType()) {
      Iterator<Type> arguments = classType.getTypeArguments().iterator();
      Iterator<Type> formals = classType.tsym.type.getTypeArguments().iterator();
      while (arguments.hasNext() && formals.hasNext()) {
        Type argument = arguments.next();
        Type formal = formals.next();
        if (GenericsUtils.asWildcard(argument) == null
            && !(argument instanceof Type.CapturedType)) {
          from.append(formal);
          to.append(argument);
        }
      }
    }
    return from.isEmpty()
        ? bound
        : TypeSubstitutionUtils.subst(state.getTypes(), bound, from.toList(), to.toList(), config);
  }

  /**
   * Returns the node of {@code root} that {@code steps} reach, or {@code null} where one of them
   * finds no such node.
   */
  private static @Nullable Type nodeAt(Type root, List<TypePath.Step> steps) {
    Type node = root;
    for (TypePath.Step step : steps) {
      node = TypePath.childAt(node, step.kind(), step.index());
      if (node == null) {
        return null; // diff-coverage: ignore -- the path was recorded on this type
      }
    }
    return node;
  }

  /**
   * Prints {@code holder} with its type argument at {@code index} in full, and as {@code ...} every
   * other type argument whose printed form contains {@code ?} or {@code <}, such as a wildcard or a
   * parameterized type, as {@code BiFunction<String, ?, ...>}. So the one {@code ?} printed is the
   * wildcard a note means, and a long type the {@code source} line already prints is not repeated.
   */
  private String withOtherTypeArgumentsElided(Type.ClassType holder, int index) {
    List<String> printed = new ArrayList<>();
    for (Type typeArgument : holder.getTypeArguments()) {
      String argument = GenericsChecks.prettyTypeForError(typeArgument, state);
      printed.add(
          printed.size() == index || (argument.indexOf('<') < 0 && argument.indexOf('?') < 0)
              ? argument
              : "...");
    }
    return holder.tsym.getSimpleName() + "<" + String.join(", ", printed) + ">";
  }

  /** Returns the named class declaring {@code typeVariable}, or {@code null} if there is none. */
  private static Symbol.@Nullable ClassSymbol typeVariableOwner(
      Type.@Nullable TypeVar typeVariable) {
    if (typeVariable == null
        || !(typeVariable.tsym.owner instanceof Symbol.ClassSymbol owner)
        || owner.getSimpleName().isEmpty()) {
      return null;
    }
    return owner;
  }
}
