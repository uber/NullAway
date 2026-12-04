package com.uber.nullaway.generics;

import static com.uber.nullaway.NullabilityUtil.castToNonNull;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.base.Equivalence;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import com.uber.nullaway.Config;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Records each position where {@link CheckIdenticalNullabilityVisitor} rejects the nullness of a
 * source type, so that a diagnostic names the positions the check itself rejected.
 *
 * <p>The visitor records the descents leading to rejections and the nodes it rejected. A cached
 * comparison can have more than one incoming descent. The recorder follows distinct tracking states
 * into the printed types and counts a shared rejection once per set of caret positions and
 * comparison direction.
 *
 * <p>Each side is followed in two ways. The steps the check took name the position for the {@code
 * path} line, in the classes it compared. The type the reader wrote is where a caret goes, and the
 * check does not always compare that type: it views a source {@code ArrayList<@Nullable String>} as
 * the {@code List<@Nullable String>} a target {@code List<String>} names. So every step is also
 * followed in the written type. Where the written node is what the check compared, the step is
 * followed by position. Where the check views a written class as a supertype, the step is followed
 * in the supertype the class declares, until that reaches one of the class's own type variables:
 * the view holds the written type argument for that variable there, as {@code ArrayList<E>} hands
 * {@code List} its {@code E}, and the step goes on by position in that argument. A node the
 * declaration writes itself, such as the {@code List<@Nullable String>} in {@code Sub extends
 * Base<List<@Nullable String>>} or the {@code Sub} in {@code Sub implements Base<Sub>}, sits
 * nowhere in the written type and gets no caret there.
 */
final class NullabilityMismatches {

  /** Receives the declarations of each supertype view computed during projection. */
  @VisibleForTesting
  static volatile @Nullable BiConsumer<Symbol.TypeSymbol, Symbol.ClassSymbol> declaredViewListener;

  /** What the check required of the source node at a rejected position. */
  enum Relation {
    /** The same nullness as the target node, as for a type argument the source states outright. */
    SAME,
    /** A subtype of the target node, as under an upper bound or for the element of an array. */
    SUBTYPE,
    /**
     * A supertype of the target node, where lower-bound descents put the subtype comparison in the
     * reverse direction. These descents preserve equality comparisons.
     */
    SUPERTYPE;

    /** Returns the relation with the two sides swapped. */
    Relation swapped() {
      return switch (this) {
        case SAME -> SAME;
        case SUBTYPE -> SUPERTYPE;
        case SUPERTYPE -> SUBTYPE; // diff-coverage: ignore -- only SAME and SUBTYPE are rejected
      };
    }
  }

  /**
   * One position where the check rejected the nullness of the source.
   *
   * @param relation what the check required of the source node
   * @param path the steps the check took into the target, which the {@code path} line names
   * @param targetNode the node the target has there
   * @param sourceNode the node the source has there
   * @param targetCaret where the target's caret goes, or {@code null} where the target gets none
   * @param sourceCaret where the source's caret goes in the source as written, or {@code null}
   *     where the node the check compared sits nowhere in that type
   * @param viewedSource the source viewed as the class the target names at the root, where the
   *     check compared that view rather than the written source, or {@code null}
   * @param viewCaret where the source's caret goes in {@code viewedSource}, or {@code null}
   * @param sourcePrintedNode the deepest node of the compared source a printer shows, which is the
   *     node under {@code sourceCaret} or {@code viewCaret} where there is one. It is the wildcard
   *     itself where the node at fault lies below a bound the wildcard leaves implicit
   * @param targetHiddenBound the compared upper bound hidden by the target caret, or {@code null}
   *     where the comparison followed only explicit target types
   * @param sourceHiddenBound the upper bound the check compared for the wildcard {@code
   *     sourcePrintedNode} and the steps it took into that bound, where the printer does not show
   *     that bound; {@code null} otherwise
   * @param lowerBound the outermost lower-bound comparison containing this difference, if any
   */
  record Mismatch(
      Relation relation,
      TypePath path,
      Type targetNode,
      Type sourceNode,
      @Nullable TypePath targetCaret,
      @Nullable TypePath sourceCaret,
      @Nullable Type viewedSource,
      @Nullable TypePath viewCaret,
      Type sourcePrintedNode,
      @Nullable Type targetHiddenBound,
      @Nullable HiddenBound sourceHiddenBound,
      @Nullable LowerBoundComparison lowerBound) {}

