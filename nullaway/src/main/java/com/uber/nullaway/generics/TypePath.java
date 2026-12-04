package com.uber.nullaway.generics;

import com.google.common.collect.ImmutableList;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Type;
import java.util.Objects;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * A position inside a type, as the sequence of descents that reaches it from the root. A position
 * may lie below a bound the printer does not show, such as the upper bound of {@code ?}; a caret
 * for such a position goes under the wildcard that hides the bound.
 *
 * <p>A position rather than an instance: javac hands back one {@code Type} instance for a plain
 * reference such as {@code String}, and substitution can put one instance at two type-argument
 * positions, so a node cannot be named by identity. The same path addresses the node for two
 * purposes that have to agree, a caret drawn under it by {@link GenericTypePrettyPrintingVisitor}
 * and the prose that names it in a diagnostic, which is why the steps are the kinds of descent the
 * printer takes.
 */
final class TypePath {

  /**
   * One descent into a type.
   *
   * @param kind the kind of descent
   * @param index the type argument descended into, for {@link Kind#TYPE_ARGUMENT}; {@code -1} for
   *     every other kind
   * @param formal the type parameter the type argument is for, which {@link #describe} names, or
   *     {@code null} where the step is of another kind or its builder has none. It does not take
   *     part in which node the step reaches, so compare steps with {@link #reachesSameNodeAs}
   */
  record Step(Kind kind, int index, Type.@Nullable TypeVar formal) {

    enum Kind {
      /** Into the type argument at {@link Step#index}. */
      TYPE_ARGUMENT,
      /**
       * Into the upper bound of a wildcard: the bound {@code ? extends X} states, and the one
       * {@code ?} and {@code ? super X} take from their type parameter, which is not printed.
       */
      WILDCARD_UPPER_BOUND,
      /** Into the bound {@code ? super X} states. */
      WILDCARD_LOWER_BOUND,
      /** Into the component type of an array, one dimension down (JLS 10.1). */
      ARRAY_ELEMENT,
      /** Into the enclosing instance type of an inner class. */
      ENCLOSING_TYPE
    }

    static Step typeArgument(int index, Type.@Nullable TypeVar formal) {
      return new Step(Kind.TYPE_ARGUMENT, index, formal);
    }

    static Step wildcardUpperBound() {
      return new Step(Kind.WILDCARD_UPPER_BOUND, -1, null);
    }

    static Step wildcardLowerBound() {
      return new Step(Kind.WILDCARD_LOWER_BOUND, -1, null);
    }

    static Step arrayElement() {
      return new Step(Kind.ARRAY_ELEMENT, -1, null);
    }

    static Step enclosingType() {
      return new Step(Kind.ENCLOSING_TYPE, -1, null);
    }

    /**
     * Whether this step reaches the same node as {@code other}, ignoring the names carried for
     * prose. Two steps of the same kind and index address one node however they were built.
     */
    boolean reachesSameNodeAs(Step other) {
      return kind == other.kind && index == other.index;
    }

    /**
     * Names this step for a reader in the terms of the JLS, as {@code type argument for K of Map}
     * or {@code component type}.
     */
    String describe() {
      return switch (kind) {
        case TYPE_ARGUMENT -> {
          if (formal == null) {
            yield "type argument " + (index + 1); // diff-coverage: ignore -- the recorder sets it
          }
          yield "type argument for "
              + formal.tsym.getSimpleName()
              + " of "
              + formal.tsym.owner.getSimpleName();
        }
        case WILDCARD_UPPER_BOUND -> "upper bound of wildcard";
        case WILDCARD_LOWER_BOUND -> "lower bound of wildcard";
        case ARRAY_ELEMENT -> "component type";
        case ENCLOSING_TYPE -> "enclosing type";
      };
    }
  }

