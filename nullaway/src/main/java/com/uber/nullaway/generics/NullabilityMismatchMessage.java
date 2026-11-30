package com.uber.nullaway.generics;

import static com.uber.nullaway.generics.TypeMetadataBuilder.TYPE_METADATA_BUILDER;

import com.google.common.base.Verify;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.Sets;
import com.google.errorprone.VisitorState;
import com.google.errorprone.fixes.SuggestedFix;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreePath;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Symtab;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import com.sun.tools.javac.tree.JCTree;
import com.sun.tools.javac.util.ListBuffer;
import com.uber.nullaway.Config;
import com.uber.nullaway.Nullness;
import com.uber.nullaway.handlers.Handler;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.lang.model.element.ElementKind;
import javax.lang.model.type.TypeKind;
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
 *     possible fix: declare m as Map&lt;? extends Object, String&gt;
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
 * the target type, {@code path} where in the type one difference sits, {@code note} a fact about
 * the source that its printed form does not show, and {@code possible fix} a declaration whose
 * rewritten type the check accepts, which callers or other assignments may still reject. Java
 * constructs are named in the terms of the JLS, as {@code type argument for K of Map}, {@code upper
 * bound of wildcard}, and {@code component type}, and nullness in those of JSpecify. Where there
 * are several differences, each gets a numbered entry with its own {@code path}, {@code source},
 * and {@code target}, five at most, and {@code and N more differing positions, not listed} counts
 * the rest. The keys of the type lines are padded to one width, so the types of one message start
 * in the same column.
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
 * argument must have the same nullness in source and target. Where the target bounds a {@code ?
 * super} wildcard, the target side reads {@code a supertype of} that bound.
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
 * written type does not hold. Where the source is viewed as a supertype at the root and the node is
 * not in the written type, that view is printed as {@code source supertype} and carries the carets.
 * Below the root, as for an element of {@code List<Sub>}, no view is printed, and such a node gets
 * no source caret. Two differences below one printed node share its caret, numbered for each.
 *
 * <p>A note explains itself in the entities the message already shows. Where the source wildcard is
 * marked on a printed type, the type the reader wrote or the {@code source supertype} line, the
 * note prints the class the wildcard is a type argument of, names the type parameter the wildcard
 * takes its upper bound from, and states that bound with the class's other type arguments
 * substituted, except a wildcard, whose type parameter keeps its name. Every other type argument
 * whose printed form contains {@code ?} or {@code <}, such as a wildcard or a parameterized type,
 * is printed as {@code ...}, so the one {@code ?} printed is the wildcard meant and a long type is
 * not repeated. The check compares the wildcard as the class the target names holds it, so where a
 * subclass bounds the type parameter otherwise, the bound of the printed class can have another
 * nullness than the first line states, and then there is no note. Where it is marked on neither, as
 * below the root of a supertype view, the type parameter belongs to a declaration this message
 * never prints, and the note states the bound and stops. A note for a captured wildcard states the
 * upper bound the check compared, and names a type parameter only where the caret's position on a
 * printed type is the one the capture instantiates. Where the node is one a side does not print, as
 * with the bound an unbounded wildcard leaves implicit, the caret rises to the deepest node that
 * side does print, and for the source a {@code note} says what the reader cannot see there.
 *
 * <h2>The fixes</h2>
 *
 * <p>A {@code possible fix} line names the declaration it rewrites and the type it declares: the
 * source variable with explicit wildcard bounds, or the target variable with {@code @Nullable}
 * added. Each candidate is checked before it is printed: it is passed to the predicate that
 * rejected the assignment, and it has to print as Java a reader could write, since a type the check
 * accepts may still print {@code capture of ?}. Where both candidates pass, the message lists them
 * under {@code possible fixes}, the source first, each with the condition under which it is the
 * right one.
 *
 * <p>The source fix of a local or resource variable of the compilation unit being analyzed is
 * checked once more: the rewrite makes the variable's type less nullable, so the values assigned to
 * it, its initializer and the right-hand side of each assignment to it, are the only
 * pseudo-assignments it can break. The source fix is offered only where the check is shown to
 * accept each of them against the rewritten type. Each branch of a conditional expression counts as
 * a value of its own, and a raw value is accepted, as the check skips it. A lambda, a method
 * reference, or a generic call or diamond whose inference the check has not run yet cannot be shown
 * accepted, so a variable holding one gets no source fix. The elements an enhanced {@code for} loop
 * gives its variable count as accepted, since no generic check compares them with its type. Only
 * the source fix comes with an Error Prone fix that makes the edit, and only where the variable is
 * a local other than an enhanced {@code for} variable, and its declaration writes its type out
 * before the name and declares no other variable. A run that suggests suppressions asks for the
 * suppression instead. A parameter or a field gets the line without the check or the edit: its type
 * is a contract that callers, overriders, and other assignments rely on, and the check that accepts
 * the rewrite consults none of them. A parameter of a lambda expression gets no source fix, since
 * the functional interface fixes its type. A variable of any other kind gets none either; {@link
 * #FIXABLE_SOURCE_KINDS} gives the reason for each. The target fix never gets the edit, since the
 * rewritten variable may be read as a source anywhere in its scope.
 *
 * <p>The two candidates differ in what they presume. Writing an explicit bound on a wildcard the
 * source declaration already writes is a mechanical fix of that wildcard, so it is offered wherever
 * it works. Changing the target type is a claim about which side of a contract is wrong, which this
 * class cannot know, so it comes with two limits: it is offered only where the target type is
 * written at the diagnostic itself, as it is in a variable declaration, and it only ever adds
 * {@code @Nullable}. At a call the target type comes from a signature somewhere else, and proposing
 * an edit to it would be a guess at what that signature is for; taking a {@code @Nullable} away
 * would be a guess of the same kind about a contract the author stated on purpose.
 *
 * <p>A fix also has to survive printing. The printer shows an annotation named {@code Nullable}
 * without its element values, shows none on a wildcard, and drops every other type-use annotation,
 * a custom nullable annotation of another name included. It also writes the dimensions of a nested
 * array in the reverse of the order a declaration gives them. So a fix is not offered where the
 * declared type it replaces or the type it declares carries an annotation the printer would drop or
 * change, such as {@code @Nullable("reason")}, an annotated wildcard, or an annotation on a
 * dimension of a nested array.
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

  /** How many mismatches a message lists before it says only how many more there are. */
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
   * The text of a diagnostic and the fixes to attach to it.
   *
   * @param message the text
   * @param fixes each an alternative edit after which the check accepts the pseudo-assignment, in
   *     the order the text names them
   */
  record Report(String message, List<SuggestedFix> fixes) {}

  /**
   * Builds the diagnostic for an assignment, a return, or an argument the nullability check
   * rejected.
   *
   * @param targetType the type the pseudo-assignment assigns to
   * @param sourceType the type of the value assigned
   * @param targetTypeDeclaration the declaration of a variable whose type is {@code targetType}
   *     where the diagnostic is reported at it, which admits a fix of the target type; {@code null}
   *     elsewhere
   * @param sourceExpression the expression whose type is {@code sourceType}, which admits a fix of
   *     the declaration it names; {@code null} where there is none
   */
  Report build(
      Type targetType,
      Type sourceType,
      @Nullable VariableTree targetTypeDeclaration,
      @Nullable ExpressionTree sourceExpression) {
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
    MarkedType source =
        markedTypeLines(
            SOURCE_LABEL,
            TYPE_LABEL_WIDTH,
            sourceType,
            carets(listed, NullabilityMismatches.Mismatch::sourceCaret),
            numbered);
    Type viewedSource = sharedView(listed);
    int labelWidth = TYPE_LABEL_WIDTH;
    Type printedView = null;
    if (source.marksPlaced() == listed.size() || viewedSource == null) {
      message.append(source.lines());
    } else {
      printedView = viewedSource;
      // a node the check compared is at no position of the type the reader wrote, so the view of
      // it the check did compare is printed too and carries the carets
      labelWidth = SOURCE_SUPERTYPE_LABEL.length();
      message.append(
          markedTypeLines(SOURCE_LABEL, labelWidth, sourceType, List.of(), numbered).lines());
      message.append(
          markedTypeLines(
                  SOURCE_SUPERTYPE_LABEL,
                  labelWidth,
                  viewedSource,
                  carets(listed, mismatch -> printedViewCaret(mismatch, viewedSource)),
                  numbered)
              .lines());
    }
    message.append(
        markedTypeLines(
                TARGET_LABEL,
                labelWidth,
                targetType,
                carets(listed, NullabilityMismatches.Mismatch::targetCaret),
                numbered)
            .lines());
    for (int i = 0; i < listed.size(); i++) {
      message.append(mismatchDetail(listed.get(i), numbered ? i + 1 : 0, sourceType, printedView));
    }
    // a numbered entry stands apart from the next, so the list stays readable, and what follows
    // the list stands apart from it in the same way
    String separator = numbered ? "\n" : "";
    if (mismatches.size() > listed.size()) {
      message.append(
          String.format(
              "%s\n  and %d more differing position%s, not listed",
              separator,
              mismatches.size() - listed.size(),
              mismatches.size() - listed.size() == 1 ? "" : "s"));
    }
    Symbol.VarSymbol sourceVariable = sourceVariable(sourceExpression, sourceType);
    // the declared type is checked as well as the rewritten one, since a rewrite builds new nodes
    // and drops an annotation the declaration writes on the node it replaces
    Type rewrittenSourceType =
        (sourceVariable == null || !isDeclarable(sourceVariable.type))
            ? null
            : sourceTypeFix(targetType, sourceType, mismatches);
    TreePath sourceDeclaration = null;
    // the type of a parameter or a field is a contract that callers, overriders, and other
    // assignments rely on, and the check that accepts the rewrite consults none of them
    if (sourceVariable != null
        && rewrittenSourceType != null
        && LocalVariableDeclarations.isLocalOrResource(sourceVariable)) {
      if (valuesAccept(sourceVariable, rewrittenSourceType)) {
        sourceDeclaration =
            checks
                .localVariableDeclarations()
                .find(sourceVariable, state.getPath().getCompilationUnit());
      } else {
        // a value the variable holds rejects the rewrite, or may, so the fix could move the error
        rewrittenSourceType = null;
      }
    }
    Symbol.VarSymbol targetVariable =
        targetTypeDeclaration == null ? null : ASTHelpers.getSymbol(targetTypeDeclaration);
    Type rewrittenTargetType =
        (targetVariable == null || !isDeclarable(targetVariable.type))
            ? null
            : targetTypeFix(targetType, sourceType, mismatches);
    List<SuggestedFix> fixes = new ArrayList<>();
    if (sourceVariable != null && rewrittenSourceType != null) {
      message.append(separator);
      if (targetVariable != null && rewrittenTargetType != null) {
        message.append(
            String.format(
                "\n  possible fixes:\n    if %s never holds null: %s\n    if it may: %s",
                sourceVariable.getSimpleName(),
                declaration(sourceVariable, rewrittenSourceType),
                declaration(targetVariable, rewrittenTargetType)));
      } else {
        message
            .append("\n  possible fix: ")
            .append(declaration(sourceVariable, rewrittenSourceType));
      }
      // a loop variable's line is offered because no check compares the loop's elements with
      // its type, so no error can move to them; an edit would rest on that missing check rather
      // than on a check that passed, so none is attached
      if (sourceDeclaration != null
          && !checks.localVariableDeclarations().isLoopVariable(sourceVariable)) {
        addSourceFixEdit(fixes, sourceDeclaration, rewrittenSourceType);
      }
    } else if (targetVariable != null && rewrittenTargetType != null) {
      // the target's uses as a source can be anywhere, and the check that accepts the rewrite
      // consults none of them, so the fix gets no edit
      message
          .append(separator)
          .append("\n  possible fix: ")
          .append(declaration(targetVariable, rewrittenTargetType));
    }
    return new Report(message.toString(), fixes);
  }

  /** Returns {@code declare <variable> as <type>}, the text of a fix. */
  private String declaration(Symbol.VarSymbol variable, Type type) {
    return String.format(
        "declare %s as %s",
        variable.getSimpleName(), GenericTypePrettyPrintingVisitor.printForFixLine(type, state));
  }

  /**
   * Whether the check is shown to accept against {@code type} every value assigned to {@code
   * variable}, a local or resource variable of the compilation unit being analyzed: its initializer
   * and the right-hand side of each assignment to it. The elements an enhanced {@code for} loop
   * gives its variable count as accepted, since no generic check compares them with its type.
   * Returns {@code false} where one value is rejected or its type cannot be computed.
   */
  private boolean valuesAccept(Symbol.VarSymbol variable, Type type) {
    LocalVariableDeclarations declarations = checks.localVariableDeclarations();
    // a value whose acceptance is kept needs no path, so a path is rebuilt only where the check
    // runs
    Function<TreePath, TreePath> onSite = LocalVariableDeclarations.onSite(state.getPath());
    boolean everyValueAccepts = true;
    for (TreePath recorded :
        declarations.assignedValues(variable, state.getPath().getCompilationUnit())) {
      Boolean accepted =
          declarations.acceptance(
              recorded.getLeaf(),
              type,
              () -> {
                TreePath value = onSite.apply(recorded);
                return checks.acceptsValueOfLocal(type, value, state.withPath(value));
              });
      if (Boolean.FALSE.equals(accepted)) {
        return false;
      }
      // an unknown value already leaves the fix out; the values after it are still checked so that
      // their definite results are kept for the next diagnostic that reads the variable
      everyValueAccepts &= accepted != null;
    }
    return everyValueAccepts;
  }

  /**
   * Adds to {@code fixes} the edit that declares the local variable at {@code declarationPath},
   * whose values all accept {@code type}, with {@code type}, where the declaration writes its type
   * out before the name and declares no other variable, and the run does not suggest suppressions.
   */
  private void addSourceFixEdit(List<SuggestedFix> fixes, TreePath declarationPath, Type type) {
    if (config.suggestSuppressions()) {
      // the run asks for the suppression ErrorBuilder adds after these fixes, and patching
      // applies only the first fix of a diagnostic
      return;
    }
    VariableTree declaration = (VariableTree) declarationPath.getLeaf();
    Tree typeTree = declaration.getType();
    if (typeTree == null || ASTHelpers.hasImplicitType(declaration, state)) {
      return; // diff-coverage: ignore -- javac versions differ in whether var gets a type tree
    }
    // in `List<?> a[]` the type tree spans the name, which replacing it would overwrite
    if (checks.localVariableDeclarations().sharesTypeTree(declaration)
        || state.getEndPosition(typeTree) > ((JCTree) declaration).pos) {
      return;
    }
    SuggestedFix.Builder fix = SuggestedFix.builder();
    String printed =
        GenericTypePrettyPrintingVisitor.printForFix(
            type, state.withPath(declarationPath), fix, hasNullableModifier(declaration));
    fixes.add(fix.replace(typeTree, printed).build());
  }

  /**
   * Whether {@code declaration} writes a nullable annotation among its modifiers, where a type-use
   * annotation applies to the base type and lies outside the type tree.
   */
  private boolean hasNullableModifier(VariableTree declaration) {
    for (AnnotationTree annotation : declaration.getModifiers().getAnnotations()) {
      Symbol annotationSymbol = ASTHelpers.getSymbol(annotation.getAnnotationType());
      if (annotationSymbol != null
          && Nullness.isNullableAnnotation(
              annotationSymbol.getQualifiedName().toString(), config)) {
        return true;
      }
    }
    return false;
  }

  /**
   * The kinds of variable that can get a source fix. The type of a local or resource variable is
   * not a contract, so it gets the fix where each of its values is shown to accept the rewrite. The
   * type of a parameter or a field is a contract, so it gets the line as text, with no check of its
   * values and no edit; a parameter of a lambda expression gets none (see {@link
   * #isLambdaParameter}). The other kinds get none:
   *
   * <ul>
   *   <li>a pattern variable takes its value from the expression the pattern matches, which the
   *       value check of a local does not cover;
   *   <li>a catch parameter has a type that takes no type arguments (JLS 8.1.2, 14.20), so it is
   *       never the source of a generic mismatch;
   *   <li>an enum constant has the type of its enum, which declares no type parameters (JLS 8.9),
   *       so no bound written on it can change the mismatch;
   *   <li>a record component is read through its field or its accessor, so no source expression
   *       names it.
   * </ul>
   */
  private static final ImmutableSet<ElementKind> FIXABLE_SOURCE_KINDS =
      Sets.immutableEnumSet(
          ElementKind.LOCAL_VARIABLE,
          ElementKind.RESOURCE_VARIABLE,
          ElementKind.PARAMETER,
          ElementKind.FIELD);

  /**
   * Returns the variable {@code sourceExpression} reads, where it is of a kind in {@link
   * #FIXABLE_SOURCE_KINDS} and is declared in the compilation unit being analyzed with the very
   * type {@code sourceType}, so that a rewrite of that type is a rewrite of the declaration; {@code
   * null} otherwise.
   */
  private Symbol.@Nullable VarSymbol sourceVariable(
      @Nullable ExpressionTree sourceExpression, Type sourceType) {
    if (sourceExpression == null
        || !(ASTHelpers.getSymbol(ASTHelpers.stripParentheses(sourceExpression))
            instanceof Symbol.VarSymbol variable)
        || !FIXABLE_SOURCE_KINDS.contains(variable.getKind())
        || isLambdaParameter(variable)) {
      return null;
    }
    // a member read through a parameterized receiver has a type the declaration does not state,
    // such as the List<String> a field declared List<T> has in a Box<String>
    if (!GenericsChecks.prettyTypeForError(variable.type, state)
        .equals(GenericsChecks.prettyTypeForError(sourceType, state))) {
      return null;
    }
    Symbol.ClassSymbol outermostClass = variable.outermostClass();
    return outermostClass != null
            && outermostClass.sourcefile != null
            && outermostClass.sourcefile.equals(
                state.getPath().getCompilationUnit().getSourceFile())
        ? variable
        : null;
  }

  /**
   * Whether {@code variable} is a parameter of a lambda expression enclosing the site being
   * analyzed, which is where a read of it can be. The functional interface fixes the type of such a
   * parameter: javac rejects a declared type the function type does not have (JLS 15.27.3), and
   * NullAway reports one that differs from it only in nullness, as {@code List<? extends Object>}
   * for {@code List<?>}, as a parameter that does not match the one it overrides. So a rewrite of
   * its type moves the error rather than fixing it.
   */
  private boolean isLambdaParameter(Symbol.VarSymbol variable) {
    if (variable.getKind() != ElementKind.PARAMETER) {
      return false;
    }
    for (TreePath path = state.getPath(); path != null; path = path.getParentPath()) {
      if (path.getLeaf() instanceof LambdaExpressionTree lambda) {
        for (VariableTree parameter : lambda.getParameters()) {
          if (variable.equals(ASTHelpers.getSymbol(parameter))) {
            return true;
          }
        }
      }
    }
    return false;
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
                "%s and %d other differing position%s",
                first.path().describe(), others, others == 1 ? "" : "s");
    String exactly =
        mustMatchExactly(first)
            ? "a non-wildcard type argument must have the same nullness in source and target; "
            : "";
    return String.format(
        "incompatible nullability in %s: %ssource has %s where target requires %s",
        where,
        exactly,
        GenericsChecks.prettyTypeForError(first.sourceNode(), state),
        targetRequirement(first));
  }

  /**
   * Whether {@code mismatch} is a non-null type argument where the target has a {@code @Nullable}
   * one, which reads as a false subtype claim, since every {@code String} is a {@code @Nullable
   * String}; what fails there is that a non-wildcard type argument must have the same nullness in
   * source and target.
   */
  private boolean mustMatchExactly(NullabilityMismatches.Mismatch mismatch) {
    return mismatch.relation() == NullabilityMismatches.Relation.SAME
        && checks.isNullableAnnotated(mismatch.targetNode())
        && !checks.isNullableAnnotated(mismatch.sourceNode());
  }

  /**
   * Names what the target requires of the source at {@code mismatch}: the target node, or for the
   * lower bound of a {@code ? super} wildcard, a supertype of it.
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
    String printed = type.accept(new GenericTypePrettyPrintingVisitor(state, paths), null);
    StringBuilder stripped = new StringBuilder();
    StringBuilder carets = new StringBuilder();
    StringBuilder numbers = new StringBuilder();
    int marks = 0;
    int i = 0;
    while (i < printed.length()) {
      char c = printed.charAt(i);
      if (c != GenericTypePrettyPrintingVisitor.MARK_START || i + 1 >= printed.length()) {
        stripped.append(c);
        i++;
        continue;
      }
      // one node may carry several indices, where two mismatches share its caret
      List<String> indices = new ArrayList<>();
      i++;
      while (i < printed.length()
          && printed.charAt(i) != GenericTypePrettyPrintingVisitor.MARK_TEXT) {
        indices.add(Integer.toString(printed.charAt(i) - '0' + 1));
        i++;
      }
      i++;
      int start = stripped.length();
      while (i < printed.length()
          && printed.charAt(i) != GenericTypePrettyPrintingVisitor.MARK_END) {
        stripped.append(printed.charAt(i));
        i++;
      }
      i++;
      padTo(carets, start).append("^".repeat(Math.max(stripped.length() - start, 1)));
      padTo(numbers, start).append(String.join(",", indices));
      marks += indices.size();
    }
    String prefix = "  " + padTo(new StringBuilder(label + ":"), labelWidth + 1) + " ";
    // the printer brackets what it was asked to, and this removes any marker regardless: nothing a
    // caller marks may put a control character in front of a reader
    String line =
        "\n"
            + prefix
            + stripped
                .toString()
                .replace(String.valueOf(GenericTypePrettyPrintingVisitor.MARK_START), "")
                .replace(String.valueOf(GenericTypePrettyPrintingVisitor.MARK_TEXT), "")
                .replace(String.valueOf(GenericTypePrettyPrintingVisitor.MARK_END), "");
    if (carets.length() > 0) {
      line += "\n" + " ".repeat(prefix.length()) + carets;
      if (numbered) {
        line += "\n" + " ".repeat(prefix.length()) + numbers;
      }
    }
    return new MarkedType(line, marks);
  }

  /**
   * A printed type and the number of requested positions the printer marked in it, counting a node
   * that carries several of them once for each.
   */
  private record MarkedType(String lines, int marksPlaced) {}

  /** Pads {@code line} with spaces up to {@code column}, so the next run starts there. */
  private static StringBuilder padTo(StringBuilder line, int column) {
    if (line.length() < column) {
      line.append(" ".repeat(column - line.length()));
    }
    return line;
  }

  /**
   * Returns where {@code mismatch} is marked on the {@code source supertype} line that prints
   * {@code printedView}, or {@code null} where it is not marked there or no such line is printed.
   */
  private @Nullable TypePath printedViewCaret(
      NullabilityMismatches.Mismatch mismatch, @Nullable Type printedView) {
    Type view = mismatch.viewedSource();
    return printedView != null && view != null && ASTHelpers.isSameType(view, printedView, state)
        ? mismatch.viewCaret()
        : null;
  }

  /**
   * Returns the lines that describe one mismatch below the two types: for a numbered entry its
   * position and the pair the first line names only for the first entry, and for any mismatch the
   * note about the source wildcard where there is one.
   *
   * @param sourceType the source type the {@code source} line prints
   * @param printedView the view of the source the {@code source supertype} line prints, or {@code
   *     null} where no such line is printed
   */
  private String mismatchDetail(
      NullabilityMismatches.Mismatch mismatch,
      int number,
      Type sourceType,
      @Nullable Type printedView) {
    String header = number == 0 ? "  " : "  " + number + ". ";
    String body = " ".repeat(header.length());
    StringBuilder detail = new StringBuilder();
    if (number != 0) {
      detail.append("\n\n").append(header).append("path: ").append(mismatch.path().describe());
      detail.append("\n").append(body).append(SOURCE_LABEL).append(": ");
      detail.append(GenericsChecks.prettyTypeForError(mismatch.sourceNode(), state));
      detail.append("\n").append(body).append(TARGET_LABEL).append(": ");
      detail.append(targetRequirement(mismatch));
      if (mustMatchExactly(mismatch)) {
        detail.append(
            " (a non-wildcard type argument must have the same nullness in source and target)");
      }
    }
    String note = boundOriginNote(mismatch, sourceType, printedView);
    if (note != null) {
      detail.append("\n").append(body).append("note: ").append(note);
    }
    return detail.toString();
  }

  /**
   * Says what upper bound the source wildcard has and, where the message prints the type parameter
   * it comes from, names that parameter; returns {@code null} where the printed node is not a
   * wildcard, its bound is written out, or the bound the note would state disagrees with the
   * nullness the check found.
   *
   * <p>A wildcard with no explicit upper bound and a captured one both take a bound the printed
   * type does not state, and a reader who is not told what it is reads the two bounds as a
   * contradiction. For a captured wildcard the note also says when the class of the type parameter
   * it names is unannotated, which is what makes the bound {@code @Nullable} and the one thing
   * about the situation a reader can go and change. Unannotated is NullAway's own sense of the
   * word: a class outside {@code @NullMarked} code, and also one the configuration names as
   * unannotated.
   */
  private @Nullable String boundOriginNote(
      NullabilityMismatches.Mismatch mismatch, Type sourceType, @Nullable Type printedView) {
    // the node the caret sits on, not the one that differs: the note answers a reader who is
    // looking at a wildcard and reading that the source has a bound the wildcard does not print
    Type printedNode = mismatch.sourcePrintedNode();
    Type.WildcardType wildcard = GenericsUtils.asWildcard(printedNode);
    if (wildcard == null) {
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
    TypePath.Step reachingStep =
        caret == null || caret.isRoot() ? null : caret.steps().get(caret.steps().size() - 1);
    // the class the wildcard is a type argument of, printed so the reader can find that ?
    PrintedHolder holder = null;
    if (printed != null
        && caret != null
        && reachingStep != null
        && reachingStep.kind() == TypePath.Step.Kind.TYPE_ARGUMENT
        && nodeAt(printed, caret.steps().subList(0, caret.steps().size() - 1))
            instanceof Type.ClassType holderClass) {
      holder =
          new PrintedHolder(
              holderClass,
              reachingStep.index(),
              reachingStep.formal(),
              boundWithStatedArgumentsSubstituted(holderClass, reachingStep.index()));
    }
    Type.TypeVar formalTypeVariable = holder == null ? null : holder.formal();
    Symbol.ClassSymbol owner = typeVariableOwner(formalTypeVariable);
    // the check compares the wildcard as the class the target names holds it, and where that class
    // bounds its type parameter otherwise than the holder does, a note about the holder's type
    // parameter would contradict the first line (#2206)
    NullabilityMismatches.HiddenBound hidden = mismatch.sourceHiddenBound();
    boolean declaredBoundAgrees =
        holder != null
            && (hidden == null
                || hasNullnessAt(holder.declaredBound(), hidden.steps(), mismatch.sourceNode()));
    if (printedNode instanceof Type.CapturedType capture) {
      return capturedWildcardNote(
          capture,
          wildcard,
          holder == null ? null : holder.type(),
          declaredBoundAgrees ? formalTypeVariable : null,
          owner,
          hidden == null ? null : hidden.bound());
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
    if (formalTypeVariable == null || owner == null || holder == null) {
      // no type parameter this message prints stands behind the bound: the wildcard sits at no
      // position of a printed type, as below the root of a supertype view (#2197), or the variable
      // it instantiates has no named owner. The note says what the bound is and leaves where it
      // came from alone. "in the source" tells it from a wildcard of the target; below the root the
      // ? itself is in a declaration this message does not print
      Type upperBound = GenericsUtils.wildcardUpperBound(wildcard, state, config, handler);
      if (printsTypeVariable(upperBound, Type.CapturedType.class::isInstance)) {
        return null;
      }
      return String.format(
          "%s in the source%s %s (JLS 5.1.10)",
          source, hasBound, GenericsChecks.prettyTypeForError(upperBound, state));
    }
    if (!declaredBoundAgrees) {
      return null;
    }
    return String.format(
        "%s in %s%s %s type parameter %s of %s, which is %s (JLS 5.1.10)",
        source,
        withOtherTypeArgumentsElided(holder.type(), holder.index()),
        hasBound,
        unbounded ? "of" : "the bound of",
        formalTypeVariable.tsym.getSimpleName(),
        owner.getSimpleName(),
        GenericsChecks.prettyTypeForError(holder.declaredBound(), state));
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
   * Returns the note for a captured wildcard: its upper bound as the check compared it, and the
   * type parameter it is the type argument for where the caller names one and the captured wildcard
   * instantiates that same one; {@code null} where the bound cannot be printed without a capture or
   * a type parameter the note does not name the class of.
   *
   * <p>The bound of a capture refers to the captures the class holds as its type arguments, its own
   * included where the type parameter's bound refers to it, as in {@code Self<T extends
   * Comparable<T>>}. Each capture among the type arguments of {@code holder} is printed as the type
   * parameter it instantiates.
   *
   * @param holder the printed class type that holds {@code capture} as a type argument, or {@code
   *     null} where the wildcard sits at no position of a printed type
   * @param formalTypeVariable the type parameter the caret's last step reaches, where its declared
   *     bound agrees with the nullness the check found; {@code null} otherwise
   * @param owner the class of {@code formalTypeVariable}, or {@code null} where it has none
   * @param comparedBound the upper bound of the capture the check compared, or {@code null} where
   *     the check did not go below the capture
   */
  private @Nullable String capturedWildcardNote(
      Type.CapturedType capture,
      Type.WildcardType wildcard,
      Type.@Nullable ClassType holder,
      Type.@Nullable TypeVar formalTypeVariable,
      Symbol.@Nullable ClassSymbol owner,
      @Nullable Type comparedBound) {
    Type upperBound =
        comparedBound != null
            ? comparedBound
            : GenericsUtils.effectiveWildcardUpperBound(capture, state, config, handler);
    String captured = "capture of " + GenericsChecks.prettyTypeForError(wildcard, state);
    // WildcardType.bound names the type parameter the wildcard was last substituted for, so it
    // only confirms the caret's type parameter and never names one by itself
    Type.TypeVar instantiated = wildcard.bound;
    if (formalTypeVariable == null
        || owner == null
        || instantiated == null
        || !instantiated.tsym.equals(formalTypeVariable.tsym)) {
      String bound = printedCapturedBound(upperBound, holder, null);
      return bound == null
          ? null
          : String.format(
              "%s is a captured wildcard whose upper bound is %s (JLS 5.1.10)", captured, bound);
    }
    String bound = printedCapturedBound(upperBound, holder, owner);
    if (bound == null) {
      return null;
    }
    String note =
        String.format(
            "%s is the captured type argument for %s of %s, whose upper bound is %s (JLS 5.1.10)",
            captured, formalTypeVariable.tsym.getSimpleName(), owner.getSimpleName(), bound);
    return GenericsUtils.fromUnannotatedMethodOrClass(
            formalTypeVariable.tsym, config, handler, state)
        ? note + String.format(", and %s is unannotated", owner.getSimpleName())
        : note;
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
   * Returns the upper bound the type parameter at {@code index} of {@code holder}'s class declares,
   * with each type argument of {@code holder} that is not a wildcard or a capture substituted for
   * its type parameter. A type parameter whose argument is a wildcard or a capture keeps its name,
   * as in {@code List<A>} for the second {@code ?} of {@code Dep<?, ?>} where {@code Dep<A, B
   * extends List<A>>}.
   */
  private Type boundWithStatedArgumentsSubstituted(Type.ClassType holder, int index) {
    List<Type> formals = holder.tsym.type.getTypeArguments();
    ListBuffer<Type> from = new ListBuffer<>();
    ListBuffer<Type> to = new ListBuffer<>();
    Iterator<Type> formal = formals.iterator();
    for (Type argument : holder.getTypeArguments()) {
      Type parameter = formal.next();
      if (GenericsUtils.asWildcard(argument) == null && !(argument instanceof Type.CapturedType)) {
        from.append(parameter);
        to.append(argument);
      }
    }
    Type declared =
        GenericsUtils.declaredUpperBound((Type.TypeVar) formals.get(index), state, config, handler);
    return TypeSubstitutionUtils.subst(
        state.getTypes(), declared, from.toList(), to.toList(), config);
  }

  /**
   * Whether the node {@code steps} reach from {@code bound} has the nullness of {@code sourceNode};
   * {@code false} where a step finds no such node. A step into an upper bound goes into the bound
   * of a wildcard, a capture, or a type variable.
   */
  private boolean hasNullnessAt(Type bound, TypePath steps, Type sourceNode) {
    Type node = bound;
    for (TypePath.Step step : steps.steps()) {
      node =
          switch (step.kind()) {
            case TYPE_ARGUMENT -> typeArgumentAt(node, step);
            case WILDCARD_UPPER_BOUND ->
                node instanceof Type.TypeVar typeVariable && !(node instanceof Type.CapturedType)
                    ? GenericsUtils.declaredUpperBound(typeVariable, state, config, handler)
                    : GenericsUtils.asWildcard(node) != null
                        ? GenericsUtils.effectiveWildcardUpperBound(node, state, config, handler)
                        : null;
            case WILDCARD_LOWER_BOUND -> {
              Type.WildcardType wildcard = GenericsUtils.asWildcard(node);
              yield wildcard != null && wildcard.kind == BoundKind.SUPER ? wildcard.type : null;
            }
            case ARRAY_ELEMENT -> node instanceof Type.ArrayType array ? array.elemtype : null;
            case ENCLOSING_TYPE ->
                node instanceof Type.ClassType classType ? classType.getEnclosingType() : null;
          };
      if (node == null) {
        return false;
      }
    }
    return checks.isNullableAnnotated(node) == checks.isNullableAnnotated(sourceNode);
  }

  /**
   * Returns the type argument {@code step} reaches in {@code node}, viewed as the class whose type
   * parameter the step names, or {@code null} where {@code node} has no such type argument.
   */
  private @Nullable Type typeArgumentAt(Type node, TypePath.Step step) {
    Type.TypeVar formal = step.formal();
    Type viewed = node;
    if (formal != null
        && formal.tsym.owner instanceof Symbol.ClassSymbol stepClass
        && !node.tsym.equals(stepClass)) {
      viewed = TypeSubstitutionUtils.asSuper(state.getTypes(), node, stepClass, config);
    }
    return viewed instanceof Type.ClassType classType
            && step.index() < classType.getTypeArguments().size()
        ? classType.getTypeArguments().get(step.index())
        : null;
  }

  /**
   * Returns the node of {@code root} that {@code steps} reach, or {@code null} where one of them
   * finds no such node.
   */
  private static @Nullable Type nodeAt(Type root, List<TypePath.Step> steps) {
    Type node = root;
    for (TypePath.Step step : steps) {
      node =
          switch (step.kind()) {
            case TYPE_ARGUMENT ->
                node instanceof Type.ClassType classType
                        && step.index() < classType.getTypeArguments().size()
                    ? classType.getTypeArguments().get(step.index())
                    : null; // diff-coverage: ignore -- the path was recorded on this type
            case WILDCARD_UPPER_BOUND, WILDCARD_LOWER_BOUND ->
                node instanceof Type.WildcardType wildcard ? wildcard.type : null;
            case ARRAY_ELEMENT -> node instanceof Type.ArrayType array ? array.elemtype : null;
            case ENCLOSING_TYPE ->
                node instanceof Type.ClassType classType ? classType.getEnclosingType() : null;
          };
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

  /**
   * Returns {@code sourceType} with an explicit upper bound written out for each unbounded wildcard
   * whose implicit {@code @Nullable} bound the target rejects, where that type is one a reader can
   * declare and the check accepts it, and {@code null} otherwise.
   */
  private @Nullable Type sourceTypeFix(
      Type targetType, Type sourceType, List<NullabilityMismatches.Mismatch> mismatches) {
    Type rewrittenSourceType = rewriteWithExplicitBounds(sourceType, mismatches);
    if (rewrittenSourceType == null || !isDeclarable(rewrittenSourceType)) {
      return null;
    }
    // the check's own comparison rather than a prediction of it: a rewrite that leaves a mismatch
    // writing a bound out does not address, such as a nullness difference on a concrete type
    // argument, would only produce the same diagnostic again
    return checks.subtypeParameterNullability(targetType, rewrittenSourceType, state)
        ? rewrittenSourceType
        : null;
  }

  /**
   * Returns {@code targetType} with {@code @Nullable} added at every rejected position, where the
   * source has {@code @Nullable} at each of them, the result is a type a reader can declare, and
   * the check accepts the source against it; {@code null} otherwise, including where a position
   * would need a {@code @Nullable} removed. Whether it is offered at all is the caller's decision,
   * which the class comment states.
   */
  private @Nullable Type targetTypeFix(
      Type targetType, Type sourceType, List<NullabilityMismatches.Mismatch> mismatches) {
    Type rewrittenTargetType = targetType;
    for (NullabilityMismatches.Mismatch mismatch : mismatches) {
      Type rewritten = withNullableAddedFrom(mismatch.sourceNode(), mismatch.targetNode());
      TypePath targetNodePath = mismatch.targetNodePath();
      if (rewritten == null || targetNodePath == null) {
        return null;
      }
      rewrittenTargetType = replaceAt(rewrittenTargetType, targetNodePath.steps(), 0, rewritten);
      if (rewrittenTargetType == null) {
        return null; // diff-coverage: ignore -- see replaceAt
      }
    }
    return isDeclarable(rewrittenTargetType)
            && checks.subtypeParameterNullability(rewrittenTargetType, sourceType, state)
        ? rewrittenTargetType
        : null;
  }

  /**
   * Returns {@code target} with {@code @Nullable} added where {@code source} carries it, or {@code
   * null} where {@code source} is not {@code @Nullable}, {@code target} already is, or the
   * annotation to copy cannot be found or is not one the printer {@linkplain
   * GenericTypePrettyPrintingVisitor#reproduces reproduces}.
   *
   * <p>The fix only ever widens what the target accepts. Taking a {@code @Nullable} away, which is
   * what the other direction would need, changes a contract the author stated on purpose, and no
   * reading of the assignment says which of the two sides meant what.
   */
  private @Nullable Type withNullableAddedFrom(Type source, Type target) {
    if (!checks.isNullableAnnotated(source) || checks.isNullableAnnotated(target)) {
      return null;
    }
    return source.getAnnotationMirrors().stream()
        .filter(annotation -> Nullness.isNullableAnnotation(annotation.type.toString(), config))
        .findFirst()
        // the copy keeps only the annotation's type, so one with element values is not copied
        .filter(GenericTypePrettyPrintingVisitor::reproduces)
        .map(annotation -> TypeSubstitutionUtils.typeWithAnnot(target, annotation.type))
        .orElse(null);
  }

  /**
   * Returns {@code type} with the node that {@code steps} reach, starting at {@code from}, replaced
   * by {@code replacement}, or {@code null} where {@code type} has no such node. A path the
   * recorder gives a target node it located always reaches a node, since the recorder follows the
   * written target by position and a replacement keeps the shape of the type.
   *
   * <p>A path names the node because one {@code Type} instance can fill several positions, as one
   * {@code String} does in {@code Map<String, String>}, and only one of them is to change.
   */
  private static @Nullable Type replaceAt(
      Type type, List<TypePath.Step> steps, int from, Type replacement) {
    if (from == steps.size()) {
      return replacement;
    }
    TypePath.Step step = steps.get(from);
    Type child =
        switch (step.kind()) {
          case TYPE_ARGUMENT ->
              type instanceof Type.ClassType classType
                      && step.index() < classType.getTypeArguments().size()
                  ? classType.getTypeArguments().get(step.index())
                  : null; // diff-coverage: ignore -- see the method comment
          case ENCLOSING_TYPE ->
              type instanceof Type.ClassType classType ? classType.getEnclosingType() : null;
          case WILDCARD_UPPER_BOUND, WILDCARD_LOWER_BOUND ->
              type instanceof Type.WildcardType wildcard
                      && wildcard.kind
                          == (step.kind() == TypePath.Step.Kind.WILDCARD_UPPER_BOUND
                              ? BoundKind.EXTENDS
                              : BoundKind.SUPER)
                  ? wildcard.type
                  : null; // diff-coverage: ignore -- see the method comment
          case ARRAY_ELEMENT ->
              type instanceof Type.ArrayType arrayType ? arrayType.elemtype : null;
        };
    if (child == null) {
      return null; // diff-coverage: ignore -- see the method comment
    }
    Type replaced = replaceAt(child, steps, from + 1, replacement);
    if (replaced == null) {
      return null; // diff-coverage: ignore -- see the method comment
    }
    return switch (step.kind()) {
      case TYPE_ARGUMENT -> {
        Type.ClassType classType = (Type.ClassType) type;
        List<Type> typeArguments = new ArrayList<>(classType.getTypeArguments());
        typeArguments.set(step.index(), replaced);
        yield TYPE_METADATA_BUILDER.createClassType(
            classType, classType.getEnclosingType(), typeArguments);
      }
      case ENCLOSING_TYPE -> {
        Type.ClassType classType = (Type.ClassType) type;
        yield TYPE_METADATA_BUILDER.createClassType(
            classType, replaced, classType.getTypeArguments());
      }
      case WILDCARD_UPPER_BOUND, WILDCARD_LOWER_BOUND ->
          TYPE_METADATA_BUILDER.createWildcardType((Type.WildcardType) type, replaced);
      case ARRAY_ELEMENT -> TYPE_METADATA_BUILDER.createArrayType((Type.ArrayType) type, replaced);
    };
  }

  /**
   * Returns {@code sourceType} with an explicit upper bound written out for every wildcard that
   * gains one, or {@code null} if there is no such wildcard.
   *
   * <p>A wildcard gains an explicit bound when it is unbounded, its implicit bound is
   * {@code @Nullable}, and the target requires a non-null class type there: writing that bound out
   * is the whole of the fix this class knows how to propose. Whether the result is worth offering
   * is decided by the caller, against the rewritten type rather than against this list.
   *
   * <p>Only a class type is written out as a bound. A type variable would have to be in scope where
   * the source type is declared, which nothing here checks; no known input reaches that case, since
   * a target bound naming a method's type variable fails inference before this class runs.
   */
  private @Nullable Type rewriteWithExplicitBounds(
      Type sourceType, List<NullabilityMismatches.Mismatch> mismatches) {
    // identity, not isSameType: a wildcard is rewritten where it occurs, not wherever an equal one
    // does, and the same wildcard may be reported at several positions
    IdentityHashMap<Type.WildcardType, Type> boundForWildcard = new IdentityHashMap<>();
    for (NullabilityMismatches.Mismatch mismatch : mismatches) {
      Type.WildcardType sourceWildcard = mismatch.sourceWildcard();
      Type targetUpperBound = mismatch.targetUpperBound();
      if (sourceWildcard == null
          || targetUpperBound == null
          || sourceWildcard.kind != BoundKind.UNBOUND) {
        // only an unbounded wildcard gains an upper bound by being written out
        continue;
      }
      if (targetUpperBound.getKind() != TypeKind.DECLARED
          || Nullness.hasNullableAnnotation(
              targetUpperBound.getAnnotationMirrors().stream(), config)
          || !Nullness.hasNullableAnnotation(
              mismatch.sourceNode().getAnnotationMirrors().stream(), config)) {
        // the bound to write out is not a class type, or writing it out would not make the source
        // wildcard non-null, which is the only fix this method knows
        continue; // diff-coverage: ignore -- the check rejects only these
      }
      boundForWildcard.put(sourceWildcard, targetUpperBound);
    }
    if (boundForWildcard.isEmpty()) {
      return null;
    }
    return sourceType.accept(
        new Type.StructuralTypeMapping<@Nullable Void>() {
          @Override
          public Type visitWildcardType(Type.WildcardType t, @Nullable Void unused) {
            Type targetBound = boundForWildcard.get(t);
            return targetBound == null
                ? super.visitWildcardType(t, null)
                : new Type.WildcardType(
                    targetBound, BoundKind.EXTENDS, Symtab.instance(state.context).boundClass);
          }
        },
        null);
  }

  /**
   * Returns whether {@code type} prints as a type a reader can declare, so that a fix pasting it
   * says what the reader gets.
   *
   * <p>This mirrors {@link GenericTypePrettyPrintingVisitor}, which prints the annotation {@link
   * GenericTypePrettyPrintingVisitor#printedAnnotation} returns without its element values, prints
   * no annotation on a wildcard, and drops every other type-use annotation, so a type is declarable
   * only where {@link GenericTypePrettyPrintingVisitor#printsEveryAnnotation} holds at each node.
   * It prints the enclosing type only where {@link
   * GenericTypePrettyPrintingVisitor#printsEnclosingType} holds, and has four arms whose output no
   * declaration may hold or that denotes nothing: a captured wildcard prints as {@code capture of
   * ?}, an intersection as {@code A & B}, an anonymous class under its binary name, and a type that
   * did not resolve under a bare name. Dispatch is by visitor rather than by {@code instanceof}
   * because {@link Type.CapturedType} extends {@link Type.TypeVar} and {@link
   * Type.IntersectionClassType} extends {@link Type.ClassType}, so a chain of {@code instanceof}
   * arms would classify a capture as a type variable.
   */
  private boolean isDeclarable(Type type) {
    return type.accept(declarabilityVisitor, null);
  }

  private final Types.DefaultTypeVisitor<Boolean, @Nullable Void> declarabilityVisitor =
      new Types.DefaultTypeVisitor<>() {
        @Override
        public Boolean visitClassType(Type.ClassType t, @Nullable Void unused) {
          if (t.isIntersection()
              || t.tsym.isAnonymous()
              || !GenericTypePrettyPrintingVisitor.printsEveryAnnotation(t)) {
            return false;
          }
          for (Type typeArgument : t.getTypeArguments()) {
            if (!typeArgument.accept(this, null)) {
              return false;
            }
          }
          return !GenericTypePrettyPrintingVisitor.printsEnclosingType(t)
              || t.getEnclosingType().accept(this, null);
        }

        @Override
        public Boolean visitWildcardType(Type.WildcardType t, @Nullable Void unused) {
          return GenericTypePrettyPrintingVisitor.printsEveryAnnotation(t)
              && (t.kind == BoundKind.UNBOUND || t.type.accept(this, null));
        }

        @Override
        public Boolean visitArrayType(Type.ArrayType t, @Nullable Void unused) {
          // the printer writes the dimensions of a nested array innermost first, the reverse of the
          // order a declaration gives them, so an annotated dimension would land on another one
          if (t.elemtype instanceof Type.ArrayType && hasAnnotatedDimension(t)) {
            return false;
          }
          return GenericTypePrettyPrintingVisitor.printsEveryAnnotation(t)
              && t.elemtype.accept(this, null);
        }

        @Override
        public Boolean visitCapturedType(Type.CapturedType t, @Nullable Void unused) {
          return false; // diff-coverage: ignore -- no variable declares a capture
        }

        @Override
        public Boolean visitErrorType(Type.ErrorType t, @Nullable Void unused) {
          return false; // diff-coverage: ignore -- javac stops first
        }

        @Override
        public Boolean visitType(Type t, @Nullable Void unused) {
          return GenericTypePrettyPrintingVisitor.printsEveryAnnotation(t);
        }
      };

  /** Returns whether {@code array} or an array it nests directly carries a type-use annotation. */
  private static boolean hasAnnotatedDimension(Type.ArrayType array) {
    for (Type t = array; t instanceof Type.ArrayType nested; t = nested.elemtype) {
      if (!nested.getAnnotationMirrors().isEmpty()) {
        return true;
      }
    }
    return false;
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