  /**
   * The input types compared for {@code ? super}: values of the target lower bound must fit the
   * source lower bound, or the source type argument itself when it is concrete.
   */
  record LowerBoundComparison(Type targetInput, Type sourceInput) {}

  /**
   * The upper bound the check compared below a wildcard whose bound the printer does not show, and
   * the steps the comparison took from that bound to the node it stands at.
   *
   * @param bound the upper bound, as the check compared it
   * @param steps the steps from {@code bound}, named for the classes compared
   * @param formal the type parameter whose declared bound the check took for the wildcard: the one
   *     at the wildcard's position in the class the check compared there. {@code null} where the
   *     check reached the wildcard by another step than into a type argument, and so took the bound
   *     from the type parameter javac links the wildcard to
   */
  record HiddenBound(Type bound, TypePath steps, Type.@Nullable TypeVar formal) {}

  /**
   * The written type a comparison is followed in, and how far it could be followed.
   *
   * <p>{@code LOCATED}: {@code node} sits at {@code path} and the printer shows it. {@code HIDDEN}:
   * the wildcard at {@code path} hides the upper bound {@code node} that the check compared. The
   * caret stays on that wildcard for differences anywhere in the bound. {@code DECLARED}: the check
   * views {@code node}, the written class at {@code path}, as a supertype, and the comparison
   * stands at {@code declared} in the supertype that class declares; a view of a class inside that
   * supertype goes on in that class's own supertype, and a comparison that goes on below a type
   * variable of the written class goes on from the type argument written for it, as a {@code
   * LOCATED} track. {@code LOST}: the comparison reached a node the written type does not hold.
   *
   * @param declared the node of the declared supertype where the comparison stands, for {@code
   *     DECLARED} only
   */
  private record Track(State state, Type node, TypePath path, @Nullable Type declared) {

    enum State {
      LOCATED,
      HIDDEN,
      DECLARED,
      LOST
    }

    static Track located(Type node, TypePath path) {
      return new Track(State.LOCATED, node, path, null);
    }

    /** Returns the track where the comparison leaves the written type at {@code track}. */
    static Track lost(Track track) {
      return new Track(State.LOST, track.node(), track.path(), null);
    }

    /** Returns where a caret goes for this track, or {@code null} where it gets none. */
    @Nullable TypePath caret() {
      return state == State.LOCATED || state == State.HIDDEN ? path : null;
    }
  }

  /**
   * Where a recorded comparison stands in the printed types.
   *
   * @param targetSteps the steps taken into the target, named for the classes compared
   * @param target the target as written
   * @param source the source as written
   * @param viewedSource the source viewed as the target's class at the root, or {@code null} where
   *     that view is the written source itself
   * @param view where the comparison stands in {@code viewedSource}, or {@code null} where there is
   *     no such view
   * @param sourceShown the deepest node of the compared source a printer would show: below a bound
   *     the printer does not show, the wildcard that hides it
   * @param hiddenBound the bound below {@code sourceShown} the comparison went into, and the steps
   *     it took there, or {@code null} where it has not gone below such a bound; once set, no later
   *     step moves {@code sourceShown}
   * @param sourceFormal the type parameter of the class the check compared that the source's last
   *     step reached, where that step went into a type argument; {@code null} after any other step
   * @param lowerBound the first lower-bound comparison on this path, in the written orientation
   * @param swapped whether the visitor's left side is the source, as inside the lower bound of a
   *     {@code ? super} wildcard, where the check asks whether that bound is a subtype of the
   *     source
   */
  private record Frame(
      TypePath targetSteps,
      Track target,
      Track source,
      @Nullable Type viewedSource,
      @Nullable Track view,
      Type sourceShown,
      @Nullable HiddenBound hiddenBound,
      Type.@Nullable TypeVar sourceFormal,
      @Nullable LowerBoundComparison lowerBound,
      boolean swapped) {}

