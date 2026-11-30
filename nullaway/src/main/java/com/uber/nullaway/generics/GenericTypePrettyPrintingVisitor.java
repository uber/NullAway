package com.uber.nullaway.generics;

import static java.util.stream.Collectors.joining;

import com.google.errorprone.VisitorState;
import com.google.errorprone.fixes.SuggestedFix;
import com.google.errorprone.fixes.SuggestedFixes;
import com.sun.tools.javac.code.Attribute;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Kinds;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.TypeTag;
import com.sun.tools.javac.code.Types;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A visitor that pretty prints a generic type including its type-use nullability annotations, for
 * use in error messages.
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

  /**
   * The positions whose printed form is bracketed, in the order the caller numbers them. At most
   * ten, since an index is printed as one digit. Two entries may reach one node, which is then
   * bracketed once with both indices. An entry is {@code null} where the caller has a position for
   * the other side of the comparison and none here, which keeps the indices of the two sides
   * aligned.
   */
  private final List<@Nullable TypePath> markedPaths;

  /** The position of the node being printed, maintained as the visitor descends. */
  private TypePath currentPath = TypePath.root();

  /**
   * Where the names of classes and annotations are imported for a fix that pastes the printed type,
   * or {@code null} where the type is only shown, under simple names.
   */
  private final SuggestedFix.@Nullable Builder fix;

  /**
   * Whether the {@code @Nullable} on the base type is left out because the declaration the fix
   * rewrites states it among its modifiers, outside the type tree the fix replaces. The base type
   * is the leftmost type the type tree names, where javac attaches such a modifier: the type itself
   * or, for an array, its innermost element type, and for an inner class the outermost enclosing
   * type printed before it.
   */
  private final boolean omitBaseAnnotation;

  /**
   * Whether an array prints as a declaration spells it, {@code String[]}, rather than with the
   * space the {@code source:} and {@code target:} lines put before an unannotated dimension, {@code
   * String []}.
   */
  private final boolean sourceSpelling;

  GenericTypePrettyPrintingVisitor(VisitorState state) {
    this(state, List.of());
  }

  GenericTypePrettyPrintingVisitor(VisitorState state, List<@Nullable TypePath> markedPaths) {
    this(state, markedPaths, null, false, false);
  }

  private GenericTypePrettyPrintingVisitor(
      VisitorState state,
      List<@Nullable TypePath> markedPaths,
      SuggestedFix.@Nullable Builder fix,
      boolean omitBaseAnnotation,
      boolean sourceSpelling) {
    this.state = state;
    this.markedPaths = markedPaths;
    this.fix = fix;
    this.omitBaseAnnotation = omitBaseAnnotation;
    this.sourceSpelling = sourceSpelling;
  }

  /**
   * Returns {@code type} printed as source code for {@code fix} to paste into the compilation unit
   * {@code state} is in: a class or annotation that a simple name does not reach there is imported
   * by {@code fix}, or qualified where an import would clash. NullAway's synthetic
   * {@code @Nullable} prints as JSpecify's.
   *
   * @param omitBaseAnnotation whether to leave out the {@code @Nullable} of the base type, the
   *     leftmost type the declaration's type tree names, because the declaration states it among
   *     its modifiers
   */
  static String printForFix(
      Type type, VisitorState state, SuggestedFix.Builder fix, boolean omitBaseAnnotation) {
    return type.accept(
        new GenericTypePrettyPrintingVisitor(state, List.of(), fix, omitBaseAnnotation, true),
        null);
  }

  /**
   * Returns {@code type} as a {@code possible fix:} line names it: under simple names, as the
   * {@code source:} and {@code target:} lines print it, with each array spelled as a declaration
   * writes it.
   */
  static String printForFixLine(Type type, VisitorState state) {
    return type.accept(
        new GenericTypePrettyPrintingVisitor(state, List.of(), null, false, true), null);
  }

  /**
   * Returns the type-use annotation on {@code type} itself that the printer prints, or {@code null}
   * if it prints none. The printer prints the first annotation whose simple name is {@code
   * Nullable} and drops every other one, including a nullable annotation of another name.
   */
  static Attribute.@Nullable TypeCompound printedAnnotation(Type type) {
    for (Attribute.TypeCompound compound : type.getAnnotationMirrors()) {
      if (compound.type.tsym.getSimpleName().contentEquals("Nullable")) {
        return compound;
      }
    }
    return null;
  }

  /**
   * Returns whether the printer prints {@code compound} as it is written: its simple name is {@code
   * Nullable}, and it has no element values, which the printer never writes. So {@code @Nullable}
   * is reproduced and {@code @Nullable("reason")} is not.
   */
  static boolean reproduces(Attribute.TypeCompound compound) {
    return compound.type.tsym.getSimpleName().contentEquals("Nullable")
        && compound.values.isEmpty();
  }

  /**
   * Returns whether the printer prints every type-use annotation on {@code type} itself as it is
   * written, which holds where there is none, or one that {@link #reproduces}. A wildcard's own
   * annotations are never printed, so a wildcard holds this only where it has none.
   */
  static boolean printsEveryAnnotation(Type type) {
    List<Attribute.TypeCompound> annotations = type.getAnnotationMirrors();
    return annotations.isEmpty()
        || (!(type instanceof Type.WildcardType)
            && annotations.size() == 1
            && reproduces(annotations.get(0)));
  }

  /**
   * Returns whether the printer prints the enclosing type of {@code t} before its name, as in
   * {@code Outer<String>.Inner}. It does for a member class with an enclosing instance, as javac's
   * {@code ClassType.toString} does. A local class has no name qualified by its enclosing type, so
   * it prints under its simple name even where it has an enclosing instance.
   */
  static boolean printsEnclosingType(Type.ClassType t) {
    return t.getEnclosingType().hasTag(TypeTag.CLASS) && t.tsym.owner.kind == Kinds.Kind.TYP;
  }

  /**
   * Returns the name to print for {@code symbol}, a class not printed inside its enclosing type or
   * an annotation type.
   */
  private String name(Symbol.TypeSymbol symbol) {
    return fix == null
        ? symbol.getSimpleName().toString()
        : SuggestedFixes.qualifyType(state, fix, symbol);
  }

  /** Returns the name to print for the nullable annotation {@code annotationType}. */
  private String annotationName(Type annotationType) {
    if (fix != null && GenericsChecks.isSyntheticNullnessAnnotation(annotationType)) {
      return SuggestedFixes.qualifyType(state, fix, "org.jspecify.annotations.Nullable");
    }
    return name(annotationType.tsym);
  }

  /**
   * Whether {@code t}, the node being printed, is the base type: the leftmost type the printed type
   * names. That node is reached from the root through array elements and enclosing types only, and
   * is neither an array nor a class printed after its enclosing type.
   */
  private boolean isBase(Type t) {
    return !(t instanceof Type.ArrayType)
        && !(t instanceof Type.ClassType classType && printsEnclosingType(classType))
        && currentPath.steps().stream()
            .allMatch(
                step ->
                    step.kind() == TypePath.Step.Kind.ARRAY_ELEMENT
                        || step.kind() == TypePath.Step.Kind.ENCLOSING_TYPE);
  }

  /** Brackets {@code printed} when the node being printed sits at one of the requested paths. */
  private String mark(String printed) {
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

  /** Strips the bracket around {@code printed}, where the whole of it is one marked node. */
  private static String withoutOuterMark(String printed) {
    int text = printed.indexOf(MARK_TEXT);
    return printed.length() > 2
            && printed.charAt(0) == MARK_START
            && text > 0
            && printed.charAt(printed.length() - 1) == MARK_END
        ? printed.substring(text + 1, printed.length() - 1)
        : printed;
  }

  /** Prints {@code child}, which {@code step} descends to from the node being printed. */
  private String descend(TypePath.Step step, Type child) {
    TypePath enclosingPath = currentPath;
    currentPath = enclosingPath.then(step);
    try {
      return child.accept(this, null);
    } finally {
      currentPath = enclosingPath;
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
    boolean printsEnclosingType = printsEnclosingType(t);
    if (printsEnclosingType) {
      sb.append(descend(TypePath.Step.enclosingType(), t.getEnclosingType())).append('.');
    }
    String className = printsEnclosingType ? t.tsym.getSimpleName().toString() : name(t.tsym);
    // a type annotation on a qualified name goes before its last segment: Map.@Nullable Entry
    int lastDot = className.lastIndexOf('.');
    sb.append(className, 0, lastDot + 1);
    appendNullableAnnotationIfPresent(t, sb);
    sb.append(className, lastDot + 1, className.length());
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
   * Appends {@code "@Nullable "} to {@code sb} if {@code t} has the annotation {@link
   * #printedAnnotation} returns. We ignore all other type use annotations, including
   * {@code @NonNull} as it is the default
   */
  private void appendNullableAnnotationIfPresent(Type t, StringBuilder sb) {
    Attribute.TypeCompound compound = printedAnnotation(t);
    if (compound != null && !(omitBaseAnnotation && isBase(t))) {
      sb.append('@').append(annotationName(compound.type)).append(' ');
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
    return t.getBounds().stream()
        .map(type -> ((Type) type).accept(this, null))
        .collect(joining(" & "));
  }

  @Override
  public String visitCapturedType(Type.CapturedType t, @Nullable Void s) {
    StringBuilder sb = new StringBuilder();
    appendNullableAnnotationIfPresent(t, sb);
    sb.append("capture of ");
    // no step: a captured wildcard and the wildcard it captured are one node, which is also how
    // GenericsUtils.asWildcard reads them, so the two agree on what a path addresses. One node
    // takes one bracket, and it is the outer one, which covers the annotation printed above
    sb.append(withoutOuterMark(t.wildcard.accept(this, null)));
    return mark(sb.toString());
  }

  @Override
  public String visitArrayType(Type.ArrayType t, @Nullable Void unused) {
    StringBuilder sb = new StringBuilder();
    sb.append(descend(TypePath.Step.arrayElement(), t.elemtype));
    StringBuilder annotation = new StringBuilder();
    appendNullableAnnotationIfPresent(t, annotation);
    if (!sourceSpelling || annotation.length() > 0) {
      sb.append(' ');
    }
    return mark(sb.append(annotation).append("[]").toString());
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