  /**
   * Returns the node a step of {@code kind} reaches from {@code node}, or {@code null} where {@code
   * node} is not of the kind the step descends from: a class type with a type argument at {@code
   * index}, a class type whose enclosing type is a class type, an array, or a wildcard or capture
   * that states a bound of the step's kind. So it returns {@code null} for the upper bound of
   * {@code ?} and of {@code ? super X}, which neither states.
   */
  static @Nullable Type childAt(Type node, Step.Kind kind, int index) {
    return switch (kind) {
      case TYPE_ARGUMENT ->
          node instanceof Type.ClassType classType && index < classType.getTypeArguments().size()
              ? classType.getTypeArguments().get(index)
              : null; // diff-coverage: ignore -- no test replays a path on a shorter type
      case ENCLOSING_TYPE ->
          node instanceof Type.ClassType classType
                  && classType.getEnclosingType() instanceof Type.ClassType enclosing
              ? enclosing
              : null;
      case ARRAY_ELEMENT -> node instanceof Type.ArrayType array ? array.elemtype : null;
      case WILDCARD_UPPER_BOUND -> statedBound(node, BoundKind.EXTENDS);
      case WILDCARD_LOWER_BOUND -> statedBound(node, BoundKind.SUPER);
    };
  }

  /**
   * Returns the bound of {@code kind} that {@code node} states, where it is a wildcard or the
   * capture of one, or {@code null}.
   */
  private static @Nullable Type statedBound(Type node, BoundKind kind) {
    Type.WildcardType wildcard = GenericsUtils.asWildcard(node);
    return wildcard != null && wildcard.kind == kind ? wildcard.type : null;
  }

  private static final TypePath ROOT = new TypePath(null, null, 0);

  /** The path this one extends by {@link #last}, or {@code null} for the root. */
  private final @Nullable TypePath parent;

  /** The last descent of this path, or {@code null} for the root. */
  private final @Nullable Step last;

  /** The number of steps from the root. */
  private final int depth;

  private TypePath(@Nullable TypePath parent, @Nullable Step last, int depth) {
    this.parent = parent;
    this.last = last;
    this.depth = depth;
  }

  /** The path of the type itself, which no step has descended from. */
  static TypePath root() {
    return ROOT;
  }

  /**
   * Returns this path extended by {@code step}. The new path shares this one rather than copying
   * it, so descending one level of a type costs the same at any depth.
   */
  TypePath then(Step step) {
    return new TypePath(this, step, depth + 1);
  }

  /** Returns the descents from the root, in order. */
  ImmutableList<Step> steps() {
    Step[] steps = new Step[depth];
    TypePath path = this;
    for (int i = depth - 1; i >= 0; i--) {
      steps[i] = Objects.requireNonNull(path.last);
      path = Objects.requireNonNull(path.parent);
    }
    return ImmutableList.copyOf(steps);
  }

  /** Returns the last descent of this path, or {@code null} for the root. */
  @Nullable Step lastStep() {
    return last;
  }

  /** Returns the path this one extends by its last step, or {@code null} for the root. */
  @Nullable TypePath parent() {
    return parent;
  }

  boolean isRoot() {
    return depth == 0;
  }

  /** Whether this path and {@code other} address the same node. */
  boolean reachesSameNodeAs(TypePath other) {
    if (depth != other.depth) {
      return false;
    }
    TypePath path = this;
    TypePath otherPath = other;
    while (path.last != null && otherPath.last != null) {
      if (!path.last.reachesSameNodeAs(otherPath.last)) {
        return false;
      }
      path = Objects.requireNonNull(path.parent);
      otherPath = Objects.requireNonNull(otherPath.parent);
    }
    return true;
  }

  /**
   * Names this path for a reader, as {@code type argument for V of Map -> type argument for E of
   * List -> upper bound of wildcard}. The arrow is ASCII so that the diagnostic survives a console
   * encoding that has no arrow character.
   */
  String describe() {
    return steps().stream().map(Step::describe).collect(Collectors.joining(" -> "));
  }
}