  /** A rejection or a group of comparisons that leads to at least one rejection. */
  interface Trace {
    /** Records the rejected positions where this trace occurs. */
    void project(NullabilityMismatches recorder);
  }

  /**
   * The rejections reached through one descent, with the path to the descent supplied by its
   * caller.
   */
  static class Scope implements Trace {
    private final @Nullable Consumer<NullabilityMismatches> descend;
    private @Nullable List<Trace> children;

    private Scope(@Nullable Consumer<NullabilityMismatches> descend) {
      this.descend = descend;
    }

    /** Adds a child containing a rejection. */
    private void add(Trace child) {
      if (children == null) {
        children = new ArrayList<>();
      }
      children.add(child);
    }

    @Override
    public void project(NullabilityMismatches recorder) {
      if (children == null) {
        return;
      }
      Frame saved = recorder.frame;
      if (descend != null) {
        descend.accept(recorder);
      }
      for (Trace child : children) {
        child.project(recorder);
      }
      recorder.frame = saved;
    }
  }

  /** A completed wildcard comparison that may occur at several paths. */
  static final class SharedComparison extends Scope {
    private @Nullable Set<Projection> placements;

    SharedComparison() {
      super(null);
    }

    /** Enables projection reuse when another occurrence links to this comparison. */
    void markShared() {
      if (placements == null) {
        placements = new HashSet<>();
      }
    }

    @Override
    public void project(NullabilityMismatches recorder) {
      // The starting class view is fixed for this comparison. The first occurrence at a
      // placement supplies the diagnostic's path and bound provenance.
      if (placements == null || placements.add(Projection.of(recorder.frame))) {
        super.project(recorder);
      }
    }
  }

  /** The part of a track that can affect the carets reached by later descents. */
  private record TrackPosition(
      Track.State state,
      TypePath path,
      Equivalence.@Nullable Wrapper<Type> node,
      Equivalence.@Nullable Wrapper<Type> declared) {

    /** Returns the track's position, or {@code null} if it cannot mark any position. */
    static @Nullable TrackPosition of(@Nullable Track track) {
      if (track == null) {
        return null;
      }
      return switch (track.state()) {
        case LOST -> null;
        case HIDDEN -> new TrackPosition(track.state(), track.path(), null, null);
        case LOCATED ->
            new TrackPosition(
                track.state(), track.path(), Equivalence.identity().wrap(track.node()), null);
        case DECLARED ->
            new TrackPosition(
                track.state(),
                track.path(),
                Equivalence.identity().wrap(track.node()),
                Equivalence.identity().wrap(castToNonNull(track.declared())));
      };
    }
  }

  /** The tracking state from which a shared comparison projects its rejections. */
  private record Projection(
      @Nullable TrackPosition target,
      @Nullable TrackPosition source,
      @Nullable TrackPosition view,
      boolean swapped) {

    /** Returns the projection state for a comparison in {@code frame}. */
    static Projection of(Frame frame) {
      return new Projection(
          TrackPosition.of(frame.target()),
          TrackPosition.of(frame.source()),
          TrackPosition.of(frame.view()),
          frame.swapped());
    }
  }

  /** A rejection with its operands in the orientation the visitor used. */
  private static final class Rejection implements Trace {
    private final Relation relation;
    private final Type lhs;
    private final Type rhs;

    private Rejection(Relation relation, Type lhs, Type rhs) {
      this.relation = relation;
      this.lhs = lhs;
      this.rhs = rhs;
    }

    @Override
    public void project(NullabilityMismatches recorder) {
      recorder.recordRejection(this);
    }
  }

  /** One projection of a rejection onto independent caret positions. */
  private record RejectedPlacement(
      Rejection rejection,
      @Nullable TypePath target,
      @Nullable TypePath source,
      @Nullable TypePath view,
      boolean swapped) {}

  /** One caret path extended by a step to a specific declaration. */
  private record CaretStep(
      TypePath parent, TypePath.Step.Kind kind, int index, Symbol.@Nullable TypeSymbol formal) {}

