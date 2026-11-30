package com.uber.nullaway.generics;

import static com.uber.nullaway.NullabilityUtil.castToNonNull;

import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import com.uber.nullaway.Config;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * Records each position where {@link CheckIdenticalNullabilityVisitor} rejects the nullness of a
 * source type, so that a diagnostic names the positions the check itself rejected.
 *
 * <p>The visitor reports to this class as it compares: the step it takes into each side before it
 * descends, and the two nodes of every comparison it rejects. A rejected node is not descended
 * into, so the recorded positions are disjoint. Two of them can still share one caret, where both
 * lie below a bound the printer does not show and the caret rises to the wildcard that hides it.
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

  /** What the check required of the source node at a rejected position. */
  enum Relation {
    /** The same nullness as the target node, as for a type argument the source states outright. */
    SAME,
    /** A subtype of the target node, as under an upper bound or for the element of an array. */
    SUBTYPE,
    /** A supertype of the target node, which is the lower bound of a {@code ? super} wildcard. */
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
   * @param targetNodePath where {@code targetNode} sits in the target as written, or {@code null}
   *     where it sits nowhere a printer shows, which is what a rewrite of the target has to address
   * @param targetCaret where the target's caret goes, or {@code null} where the target gets none
   * @param sourceCaret where the source's caret goes in the source as written, or {@code null}
   *     where the node the check compared sits nowhere in that type
   * @param viewedSource the source viewed as the class the target names at the root, where the
   *     check compared that view rather than the written source, or {@code null}
   * @param viewCaret where the source's caret goes in {@code viewedSource}, or {@code null}
   * @param sourcePrintedNode the node under {@code sourceCaret}; where there is no such caret, the
   *     deepest node the compared view of the source prints. It is the wildcard itself where the
   *     node at fault lies below a bound the wildcard leaves implicit
   * @param sourceWildcard the source wildcard whose upper bound the check compared at this
   *     position, or {@code null} where the source states the type outright or the comparison was
   *     not one of upper bounds
   * @param targetUpperBound the upper bound the target requires there, which writing an explicit
   *     bound on {@code sourceWildcard} would have to produce
   * @param sourceHiddenBound the upper bound the check compared for the wildcard under {@code
   *     sourceCaret} and the steps it took into that bound, where the printer does not show that
   *     bound; {@code null} otherwise
   */
  record Mismatch(
      Relation relation,
      TypePath path,
      Type targetNode,
      Type sourceNode,
      @Nullable TypePath targetNodePath,
      @Nullable TypePath targetCaret,
      @Nullable TypePath sourceCaret,
      @Nullable Type viewedSource,
      @Nullable TypePath viewCaret,
      Type sourcePrintedNode,
      Type.@Nullable WildcardType sourceWildcard,
      @Nullable Type targetUpperBound,
      @Nullable HiddenBound sourceHiddenBound) {}

  /**
   * The upper bound the check compared below a wildcard whose bound the printer does not show, and
   * the steps the comparison took from that bound to the node it stands at.
   *
   * @param bound the upper bound, as the check compared it
   * @param steps the steps from {@code bound}, named for the classes compared
   */
  record HiddenBound(Type bound, TypePath steps) {}

  /**
   * The written type a comparison is followed in, and how far it could be followed.
   *
   * <p>{@code LOCATED}: {@code node} sits at {@code path} and the printer shows it. {@code HIDDEN}:
   * the comparison went below a bound the printer does not show, and {@code node} is the wildcard
   * at {@code path} that hides it, which is where a caret goes for everything below. {@code
   * DECLARED}: the check views {@code node}, the written class at {@code path}, as a supertype, and
   * the comparison stands at {@code declared} in the supertype that class declares; a view of a
   * class inside that supertype goes on in that class's own supertype, and a comparison that goes
   * on below a type variable of the written class goes on from the type argument written for it, as
   * a {@code LOCATED} track. {@code LOST}: the comparison reached a node the written type does not
   * hold.
   *
   * @param declared the node of the declared supertype where the comparison stands, for {@code
   *     DECLARED} only
   * @param hidden the bound below {@code node} the comparison went into, for {@code HIDDEN} only
   */
  private record Track(
      State state,
      Type node,
      TypePath path,
      @Nullable Type declared,
      @Nullable HiddenBound hidden) {

    enum State {
      LOCATED,
      HIDDEN,
      DECLARED,
      LOST
    }

    static Track located(Type node, TypePath path) {
      return new Track(State.LOCATED, node, path, null, null);
    }

    /** Returns the track where the comparison leaves the written type at {@code track}. */
    static Track lost(Track track) {
      return new Track(State.LOST, track.node(), track.path(), null, null);
    }

    /** Returns where a caret goes for this track, or {@code null} where it gets none. */
    @Nullable TypePath caret() {
      return state == State.LOCATED || state == State.HIDDEN ? path : null;
    }
  }

  /**
   * The upper bounds whose comparison is the current one.
   *
   * @param sourceWildcard the source wildcard the source bound belongs to, or {@code null} where
   *     the source states the type outright
   * @param targetUpperBound the upper bound the target requires
   */
  private record BoundComparison(
      Type.@Nullable WildcardType sourceWildcard, Type targetUpperBound) {}

  /**
   * Where the comparison stands. The visitor saves one before a descent and restores it after.
   *
   * @param targetSteps the steps taken into the target, named for the classes compared
   * @param target the target as written
   * @param source the source as written
   * @param viewedSource the source viewed as the target's class at the root, or {@code null} where
   *     that view is the written source itself
   * @param view where the comparison stands in {@code viewedSource}, or {@code null} where there is
   *     no such view
   * @param sourceShown the deepest node of the compared source a printer would show
   * @param swapped whether the visitor's left side is the source, as inside the lower bound of a
   *     {@code ? super} wildcard, where the check asks whether that bound is a subtype of the
   *     source
   * @param bound the upper bounds this comparison is of, or {@code null} where it is not of bounds
   */
  record Frame(
      TypePath targetSteps,
      Track target,
      Track source,
      @Nullable Type viewedSource,
      @Nullable Track view,
      Type sourceShown,
      boolean swapped,
      @Nullable BoundComparison bound) {}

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
            false,
            null);
  }

  /** Returns the rejected positions, in the order the check compared them. */
  List<Mismatch> mismatches() {
    return mismatches;
  }

  /** Puts back a frame an {@code enter} method returned. */
  void restore(Frame saved) {
    frame = saved;
  }

  /**
   * Notes that the check compares the left side against {@code rhsView}, the right side {@code rhs}
   * viewed as the class of the left side. At the root of the source, a view of another class is
   * what a caret goes into where the written source does not hold the compared node. Returns the
   * frame to restore once the comparison ends.
   */
  Frame enterClassComparison(Type rhs, Type rhsView) {
    Frame saved = frame;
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
            frame.swapped(),
            frame.bound());
    return saved;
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
    Type view = TypeSubstitutionUtils.asSuper(types, declared, viewClass, config);
    return view == null
        ? Track.lost(track) // diff-coverage: ignore -- a view is a supertype
        : new Track(Track.State.DECLARED, track.node(), track.path(), view, null);
  }

  /** Steps into type argument {@code index} of {@code lhs} and of {@code rhsView}. */
  Frame enterTypeArgument(int index, Type.ClassType lhs, Type.ClassType rhsView) {
    return enter(
        new Step(TypePath.Step.Kind.TYPE_ARGUMENT, index, lhs, lhs.getTypeArguments().get(index)),
        new Step(
            TypePath.Step.Kind.TYPE_ARGUMENT,
            index,
            rhsView,
            rhsView.getTypeArguments().get(index)),
        null);
  }

  /** Steps into the enclosing type of {@code lhs} and of {@code rhsView}. */
  Frame enterEnclosingType(Type.ClassType lhs, Type.ClassType rhsView) {
    return enter(
        new Step(TypePath.Step.Kind.ENCLOSING_TYPE, -1, lhs, lhs.getEnclosingType()),
        new Step(TypePath.Step.Kind.ENCLOSING_TYPE, -1, rhsView, rhsView.getEnclosingType()),
        null);
  }

  /** Steps into the component types of two arrays. */
  Frame enterArrayElement(Type.ArrayType lhs, Type.ArrayType rhs) {
    return enter(
        new Step(TypePath.Step.Kind.ARRAY_ELEMENT, -1, lhs, lhs.elemtype),
        new Step(TypePath.Step.Kind.ARRAY_ELEMENT, -1, rhs, rhs.elemtype),
        null);
  }

  /**
   * Steps into the upper bounds the check compares. A side whose wildcard is {@code null} states
   * its type outright and takes no step.
   */
  Frame enterUpperBounds(
      @Nullable Type lhsWildcard, Type lhsBound, @Nullable Type rhsWildcard, Type rhsBound) {
    BoundComparison bound =
        lhsWildcard == null || frame.swapped()
            ? null
            : new BoundComparison(
                rhsWildcard == null ? null : GenericsUtils.asWildcard(rhsWildcard), lhsBound);
    return enter(
        lhsWildcard == null
            ? null
            : new Step(TypePath.Step.Kind.WILDCARD_UPPER_BOUND, -1, lhsWildcard, lhsBound),
        rhsWildcard == null
            ? null
            : new Step(TypePath.Step.Kind.WILDCARD_UPPER_BOUND, -1, rhsWildcard, rhsBound),
        bound);
  }

  /**
   * Steps into the lower bound of {@code lhsWildcard} and, where {@code rhsWildcard} is not {@code
   * null}, of that wildcard too, and swaps the sides: the check goes on to ask whether {@code
   * lhsBound} is a subtype of {@code rhsBound}, so its left side is then the source.
   */
  Frame enterLowerBounds(
      Type lhsWildcard, Type lhsBound, @Nullable Type rhsWildcard, Type rhsBound) {
    Frame saved =
        enter(
            new Step(TypePath.Step.Kind.WILDCARD_LOWER_BOUND, -1, lhsWildcard, lhsBound),
            rhsWildcard == null
                ? null
                : new Step(TypePath.Step.Kind.WILDCARD_LOWER_BOUND, -1, rhsWildcard, rhsBound),
            null);
    frame =
        new Frame(
            frame.targetSteps(),
            frame.target(),
            frame.source(),
            frame.viewedSource(),
            frame.view(),
            frame.sourceShown(),
            !frame.swapped(),
            null);
    return saved;
  }

  /**
   * Records that the check rejected {@code rhsNode} where {@code lhsNode} stands, because the right
   * side does not stand in {@code relation} to the left.
   */
  void reject(Relation relation, Type lhsNode, Type rhsNode) {
    boolean swapped = frame.swapped();
    Type targetNode = swapped ? rhsNode : lhsNode;
    Type sourceNode = swapped ? lhsNode : rhsNode;
    Track target = frame.target();
    Track source = frame.source();
    Track view = frame.view();
    BoundComparison bound = frame.bound();
    mismatches.add(
        new Mismatch(
            swapped ? relation.swapped() : relation,
            frame.targetSteps(),
            targetNode,
            sourceNode,
            target.state() == Track.State.LOCATED ? target.path() : null,
            target.caret(),
            source.caret(),
            frame.viewedSource(),
            view == null ? null : view.caret(),
            source.caret() != null ? source.node() : frame.sourceShown(),
            bound == null ? null : bound.sourceWildcard(),
            bound == null ? null : bound.targetUpperBound(),
            source.hidden()));
  }

  /**
   * One step of the comparison into one side.
   *
   * @param kind the kind of step
   * @param index the type argument stepped into, or {@code -1}
   * @param parent the node the comparison steps from
   * @param child the node it steps to
   */
  private record Step(TypePath.Step.Kind kind, int index, Type parent, Type child) {}

  /**
   * Takes one step on each side the visitor names, and returns the frame from before it. A {@code
   * null} step leaves that side where it is.
   */
  private Frame enter(@Nullable Step lhs, @Nullable Step rhs, @Nullable BoundComparison bound) {
    Frame saved = frame;
    Step targetStep = saved.swapped() ? rhs : lhs;
    Step sourceStep = saved.swapped() ? lhs : rhs;
    TypePath targetSteps = saved.targetSteps();
    Track target = saved.target();
    if (targetStep != null) {
      targetSteps = targetSteps.then(comparedStep(targetStep));
      target = follow(target, targetStep);
    }
    Track source = saved.source();
    Track view = saved.view();
    Type sourceShown = saved.sourceShown();
    if (sourceStep != null) {
      source = follow(source, sourceStep);
      view = view == null ? null : follow(view, sourceStep);
      if (isShown(sourceStep.kind(), sourceStep.parent())) {
        sourceShown = sourceStep.child();
      }
    }
    frame =
        new Frame(
            targetSteps,
            target,
            source,
            saved.viewedSource(),
            view,
            sourceShown,
            saved.swapped(),
            bound);
    return saved;
  }

  /** Names {@code step} for the {@code path} line, in the class the comparison stepped from. */
  private static TypePath.Step comparedStep(Step step) {
    return switch (step.kind()) {
      case TYPE_ARGUMENT -> typeArgumentStep(step.parent(), step.index());
      case WILDCARD_UPPER_BOUND -> TypePath.Step.wildcardUpperBound();
      case WILDCARD_LOWER_BOUND -> TypePath.Step.wildcardLowerBound();
      case ARRAY_ELEMENT -> TypePath.Step.arrayElement();
      case ENCLOSING_TYPE -> TypePath.Step.enclosingType();
    };
  }

  /**
   * Whether the printer shows the node {@code kind} steps to from {@code parent}: only the bound a
   * wildcard states is printed, and the upper bound of {@code ?} and of {@code ? super X} is not.
   */
  private static boolean isShown(TypePath.Step.Kind kind, Type parent) {
    if (kind != TypePath.Step.Kind.WILDCARD_UPPER_BOUND) {
      return true;
    }
    Type.WildcardType wildcard = GenericsUtils.asWildcard(parent);
    return wildcard != null && wildcard.kind == BoundKind.EXTENDS;
  }

  /**
   * Follows {@code step} of the comparison in the written type {@code track} follows, as the class
   * comment describes.
   */
  private static Track follow(Track track, Step step) {
    return switch (track.state()) {
      case HIDDEN -> {
        HiddenBound hidden = castToNonNull(track.hidden());
        yield new Track(
            Track.State.HIDDEN,
            track.node(),
            track.path(),
            null,
            new HiddenBound(hidden.bound(), hidden.steps().then(comparedStep(step))));
      }
      case LOST -> track;
      case DECLARED -> followDeclared(track, step);
      case LOCATED -> {
        Track child = childByPosition(track, step);
        yield child != null ? child : Track.lost(track);
      }
    };
  }

  /**
   * Returns the child {@code step} reaches from the written node of {@code track}, where that node
   * is of the kind the step descends from: a class type of the class the comparison stepped from
   * for a type argument or an enclosing type, an array for an array element, and a wildcard for a
   * bound. Returns {@code null} where it is of another kind.
   */
  private static @Nullable Track childByPosition(Track track, Step step) {
    Type node = track.node();
    return switch (step.kind()) {
      case TYPE_ARGUMENT ->
          node instanceof Type.ClassType classType
                  && classType.tsym.equals(step.parent().tsym)
                  && step.index() < classType.getTypeArguments().size()
              ? Track.located(
                  classType.getTypeArguments().get(step.index()),
                  track.path().then(typeArgumentStep(classType, step.index())))
              : null;
      case ENCLOSING_TYPE ->
          node instanceof Type.ClassType classType && classType.tsym.equals(step.parent().tsym)
              ? Track.located(
                  classType.getEnclosingType(), track.path().then(TypePath.Step.enclosingType()))
              : null;
      case ARRAY_ELEMENT ->
          node instanceof Type.ArrayType arrayType
              ? Track.located(arrayType.elemtype, track.path().then(TypePath.Step.arrayElement()))
              : null; // diff-coverage: ignore -- the track stands at the node the check steps from
      case WILDCARD_UPPER_BOUND -> {
        Type.WildcardType wildcard = GenericsUtils.asWildcard(node);
        if (wildcard == null) {
          yield null; // diff-coverage: ignore -- the track stands at the node the check steps from
        }
        // the upper bound of `?` and `? super X` is not printed, so the caret stays on the wildcard
        yield wildcard.kind == BoundKind.EXTENDS
            ? Track.located(wildcard.type, track.path().then(TypePath.Step.wildcardUpperBound()))
            : new Track(
                Track.State.HIDDEN,
                node,
                track.path(),
                null,
                new HiddenBound(step.child(), TypePath.root()));
      }
      case WILDCARD_LOWER_BOUND -> {
        Type.WildcardType wildcard = GenericsUtils.asWildcard(node);
        yield wildcard != null && wildcard.kind == BoundKind.SUPER
            ? Track.located(wildcard.type, track.path().then(TypePath.Step.wildcardLowerBound()))
            : null; // diff-coverage: ignore -- the track stands at the node the check steps from
      }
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
  private static Track followDeclared(Track track, Step step) {
    Track argument = writtenArgumentAt(track);
    if (argument != null) {
      return follow(argument, step);
    }
    Type declared = castToNonNull(track.declared());
    Type child =
        switch (step.kind()) {
          case TYPE_ARGUMENT ->
              declared instanceof Type.ClassType classType
                      && classType.tsym.equals(step.parent().tsym)
                      && step.index() < classType.getTypeArguments().size()
                  ? classType.getTypeArguments().get(step.index())
                  : null; // diff-coverage: ignore -- the view has this shape
          case ENCLOSING_TYPE ->
              declared instanceof Type.ClassType classType
                      && classType.tsym.equals(step.parent().tsym)
                  ? classType.getEnclosingType()
                  : null; // diff-coverage: ignore -- the view has this shape
          case ARRAY_ELEMENT ->
              declared instanceof Type.ArrayType arrayType ? arrayType.elemtype : null;
          case WILDCARD_UPPER_BOUND, WILDCARD_LOWER_BOUND -> {
            Type.WildcardType wildcard = GenericsUtils.asWildcard(declared);
            BoundKind kind =
                step.kind() == TypePath.Step.Kind.WILDCARD_UPPER_BOUND
                    ? BoundKind.EXTENDS
                    : BoundKind.SUPER;
            yield wildcard != null && wildcard.kind == kind ? wildcard.type : null;
          }
        };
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
        : new Track(Track.State.DECLARED, track.node(), track.path(), child, null);
  }

  /**
   * Returns the track located at the type argument the written class gives the type variable {@code
   * track} stands at in a declared supertype, or {@code null} where {@code track} stands elsewhere.
   * The written argument holds every node below that type variable, so a comparison that goes on
   * below it goes on from there.
   */
  private static @Nullable Track writtenArgumentAt(Track track) {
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
  private static @Nullable Track writtenArgumentFor(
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
          return Track.located(argument, actualPath.then(typeArgumentStep(actualClass, index)));
        }
        index++;
      }
      declaredForm = declaredClass.getEnclosingType();
      actual = actualClass.getEnclosingType();
      actualPath = actualPath.then(TypePath.Step.enclosingType());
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
