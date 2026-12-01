package com.uber.nullaway.generics;

import static java.util.stream.Collectors.joining;

import com.google.common.base.Preconditions;
import com.google.errorprone.VisitorState;
import com.google.errorprone.util.ASTHelpers;
import com.sun.tools.javac.code.Attribute;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A visitor that pretty prints a generic type for use in error messages, writing {@code @Nullable}
 * for a type-use annotation whose simple name is {@code Nullable} and dropping every other type-use
 * annotation.
 *
 * <p>Nodes named by {@link TypePath} may be marked, in which case each printed form is bracketed by
 * {@link #MARK_START}, the index of every path that reaches it, {@link #MARK_TEXT}, and {@link
 * #MARK_END}, so that a caller can find its columns and draw a caret under it. A path that the
 * printed type does not reach leaves no bracket, which is how a caller learns that the node it
 * asked about is not printed: an unbounded wildcard prints as {@code ?} and its upper bound appears
 * nowhere.
 *
 * <p>This code is a modified and extended version of code in {@link
 * com.google.errorprone.util.Signatures}
 */
final class GenericTypePrettyPrintingVisitor
    extends Types.DefaultTypeVisitor<String, @Nullable Void> {

  /**
   * Opens the printed form of a marked node, followed by one digit for each requested path that
   * reaches the node. The marker characters cannot occur in a printed type, so the caller can
   * locate the marked node's columns and then strip them.
   */
  static final char MARK_START = '\u0001';

  /** Ends the digits of a marked node and starts its printed form. */
  static final char MARK_TEXT = '\u0003';

  /** Ends the printed form of a marked node. */
  static final char MARK_END = '\u0002';

  private final VisitorState state;

  /** How many paths a printer may mark: an index is printed as one digit. */
  static final int MAX_MARKED_PATHS = 10;

  /**
   * The positions whose printed form is bracketed, in the order the caller numbers them. At most
   * {@link #MAX_MARKED_PATHS}. Two entries may reach one node, which is then bracketed once with
   * both indices. An entry is {@code null} where the caller has a position for the other side of
   * the comparison and none here, which keeps the indices of the two sides aligned.
   */
  private final List<@Nullable TypePath> markedPaths;

  /** The position of the node being printed, maintained as the visitor descends. */
  private TypePath currentPath = TypePath.root();

  /**
   * Whether the type being printed is a part of the node at {@link #currentPath}, such as a
   * component of an intersection or the wildcard a capture captured, printed at that node's path.
   * The node takes the one bracket for its path, so a part is not bracketed.
   */
  private boolean printingPart = false;

  GenericTypePrettyPrintingVisitor(VisitorState state) {
    this(state, List.of());
  }

  GenericTypePrettyPrintingVisitor(VisitorState state, List<@Nullable TypePath> markedPaths) {
    Preconditions.checkArgument(
        markedPaths.size() <= MAX_MARKED_PATHS,
        "%s marked paths; a mark index is printed as one digit, so at most %s are supported",
        markedPaths.size(),
        MAX_MARKED_PATHS);
    this.state = state;
    this.markedPaths = markedPaths;
  }

  /**
   * Brackets {@code printed} when the node being printed sits at one of the requested paths and is
   * not a part of another node printed at that path.
   */
  private String mark(String printed) {
    if (printingPart) {
      return printed;
    }
    StringBuilder indices = new StringBuilder();
    for (int i = 0; i < markedPaths.size(); i++) {
      TypePath markedPath = markedPaths.get(i);
      if (markedPath != null && markedPath.reachesSameNodeAs(currentPath)) {
        indices.append(i);
      }
    }
    return indices.length() == 0
        ? printed
        : MARK_START + indices.toString() + MARK_TEXT + printed + MARK_END;
  }

  /** Prints {@code child}, which {@code step} descends to from the node being printed. */
  private String descend(TypePath.Step step, Type child) {
    TypePath enclosingPath = currentPath;
    boolean enclosingIsPart = printingPart;
    currentPath = enclosingPath.then(step);
    printingPart = false;
    try {
      return child.accept(this, null);
    } finally {
      currentPath = enclosingPath;
      printingPart = enclosingIsPart;
    }
  }

  /**
   * Prints {@code part}, a part of the node being printed that no step reaches, at that node's path
   * and without a bracket of its own; a node below {@code part} is bracketed as usual.
   */
  private String printPart(Type part) {
    boolean enclosingIsPart = printingPart;
    printingPart = true;
    try {
      return part.accept(this, null);
    } finally {
      printingPart = enclosingIsPart;
    }
  }

  @Override
  public String visitWildcardType(Type.WildcardType t, @Nullable Void unused) {
    StringBuilder sb = new StringBuilder();
    sb.append(t.kind);
    if (t.kind != BoundKind.UNBOUND) {
      sb.append(
          descend(
              t.kind == BoundKind.EXTENDS
                  ? TypePath.Step.wildcardUpperBound()
                  : TypePath.Step.wildcardLowerBound(),
              t.type));
    }
    return mark(sb.toString());
  }

  @Override
  public String visitClassType(Type.ClassType t, @Nullable Void s) {
    if (t.isIntersection()) {
      return mark(prettyIntersectionType((Type.IntersectionClassType) t));
    }
    if (t.tsym.isAnonymous()) {
      // eventually, we could probably do even better formatting here, but this provides all the
      // needed information for now
      return mark(t.toString());
    }
    StringBuilder sb = new StringBuilder();
    Type enclosingType = t.getEnclosingType();
    if (!ASTHelpers.isSameType(enclosingType, Type.noType, state)) {
      sb.append(descend(TypePath.Step.enclosingType(), enclosingType)).append('.');
    }
    appendNullableAnnotationIfPresent(t, sb);
    sb.append(t.tsym.getSimpleName());
    if (t.getTypeArguments().nonEmpty()) {
      sb.append('<');
      StringBuilder arguments = new StringBuilder();
      int index = 0;
      for (Type typeArgument : t.getTypeArguments()) {
        if (index > 0) {
          arguments.append(", ");
        }
        arguments.append(descend(TypePath.Step.typeArgument(index, null), typeArgument));
        index++;
      }
      sb.append(arguments);
      sb.append(">");
    }
    return mark(sb.toString());
  }

  /**
   * Appends {@code "@Nullable "} to {@code sb} if {@code t} has a type-use annotation whose simple
   * name is {@code Nullable}. We ignore all other type use annotations, including {@code @NonNull}
   * as it is the default
   */
  private void appendNullableAnnotationIfPresent(Type t, StringBuilder sb) {
    for (Attribute.TypeCompound compound : t.getAnnotationMirrors()) {
      if (compound.type.tsym.getSimpleName().contentEquals("Nullable")) {
        sb.append("@Nullable ");
        break;
      }
    }
  }

  @Override
  public String visitTypeVar(Type.TypeVar t, @Nullable Void unused) {
    StringBuilder sb = new StringBuilder();
    appendNullableAnnotationIfPresent(t, sb);
    sb.append(t.tsym.getSimpleName());
    return mark(sb.toString());
  }

  private String prettyIntersectionType(Type.IntersectionClassType t) {
    return t.getBounds().stream().map(type -> printPart((Type) type)).collect(joining(" & "));
  }

  @Override
  public String visitCapturedType(Type.CapturedType t, @Nullable Void s) {
    StringBuilder sb = new StringBuilder();
    appendNullableAnnotationIfPresent(t, sb);
    sb.append("capture of ");
    // no step: a captured wildcard and the wildcard it captured are one node, which is also how
    // GenericsUtils.asWildcard reads them, so the two agree on what a path addresses. The bracket
    // of that node covers the annotation printed above
    sb.append(printPart(t.wildcard));
    return mark(sb.toString());
  }

  @Override
  public String visitArrayType(Type.ArrayType t, @Nullable Void unused) {
    StringBuilder sb = new StringBuilder();
    sb.append(descend(TypePath.Step.arrayElement(), t.elemtype));
    sb.append(' ');
    appendNullableAnnotationIfPresent(t, sb);
    return mark(sb.append("[]").toString());
  }

  @Override
  public String visitErrorType(Type.ErrorType t, @Nullable Void unused) {
    // javac reports an unresolved type before NullAway runs, so a type printed here holds none
    return mark(t.tsym.getSimpleName().toString()); // diff-coverage: ignore -- javac stops first
  }

  @Override
  public String visitType(Type t, @Nullable Void s) {
    return mark(t.toString());
  }
}