  /** A declared type paired with the supertype the comparison views it as. */
  private record DeclaredView(Equivalence.Wrapper<Type> subtype, Symbol.ClassSymbol supertype) {}

  private final IdentityHashMap<Symbol.TypeSymbol, Type.TypeVar> captureFormals =
      new IdentityHashMap<>(0);
  private final Set<RejectedPlacement> rejectedPlacements = new HashSet<>();
  private final Map<CaretStep, TypePath> caretPaths = new HashMap<>();
  private final Map<DeclaredView, Optional<Type>> declaredViews = new HashMap<>();

  private final Scope root = new Scope(null);
  private Scope scope = root;

  private Frame frame;

  private final List<Mismatch> mismatches = new ArrayList<>();

  private final Types types;
  private final Config config;

  /**
   * Starts a record of the comparison of {@code sourceType} against {@code targetType}, as written.
   */
  NullabilityMismatches(Type targetType, Type sourceType, Types types, Config config) {
    this.types = types;
    this.config = config;
    this.frame =
        new Frame(
            TypePath.root(),
            Track.located(targetType, TypePath.root()),
            Track.located(sourceType, TypePath.root()),
            null,
            null,
            sourceType,
            null,
            null,
            null,
            false);
  }

  /** Records the declaration that a new capture instantiates in this comparison. */
  void recordCapture(Type.CapturedType capture, Type.TypeVar formal) {
    captureFormals.put(capture.tsym, formal);
  }

  /** Returns the declaration a capture instantiates, if this comparison created it. */
  Type.@Nullable TypeVar formalOfCapture(Type.CapturedType capture) {
    return captureFormals.get(capture.tsym);
  }

  /** Projects the rejected positions once, in the order the check encountered them. */
  List<Mismatch> mismatches() {
    root.project(this);
    return mismatches;
  }

  /** Puts back the scope saved on descent and keeps the descent if it leads to a rejection. */
  void restore(Scope saved) {
    addTo(saved, scope);
    scope = saved;
  }

  /** Starts recording {@code next} and returns the surrounding scope. */
  Scope begin(Scope next) {
    Scope saved = scope;
    scope = next;
    return saved;
  }

  /** Adds the completed {@code comparison} at the current position. */
  void reuse(SharedComparison comparison) {
    comparison.markShared();
    addTo(scope, comparison);
  }

  /** Attaches {@code child} only if it leads to a rejection. */
  private static void addTo(Scope parent, Scope child) {
    if (child.children != null) {
      parent.add(child);
    }
  }

  /**
   * Notes that the check compares the left side against {@code rhsView}, the right side {@code rhs}
   * viewed as the class of the left side. At the root of the source, a view of another class is
   * what a caret goes into where the written source does not hold the compared node. Returns the
   * scope to restore once the comparison ends.
   */
  Scope enterClassComparison(Type rhs, Type rhsView) {
    return begin(new Scope(recorder -> recorder.followClassComparison(rhs, rhsView)));
  }

  /** Projects a class comparison into the written types and their supertype view. */
  private void followClassComparison(Type rhs, Type rhsView) {
    Type viewedSource = frame.viewedSource();
    Track view = frame.view();
    if (view == null
        && !frame.swapped()
        && frame.targetSteps().isRoot()
        && !rhsView.tsym.equals(rhs.tsym)) {
      viewedSource = rhsView;
      view = Track.located(rhsView, TypePath.root());
    }
    Track target = frame.target();
    Track source = frame.source();
    if (frame.swapped()) {
      target = viewedAs(target, rhs, rhsView);
    } else {
      source = viewedAs(source, rhs, rhsView);
      view = view == null ? null : viewedAs(view, rhs, rhsView);
    }
    frame =
        new Frame(
            frame.targetSteps(),
            target,
            source,
            viewedSource,
            view,
            frame.sourceShown(),
            frame.hiddenBound(),
            frame.sourceFormal(),
            frame.lowerBound(),
            frame.swapped());
  }

  /**
   * Returns {@code track} for a comparison that views {@code rhs}, the node {@code track} stands
   * at, as {@code rhsView}: where that is another class, the comparison goes on in the supertype of
   * {@code rhsView}'s class that the written class declares. A track that stands in a declared
   * supertype at a node of the class of {@code rhs} goes on in that node's own supertype, so a view
   * nested inside another, as {@code ArrayList<T>} viewed as {@code List} inside {@code Sub<T>
   * implements Base<ArrayList<T>>}, still reaches the type argument the reader wrote.
   */
  private Track viewedAs(Track track, Type rhs, Type rhsView) {
    if (rhs.tsym.equals(rhsView.tsym) || !(rhsView.tsym instanceof Symbol.ClassSymbol viewClass)) {
      return track;
    }
    Track argument = writtenArgumentAt(track);
    if (argument != null) {
      return viewedAs(argument, rhs, rhsView);
    }
    Type declared =
        switch (track.state()) {
          case LOCATED -> track.node() instanceof Type.ClassType written ? written.tsym.type : null;
          case DECLARED -> track.declared();
          case HIDDEN, LOST -> null;
        };
    if (declared == null || !declared.tsym.equals(rhs.tsym)) {
      return track;
    }
    DeclaredView key = new DeclaredView(Equivalence.identity().wrap(declared), viewClass);
    Type view =
        declaredViews
            .computeIfAbsent(key, ignored -> computeDeclaredView(declared, viewClass))
            .orElse(null);
    return view == null
        ? Track.lost(track) // diff-coverage: ignore -- a view is a supertype
        : new Track(Track.State.DECLARED, track.node(), track.path(), view);
  }

  /** Computes how a declared supertype carries the written arguments. */
  private Optional<Type> computeDeclaredView(Type declared, Symbol.ClassSymbol viewClass) {
    var listener = declaredViewListener;
    if (listener != null) {
      listener.accept(declared.tsym, viewClass);
    }
    return Optional.ofNullable(TypeSubstitutionUtils.asSuper(types, declared, viewClass, config));
  }

  /** Steps into type argument {@code index} of {@code lhs} and of {@code rhsView}. */
  Scope enterTypeArgument(int index, Type.ClassType lhs, Type.ClassType rhsView) {
    return enter(
        new ComparisonStep(
            TypePath.Step.Kind.TYPE_ARGUMENT, index, lhs, lhs.getTypeArguments().get(index)),
        new ComparisonStep(
            TypePath.Step.Kind.TYPE_ARGUMENT,
            index,
            rhsView,
            rhsView.getTypeArguments().get(index)));
  }

  /** Steps into the enclosing type of {@code lhs} and of {@code rhsView}. */
  Scope enterEnclosingType(Type.ClassType lhs, Type.ClassType rhsView) {
    return enter(
        new ComparisonStep(TypePath.Step.Kind.ENCLOSING_TYPE, -1, lhs, lhs.getEnclosingType()),
        new ComparisonStep(
            TypePath.Step.Kind.ENCLOSING_TYPE, -1, rhsView, rhsView.getEnclosingType()));
  }

  /** Steps into the component types of two arrays. */
  Scope enterArrayElement(Type.ArrayType lhs, Type.ArrayType rhs) {
    return enter(
        new ComparisonStep(TypePath.Step.Kind.ARRAY_ELEMENT, -1, lhs, lhs.elemtype),
        new ComparisonStep(TypePath.Step.Kind.ARRAY_ELEMENT, -1, rhs, rhs.elemtype));
  }

  /**
   * Steps into the upper bounds the check compares. A side whose wildcard is {@code null} states
   * its type outright and takes no step.
   */
  Scope enterUpperBounds(
      @Nullable Type lhsWildcard, Type lhsBound, @Nullable Type rhsWildcard, Type rhsBound) {
    return enter(
        lhsWildcard == null
            ? null
            : new ComparisonStep(
                TypePath.Step.Kind.WILDCARD_UPPER_BOUND, -1, lhsWildcard, lhsBound),
        rhsWildcard == null
            ? null
            : new ComparisonStep(
                TypePath.Step.Kind.WILDCARD_UPPER_BOUND, -1, rhsWildcard, rhsBound));
  }

  /**
   * Steps into the lower bound of {@code lhsWildcard} and, where {@code rhsWildcard} is not {@code
   * null}, of that wildcard too. The check asks whether {@code lhsBound} is a subtype of {@code
   * rhsBound}. Each descent swaps the visitor's left and right sides, so a second lower-bound
   * descent restores the original orientation.
   */
  Scope enterLowerBounds(
      Type lhsWildcard, Type lhsBound, @Nullable Type rhsWildcard, Type rhsBound) {
    ComparisonStep lhs =
        new ComparisonStep(TypePath.Step.Kind.WILDCARD_LOWER_BOUND, -1, lhsWildcard, lhsBound);
    ComparisonStep rhs =
        rhsWildcard == null
            ? null
            : new ComparisonStep(
                TypePath.Step.Kind.WILDCARD_LOWER_BOUND, -1, rhsWildcard, rhsBound);
    return begin(
        new Scope(
            recorder -> {
              LowerBoundComparison outer = recorder.frame.lowerBound();
              recorder.followComparisonStep(
                  lhs,
                  rhs,
                  !recorder.frame.swapped(),
                  outer != null ? outer : new LowerBoundComparison(lhsBound, rhsBound));
            }));
  }

  /**
   * Records that the check rejected {@code rhsNode} where {@code lhsNode} stands, because the right
   * side does not stand in {@code relation} to the left.
   */
  void reject(Relation relation, Type lhsNode, Type rhsNode) {
    scope.add(new Rejection(relation, lhsNode, rhsNode));
  }

  /** Projects a rejection once at each distinct placement in the written types. */
  private void recordRejection(Rejection rejection) {
    boolean swapped = frame.swapped();
    Track view = frame.view();
    TypePath targetCaret = frame.target().caret();
    TypePath sourceCaret = frame.source().caret();
    TypePath viewCaret = sourceCaret == null && view != null ? view.caret() : null;
    if (!rejectedPlacements.add(
        new RejectedPlacement(rejection, targetCaret, sourceCaret, viewCaret, swapped))) {
      return;
    }
    mismatches.add(
        new Mismatch(
            swapped ? rejection.relation.swapped() : rejection.relation,
            frame.targetSteps(),
            swapped ? rejection.rhs : rejection.lhs,
            swapped ? rejection.lhs : rejection.rhs,
            targetCaret,
            sourceCaret,
            frame.viewedSource(),
            viewCaret,
            frame.sourceShown(),
            frame.target().state() == Track.State.HIDDEN ? frame.target().node() : null,
            frame.hiddenBound(),
            frame.lowerBound()));
  }

  /** Extends a caret path, sharing the resulting position across tracks that reach it. */
  private TypePath appendCaret(TypePath path, TypePath.Step step) {
    Type.TypeVar formal = step.formal();
    return caretPaths.computeIfAbsent(
        new CaretStep(path, step.kind(), step.index(), formal == null ? null : formal.tsym),
        ignored -> path.then(step));
  }

  /**
   * One step of the comparison into one side.
   *
   * @param kind the kind of step
   * @param index the type argument stepped into, or {@code -1}
   * @param parent the node the comparison steps from
   * @param child the node it steps to
   */
  private record ComparisonStep(TypePath.Step.Kind kind, int index, Type parent, Type child) {}

  /**
   * Records one step on each side the visitor names and returns the surrounding scope. A {@code
   * null} step leaves that side where it is.
   */
  private Scope enter(@Nullable ComparisonStep lhs, @Nullable ComparisonStep rhs) {
    return begin(
        new Scope(
            recorder ->
                recorder.followComparisonStep(
                    lhs, rhs, recorder.frame.swapped(), recorder.frame.lowerBound())));
  }

  /** Projects the visitor's steps into the written types in their enclosing lower-bound context. */
  private void followComparisonStep(
      @Nullable ComparisonStep lhs,
      @Nullable ComparisonStep rhs,
      boolean swapped,
      @Nullable LowerBoundComparison lowerBound) {
    Frame saved = frame;
    ComparisonStep targetStep = saved.swapped() ? rhs : lhs;
    ComparisonStep sourceStep = saved.swapped() ? lhs : rhs;
    TypePath targetSteps = saved.targetSteps();
    Track target = saved.target();
    if (targetStep != null) {
      targetSteps = targetSteps.then(comparedStep(targetStep));
      target = follow(target, targetStep);
    }
    Track source = saved.source();
    Track view = saved.view();
    Type sourceShown = saved.sourceShown();
    HiddenBound hiddenBound = saved.hiddenBound();
    Type.TypeVar sourceFormal = saved.sourceFormal();
    if (sourceStep != null) {
      source = follow(source, sourceStep);
      view = view == null ? null : follow(view, sourceStep);
      if (hiddenBound != null) {
        hiddenBound =
            new HiddenBound(
                hiddenBound.bound(),
                hiddenBound.steps().then(comparedStep(sourceStep)),
                hiddenBound.formal());
      } else if (isShown(sourceStep)) {
        sourceShown = sourceStep.child();
      } else {
        hiddenBound = new HiddenBound(sourceStep.child(), TypePath.root(), sourceFormal);
      }
      sourceFormal =
          sourceStep.kind() == TypePath.Step.Kind.TYPE_ARGUMENT
              ? comparedStep(sourceStep).formal()
              : null;
    }
    frame =
        new Frame(
            targetSteps,
            target,
            source,
            saved.viewedSource(),
            view,
            sourceShown,
            hiddenBound,
            sourceFormal,
            lowerBound,
            swapped);
  }

  /** Names {@code step} for the {@code path} line, in the class the comparison stepped from. */
  private static TypePath.Step comparedStep(ComparisonStep step) {
    return switch (step.kind()) {
      case TYPE_ARGUMENT -> typeArgumentStep(step.parent(), step.index());
      case WILDCARD_UPPER_BOUND -> TypePath.Step.wildcardUpperBound();
      case WILDCARD_LOWER_BOUND -> TypePath.Step.wildcardLowerBound();
      case ARRAY_ELEMENT -> TypePath.Step.arrayElement();
      case ENCLOSING_TYPE -> TypePath.Step.enclosingType();
    };
  }

  /**
   * Whether the printer shows the node {@code step} reaches: only the bound a wildcard states is
   * printed, and the upper bound of {@code ?} and of {@code ? super X} is not. It decides both
   * where a track stops ({@link #follow}) and when {@link Frame#hiddenBound} is recorded, so the
   * caret and the note describe one node.
   */
  private static boolean isShown(ComparisonStep step) {
    if (step.kind() != TypePath.Step.Kind.WILDCARD_UPPER_BOUND) {
      return true;
    }
    Type.WildcardType wildcard = GenericsUtils.asWildcard(step.parent());
    return wildcard != null && wildcard.kind == BoundKind.EXTENDS;
  }

  /**
   * Follows {@code step} of the comparison in the written type {@code track} follows, as the class
   * comment describes.
   */
  private Track follow(Track track, ComparisonStep step) {
    return switch (track.state()) {
      case HIDDEN, LOST -> track;
      case DECLARED -> followDeclared(track, step);
      case LOCATED -> {
        if (!isShown(step)) {
          // the caret stays on the wildcard that hides the bound
          yield new Track(Track.State.HIDDEN, step.child(), track.path(), null);
        }
        Track child = childByPosition(track, step);
        yield child != null ? child : Track.lost(track);
      }
    };
  }

  /**
   * Returns the child {@code step} reaches from the written node of {@code track}, where that node
   * is of the kind the step descends from: a class type of the class the comparison stepped from
   * for a type argument or an enclosing type, an array for an array element, and a wildcard for a
   * bound. Returns {@code null} where it is of another kind, and for the enclosing type of a
   * top-level class, which is not a class type.
   */
  private @Nullable Track childByPosition(Track track, ComparisonStep step) {
    Type node = track.node();
    if (!hasClassOfParent(node, step)) {
      return null;
    }
    Type child = TypePath.childAt(node, step.kind(), step.index());
    return child == null
        ? null
        : Track.located(child, appendCaret(track.path(), comparedStep(step)));
  }

  /**
   * Whether {@code node} has the class of {@code step}'s parent, where {@code step} goes into a
   * type argument or an enclosing type; other steps descend from a node of any class.
   */
  private static boolean hasClassOfParent(Type node, ComparisonStep step) {
    return switch (step.kind()) {
      case TYPE_ARGUMENT, ENCLOSING_TYPE -> step.parent().tsym.equals(node.tsym);
      case WILDCARD_UPPER_BOUND, WILDCARD_LOWER_BOUND, ARRAY_ELEMENT -> true;
    };
  }

  /**
   * Follows {@code step} in the supertype the written class of {@code track} declares. Where the
   * step reaches one of the class's own type variables, written without an annotation, the view
   * holds the written type argument for it, and the track is located there. A type variable written
   * with an annotation, as in {@code Base<List<@Nullable T>>}, keeps the track in the declared
   * supertype, since the annotation is not written at the argument; a step below it, or a class
   * comparison at it ({@link #viewedAs}), goes on from the written type argument.
   */
  private Track followDeclared(Track track, ComparisonStep step) {
    Track argument = writtenArgumentAt(track);
    if (argument != null) {
      return follow(argument, step);
    }
    Type declared = castToNonNull(track.declared());
    Type child =
        hasClassOfParent(declared, step)
            ? TypePath.childAt(declared, step.kind(), step.index())
            : null; // diff-coverage: ignore -- the view has this shape
    if (child == null) {
      return Track.lost(track);
    }
    Track written =
        child instanceof Type.TypeVar typeVariable
                && !(child instanceof Type.CapturedType)
                && child.getAnnotationMirrors().isEmpty()
            ? writtenArgumentFor(typeVariable, (Type.ClassType) track.node(), track.path())
            : null;
    return written != null
        ? written
        : new Track(Track.State.DECLARED, track.node(), track.path(), child);
  }

  /**
   * Returns the track located at the type argument the written class gives the type variable {@code
   * track} stands at in a declared supertype, or {@code null} where {@code track} stands elsewhere.
   * The written argument holds every node below that type variable, so a comparison that goes on
   * below it goes on from there.
   */
  private @Nullable Track writtenArgumentAt(Track track) {
    return track.state() == Track.State.DECLARED
            && track.declared() instanceof Type.TypeVar typeVariable
            && !(typeVariable instanceof Type.CapturedType)
        ? writtenArgumentFor(typeVariable, (Type.ClassType) track.node(), track.path())
        : null;
  }

  /**
   * Returns the track located at the type argument {@code written} gives {@code typeVariable},
   * where {@code typeVariable} is a type parameter of the class of {@code written} or of a class
   * enclosing it, or {@code null} where it is neither.
   */
  private @Nullable Track writtenArgumentFor(
      Type.TypeVar typeVariable, Type.ClassType written, TypePath path) {
    Type declaredForm = written.tsym.type;
    Type actual = written;
    TypePath actualPath = path;
    while (declaredForm instanceof Type.ClassType declaredClass
        && actual instanceof Type.ClassType actualClass) {
      Iterator<Type> arguments = actualClass.getTypeArguments().iterator();
      int index = 0;
      for (Type formal : declaredClass.getTypeArguments()) {
        if (!arguments.hasNext()) {
          break;
        }
        Type argument = arguments.next();
        if (formal.tsym.equals(typeVariable.tsym)) {
          return Track.located(
              argument, appendCaret(actualPath, typeArgumentStep(actualClass, index)));
        }
        index++;
      }
      declaredForm = declaredClass.getEnclosingType();
      actual = actualClass.getEnclosingType();
      actualPath = appendCaret(actualPath, TypePath.Step.enclosingType());
    }
    return null; // diff-coverage: ignore -- a supertype names only the type variables in scope
  }

  /**
   * Returns the step into type argument {@code index} of {@code type}, named for the type parameter
   * of its class.
   */
  private static TypePath.Step typeArgumentStep(Type type, int index) {
    List<Type> formals = type.tsym.type.getTypeArguments();
    Type.TypeVar formal =
        index < formals.size() && formals.get(index) instanceof Type.TypeVar typeVar
            ? typeVar
            : null;
    return TypePath.Step.typeArgument(index, formal);
  }
}
