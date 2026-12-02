package com.uber.nullaway.generics;

import static com.uber.nullaway.NullabilityUtil.castToNonNull;

import com.google.common.base.Equivalence;
import com.google.errorprone.VisitorState;
import com.sun.tools.javac.code.BoundKind;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Types;
import com.uber.nullaway.Config;
import com.uber.nullaway.handlers.Handler;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.lang.model.type.NullType;
import javax.lang.model.type.TypeKind;
import org.jspecify.annotations.Nullable;

/**
 * Checks nested nullability of the visited LHS type against the RHS argument.
 *
 * <p>Performance: a visitor caches successful wildcard containment checks for its lifetime. Reuse
 * the instance to share those results across checks, as long as the types and their annotations
 * have not changed.
 *
 * <p>A visitor given a {@link NullabilityMismatches} records every comparison it rejects there, and
 * goes on comparing after a rejection rather than returning at the first, so that a diagnostic can
 * name each position the check rejects. Its result is the same as without one.
 */
public class CheckIdenticalNullabilityVisitor extends Types.DefaultTypeVisitor<Boolean, Type> {
  private final VisitorState state;
  private final GenericsChecks genericsChecks;
  private final Config config;
  private final Handler handler;

  /** Where to record each rejected comparison, or {@code null} to return at the first one. */
  private final @Nullable NullabilityMismatches mismatches;

  /** Successful containment checks, reusable for the lifetime of this visitor. */
  private @Nullable Set<ContainmentKey> successfulWildcardComparisons;

  /**
   * Checks in progress or finished during the current outermost wildcard comparison. Every nested
   * check must pass for the outermost check to pass, so a repeat can return true: a check still in
   * progress decides the outermost result when it finishes, and a finished one that failed has
   * already failed it. Save these results only if the outermost check succeeds; otherwise discard
   * them.
   */
  private @Nullable Set<ContainmentKey> provisionalWildcardComparisons;

  /** Relative diagnostic traces completed during the current outermost wildcard comparison. */
  private final @Nullable Map<ContainmentKey, NullabilityMismatches.SharedComparison>
      completedWildcardTraces;

  /**
   * Stops recursive bounds from rechecking the same wildcard/RHS pair, using object identity. The
   * {@link ContainmentKey}s used by {@link #successfulWildcardComparisons} and {@link
   * #provisionalWildcardComparisons} can change when capture conversion recreates other type
   * arguments, so those sets cannot replace this recursion guard.
   */
  private @Nullable IdentityHashMap<Type.WildcardType, Set<Type>> activeWildcardComparisons;

  /** A class symbol, enclosing type, and all type arguments for a containment check. */
  private record ParameterizationKey(
      Equivalence.Wrapper<Symbol.TypeSymbol> symbol, Object enclosing, List<Object> arguments) {}

  /**
   * An annotated type argument that javac can rebuild during substitution. Its children are
   * interned keys, so hashing a parameterization never recursively walks its shared type graph.
   */
  private record ClassTypeKey(
      ParameterizationKey parameterization, boolean raw, List<Symbol.TypeSymbol> annotations) {}

  /** An array's component key and the annotations on this dimension. */
  private record ArrayTypeKey(Object component, List<Symbol.TypeSymbol> annotations) {}

  /** A wildcard's stated constraint. An implicit upper bound comes from its containing type. */
  private record WildcardTypeKey(
      BoundKind kind, @Nullable Object bound, List<Symbol.TypeSymbol> annotations) {}

  /**
   * A use of a type variable or capture. The variable symbol identifies its declaration or capture
   * conversion. Use-site annotations, attached bounds, and the captured wildcard determine how the
   * use is compared.
   */
  private record TypeVariableKey(
      Equivalence.Wrapper<Symbol.TypeSymbol> declaration,
      Equivalence.Wrapper<Type> upperBound,
      Equivalence.Wrapper<Type> lowerBound,
      @Nullable Object capturedWildcard,
      List<Symbol.TypeSymbol> annotations) {}

  /**
   * Interns class, array, wildcard, and type variable uses with matching components and annotations
   * during diagnostic recording. Variable keys retain the symbol and attached bound identities, so
   * separate captures stay distinct. Intersections and other types use object identity.
   */
  private final class RecordingTypeKeys {
    private final IdentityHashMap<Type, Object> byIdentity = new IdentityHashMap<>();
    private final Map<Object, Object> keys = new HashMap<>();

    /** Returns the interned key for {@code type}. */
    Object key(@Nullable Type type) {
      if (type == null) {
        return Equivalence.identity().wrap(null);
      }
      Object cached = byIdentity.get(type);
      if (cached != null) {
        return cached;
      }
      Object interned = keys.computeIfAbsent(shape(type), ignored -> new Object());
      byIdentity.put(type, interned);
      return interned;
    }

    /** Returns the components of a recording key, or the type identity for other types. */
    private Object shape(Type type) {
      if (type instanceof Type.ClassType classType && !classType.isIntersection()) {
        return new ClassTypeKey(
            parameterizationKey(classType), classType.isRaw(), annotations(classType));
      }
      if (type instanceof Type.ArrayType array) {
        return new ArrayTypeKey(key(array.elemtype), annotations(array));
      }
      if (type instanceof Type.WildcardType wildcard) {
        return new WildcardTypeKey(
            wildcard.kind,
            wildcard.kind == BoundKind.UNBOUND ? null : key(wildcard.type),
            annotations(wildcard));
      }
      if (type instanceof Type.TypeVar variable) {
        return new TypeVariableKey(
            Equivalence.identity().wrap(variable.tsym),
            Equivalence.identity().wrap(variable.getUpperBound()),
            Equivalence.identity().wrap(variable.getLowerBound()),
            variable instanceof Type.CapturedType capture ? key(capture.wildcard) : null,
            annotations(variable));
      }
      return Equivalence.identity().wrap(type);
    }

    /** Returns the declarations of the type-use annotations on one node. */
    private static List<Symbol.TypeSymbol> annotations(Type type) {
      return type.getAnnotationMirrors().stream().map(annotation -> annotation.type.tsym).toList();
    }
  }

  private final @Nullable RecordingTypeKeys recordingTypeKeys;

  /** Keys each part of the class parameterization in the current comparison mode. */
  private ParameterizationKey parameterizationKey(Type.ClassType type) {
    return new ParameterizationKey(
        Equivalence.identity().wrap(type.tsym),
        typeKey(type.getEnclosingType()),
        type.getTypeArguments().stream().map(this::typeKey).toList());
  }

  /** Uses identity for ordinary checks and the recording keys for diagnostics. */
  private Object typeKey(@Nullable Type type) {
    return recordingTypeKeys == null
        ? Equivalence.identity().wrap(type)
        : recordingTypeKeys.key(type);
  }

  /**
   * A cached containment check: the LHS wildcard, RHS argument, their position, and their
   * containing parameterized types. The position is required since after substitutions the same
   * javac wildcard object may be used in multiple positions. The containing parameterized types
   * matter since upper bounds relevant to wildcard containment checking may depend on other bounds
   * in the type, e.g., if we have {@code Pair<T extends @Nullable Object, U extends T>}.
   */
  private record ContainmentKey(
      Equivalence.Wrapper<Type.WildcardType> lhsWildcard,
      Object rhsArgument,
      int argumentIndex,
      ParameterizationKey lhsParameterization,
      ParameterizationKey rhsParameterization) {}

  CheckIdenticalNullabilityVisitor(
      VisitorState state, GenericsChecks genericsChecks, Config config, Handler handler) {
    this(state, genericsChecks, config, handler, null);
  }

  /**
   * Creates a visitor that, where {@code mismatches} is not {@code null}, records in it each
   * comparison it rejects. A wildcard comparison met again within the same outermost comparison can
   * rely on the first result for the subtype check. A completed comparison's rejections are
   * recorded at later occurrences too. A comparison in progress gets no further descent.
   */
  CheckIdenticalNullabilityVisitor(
      VisitorState state,
      GenericsChecks genericsChecks,
      Config config,
      Handler handler,
      @Nullable NullabilityMismatches mismatches) {
    this.state = state;
    this.genericsChecks = genericsChecks;
    this.config = config;
    this.handler = handler;
    this.mismatches = mismatches;
    this.completedWildcardTraces = mismatches == null ? null : new HashMap<>();
    this.recordingTypeKeys = mismatches == null ? null : new RecordingTypeKeys();
  }

  /**
   * Returns whether {@code rhsType} may be assigned to {@code lhsType} as far as the nullability of
   * their type arguments goes. The nullness of the two types themselves is not compared. An array
   * is covariant in the nullness of its elements at every dimension, so an array of non-null
   * references is a subtype of an array of {@code @Nullable} ones; see <a
   * href="https://github.com/jspecify/jspecify/issues/65">jspecify/jspecify#65</a>.
   *
   * @param lhsType type for the lhs of the assignment
   * @param rhsType type for the rhs of the assignment
   */
  boolean isSubtype(Type lhsType, Type rhsType) {
    if (lhsType.isRaw()) {
      return true;
    }
    if (lhsType instanceof Type.ArrayType lhsArrayType
        && rhsType instanceof Type.ArrayType rhsArrayType) {
      NullabilityMismatches.Scope saved =
          mismatches == null ? null : mismatches.enterArrayElement(lhsArrayType, rhsArrayType);
      try {
        Type lhsComponentType = lhsArrayType.getComponentType();
        Type rhsComponentType = rhsArrayType.getComponentType();
        // an array of @Nullable references is _not_ a subtype of an array of @NonNull references
        if (genericsChecks.isNullableAnnotated(rhsComponentType)
            && !genericsChecks.isNullableAnnotated(lhsComponentType)) {
          reject(NullabilityMismatches.Relation.SUBTYPE, lhsComponentType, rhsComponentType);
          return false;
        }
        if (lhsComponentType instanceof Type.ArrayType
            && rhsComponentType instanceof Type.ArrayType) {
          // covariance applies at every dimension of a multi-dimensional array. An array nested
          // inside a type argument is compared by visitArrayType, since generics are not covariant
          return isSubtype(lhsComponentType, rhsComponentType);
        }
        return haveIdenticalNestedNullability(lhsComponentType, rhsComponentType);
      } finally {
        restore(saved);
      }
    }
    return haveIdenticalNestedNullability(lhsType, rhsType);
  }

  /**
   * Returns whether the type arguments of {@code lhsType} and {@code rhsType} have identical
   * nullability, without comparing the nullness of the two types themselves.
   */
  @SuppressWarnings({"ReferenceEquality", "TypeEquals"}) // deliberate reference equality check
  private boolean haveIdenticalNestedNullability(Type lhsType, Type rhsType) {
    if (lhsType == rhsType) {
      return true;
    }
    return lhsType.accept(this, rhsType);
  }

  /** Records a rejected comparison, where this visitor records them. */
  private void reject(NullabilityMismatches.Relation relation, Type lhsNode, Type rhsNode) {
    if (mismatches != null) {
      mismatches.reject(relation, lhsNode, rhsNode);
    }
  }

  /** Puts back the scope an {@code enter} method of {@link #mismatches} returned. */
  private void restore(NullabilityMismatches.@Nullable Scope saved) {
    if (mismatches != null && saved != null) {
      mismatches.restore(saved);
    }
  }

  /**
   * Checks whether the nested nullability of an RHS type is compatible with an LHS class type.
   *
   * <p>The RHS is aligned with the LHS's base type before comparing type arguments. When wildcard
   * handling is enabled and the RHS itself is a wildcard or capture, the comparison continues with
   * its upper bound.
   *
   * @param lhsType class type on the left side of the comparison
   * @param rhsType type on the right side of the comparison
   * @return {@code true} if the types have compatible nested nullability, or if the comparison is
   *     intentionally skipped
   */
  @Override
  public Boolean visitClassType(Type.ClassType lhsType, Type rhsType) {
    if (rhsType instanceof NullType || rhsType.isPrimitive()) {
      return true;
    }
    if (!config.handleWildcardGenerics()) {
      // skip checking of wildcards
      if (rhsType.getKind().equals(TypeKind.WILDCARD)) {
        return true;
      }
    } else if (GenericsUtils.asWildcard(rhsType) != null) {
      Type rhsUpperBound =
          GenericsUtils.effectiveWildcardUpperBound(rhsType, state, config, handler);
      if (GenericsUtils.asWildcard(rhsUpperBound) != null) {
        // Bail out if resolving the upper bound did not produce a usable concrete bound.
        return true;
      }
      NullabilityMismatches.Scope saved =
          mismatches == null
              ? null
              : mismatches.enterUpperBounds(null, lhsType, rhsType, rhsUpperBound);
      try {
        return visitClassType(lhsType, rhsUpperBound);
      } finally {
        restore(saved);
      }
    }
    if (lhsType.isIntersection()) {
      return handleIntersectionType((Type.IntersectionClassType) lhsType, rhsType);
    }
    Types types = state.getTypes();
    // The base type of rhsType may be a subtype of lhsType's base type.  In such cases, we must
    // compare lhsType against the supertype of rhsType with a matching base type.
    Type rhsTypeAsSuper =
        TypeSubstitutionUtils.asSuper(types, rhsType, (Symbol.ClassSymbol) lhsType.tsym, config);
    if (rhsTypeAsSuper == null) {
      // Surprisingly, this can in fact occur, in cases involving raw types.  See, e.g.,
      // GenericsTests#issue1082 and https://github.com/uber/NullAway/pull/1086. Bail out.
      return true;
    }
    // bail out of checking raw types for now
    if (rhsTypeAsSuper.isRaw() || lhsType.isRaw()) {
      return true;
    }
    List<Type> lhsTypeArguments = lhsType.getTypeArguments();
    List<Type> rhsTypeArguments = rhsTypeAsSuper.getTypeArguments();
    // This is impossible, considering the fact that standard Java subtyping succeeds before
    // running NullAway
    if (lhsTypeArguments.size() != rhsTypeArguments.size()) {
      throw new RuntimeException(
          "Number of types arguments in " + rhsTypeAsSuper + " does not match " + lhsType);
    }
    Type.ClassType rhsClassTypeAsSuper = (Type.ClassType) rhsTypeAsSuper;
    List<Type> lhsUpperBounds = lhsTypeArguments;
    List<Type> rhsUpperBounds = rhsTypeArguments;
    ParameterizationKey lhsParameterization = null;
    ParameterizationKey rhsParameterization = null;
    if (config.handleWildcardGenerics()) {
      lhsParameterization = parameterizationKey(lhsType);
      rhsParameterization = parameterizationKey(rhsClassTypeAsSuper);
      lhsUpperBounds =
          GenericsUtils.effectiveUpperBoundsForTypeArguments(
              lhsType, state, config, handler, mismatches);
      rhsUpperBounds =
          GenericsUtils.effectiveUpperBoundsForTypeArguments(
              rhsClassTypeAsSuper, state, config, handler, mismatches);
    }
    NullabilityMismatches.Scope savedOutside =
        mismatches == null ? null : mismatches.enterClassComparison(rhsType, rhsClassTypeAsSuper);
    boolean contained = true;
    for (int i = 0; i < lhsTypeArguments.size(); i++) {
      Type lhsTypeArgument = lhsTypeArguments.get(i);
      Type lhsUpperBound = lhsUpperBounds.get(i);
      Type rhsTypeArgument = rhsTypeArguments.get(i);
      Type rhsUpperBound = rhsUpperBounds.get(i);
      NullabilityMismatches.Scope saved =
          mismatches == null ? null : mismatches.enterTypeArgument(i, lhsType, rhsClassTypeAsSuper);
      try {
        if (!typeArgumentContainedBy(
            lhsTypeArgument,
            rhsTypeArgument,
            lhsUpperBound,
            rhsUpperBound,
            i,
            lhsParameterization,
            rhsParameterization)) {
          if (mismatches == null) {
            return false;
          }
          contained = false;
        }
      } finally {
        restore(saved);
      }
    }
    // If there is an enclosing type (for non-static inner classes), its type argument nullability
    // should also match.  When there is no enclosing type, getEnclosingType() returns a NoType
    // object, which gets handled by the fallback visitType() method
    // We use rhsTypeAsSuper here rather than rhsType, since rhsType may be a captured type
    // variable, whose getEnclosingType() returns null.
    NullabilityMismatches.Scope saved =
        mismatches == null ? null : mismatches.enterEnclosingType(lhsType, rhsClassTypeAsSuper);
    try {
      return lhsType.getEnclosingType().accept(this, rhsTypeAsSuper.getEnclosingType())
          && contained;
    } finally {
      restore(saved);
      // the loop above returns early only without a recorder, so this is the one exit to undo
      restore(savedOutside);
    }
  }

  /** Check identical nullability for every type in the intersection */
  private Boolean handleIntersectionType(
      Type.IntersectionClassType intersectionType, Type rhsType) {
    boolean contained = true;
    for (Type bound : intersectionType.getExplicitComponents()) {
      if (!bound.accept(this, rhsType)) {
        if (mismatches == null) {
          return false;
        }
        contained = false;
      }
    }
    return contained;
  }

  @Override
  public Boolean visitArrayType(Type.ArrayType lhsType, Type rhsType) {
    if (rhsType instanceof NullType) {
      return true;
    }
    Type lhsComponentType = lhsType.getComponentType();
    if (!(rhsType instanceof Type.ArrayType rhsArrayType)) {
      // this can happen, e.g., with captured types.  don't attempt to handle this yet.
      return true;
    }
    Type rhsComponentType = rhsArrayType.getComponentType();
    NullabilityMismatches.Scope saved =
        mismatches == null ? null : mismatches.enterArrayElement(lhsType, rhsArrayType);
    try {
      return haveIdenticalNullability(lhsComponentType, rhsComponentType);
    } finally {
      restore(saved);
    }
  }

  @Override
  public Boolean visitType(Type t, Type type) {
    return true;
  }

  /**
   * Returns whether the actual type argument on the right is contained by the formal type argument
   * on the left, following the JLS 4.5.1 notion of type-argument containment but interpreted with
   * <a href="https://jspecify.dev/docs/spec/#subtyping">JSpecify's nullability-aware subtype
   * relation</a>. Non-wildcard pairs require matching nullability annotations and recursively
   * matching nested type arguments. Wildcard formals are delegated to {@link #wildcardContains}.
   *
   * @param lhsTypeArgument the formal type argument on the left
   * @param rhsTypeArgument the actual type argument on the right whose containment is checked
   * @param lhsUpperBound the upper bound of {@code lhsTypeArgument} ({@code lhsTypeArgument} itself
   *     if not a wildcard)
   * @param rhsUpperBound the upper bound of {@code rhsTypeArgument} ({@code rhsTypeArgument} itself
   *     if not a wildcard)
   * @param argumentIndex the type argument's position in both parameterizations
   * @param lhsParameterization the LHS parameterized type, identified by its declaration, enclosing
   *     type, and type arguments; {@code null} if wildcard handling is off
   * @param rhsParameterization the RHS parameterized type, identified by its declaration, enclosing
   *     type, and type arguments; {@code null} if wildcard handling is off
   * @return whether {@code rhsTypeArgument} is contained by {@code lhsTypeArgument}
   */
  private boolean typeArgumentContainedBy(
      Type lhsTypeArgument,
      Type rhsTypeArgument,
      Type lhsUpperBound,
      Type rhsUpperBound,
      int argumentIndex,
      @Nullable ParameterizationKey lhsParameterization,
      @Nullable ParameterizationKey rhsParameterization) {
    if (!config.handleWildcardGenerics()) {
      if (lhsTypeArgument.getKind().equals(TypeKind.WILDCARD)
          || rhsTypeArgument.getKind().equals(TypeKind.WILDCARD)) {
        // Preserve the pre-flag behavior of skipping wildcard-aware checks entirely.
        return true;
      }
    } else {
      // Do not use GenericsUtils.asWildcard() for the LHS. A captured LHS is a type variable, not a
      // wildcard formal; unwrapping it can repeatedly expand recursive upper bounds (for example,
      // F-bounded type parameters) as containment delegates back into subtype checking.  See test
      // com.uber.nullaway.jspecify.WildcardTests.capturedLhsWithFBoundedTypeParametersDoesNotRecurse
      Type.WildcardType lhsWildcard =
          lhsTypeArgument instanceof Type.WildcardType wildcardType ? wildcardType : null;
      Type.WildcardType rhsWildcard = GenericsUtils.asWildcard(rhsTypeArgument);
      if (lhsWildcard != null) {
        return wildcardContains(
            lhsWildcard,
            lhsUpperBound,
            rhsTypeArgument,
            rhsUpperBound,
            new ContainmentKey(
                Equivalence.identity().wrap(lhsWildcard),
                typeKey(rhsTypeArgument),
                argumentIndex,
                castToNonNull(lhsParameterization),
                castToNonNull(rhsParameterization)));
      }
      if (rhsWildcard != null) {
        // This case should only arise when generic method invocation inference / capture conversion
        // lets a wildcard actual argument flow into a non-wildcard formal type argument, e.g.,
        // passing Foo<? extends T> to <U> void m(Foo<U>). We do not yet support wildcard inference.
        // For non-inference assignment / return / parameter checks, javac rejects these conversions
        // before NullAway runs.
        // TODO: Add proper support when inference for wildcards is implemented.
        return true;
      }
    }
    return haveIdenticalNullability(lhsTypeArgument, rhsTypeArgument);
  }

  /**
   * Returns whether two types have identical top-level nullability and compatible nested
   * nullability.
   */
  private boolean haveIdenticalNullability(Type lhsType, Type rhsType) {
    boolean isLHSNullableAnnotated = genericsChecks.isNullableAnnotated(lhsType);
    boolean isRHSNullableAnnotated = genericsChecks.isNullableAnnotated(rhsType);
    if (isLHSNullableAnnotated != isRHSNullableAnnotated) {
      reject(NullabilityMismatches.Relation.SAME, lhsType, rhsType);
      return false;
    }
    return lhsType.accept(this, rhsType);
  }

  /**
   * Handles JLS 4.5.1 type-argument containment for wildcard formal type arguments, using
   * NullAway's nullability-aware subtype relation in place of plain Java subtyping. A formal {@code
   * ? extends S} contains actual arguments whose upper bound is a subtype of {@code S}; a formal
   * {@code ? super S} contains concrete actuals {@code T} and wildcard actuals {@code ? super T}
   * when {@code S <: T}; and a formal {@code ?} is treated as {@code ? extends B}, where {@code B}
   * is the corresponding type variable's upper bound.
   *
   * @param lhsWildcard the formal wildcard type argument on the left
   * @param lhsUpperBound the upper bound of {@code lhsWildcard}
   * @param rhsTypeArgument the actual type argument on the right whose containment is checked
   * @param rhsUpperBound the upper bound of {@code rhsTypeArgument}
   * @param key identifies this comparison: {@code lhsWildcard}, {@code rhsTypeArgument}, their
   *     position, and the parameterized types that contain them, before their bounds are computed
   * @return whether {@code lhsWildcard} contains {@code rhsTypeArgument}
   */
  private boolean wildcardContains(
      Type.WildcardType lhsWildcard,
      Type lhsUpperBound,
      Type rhsTypeArgument,
      Type rhsUpperBound,
      ContainmentKey key) {
    if (successfulWildcardComparisons != null && successfulWildcardComparisons.contains(key)) {
      return true;
    }
    boolean outermost = false;
    if (provisionalWildcardComparisons == null) {
      provisionalWildcardComparisons = new HashSet<>();
      outermost = true;
    }
    Set<ContainmentKey> provisional = provisionalWildcardComparisons;
    if (activeWildcardComparisons == null) {
      activeWildcardComparisons = new IdentityHashMap<>();
    }
    IdentityHashMap<Type.WildcardType, Set<Type>> active = activeWildcardComparisons;
    Set<Type> activeRhsArguments = active.get(lhsWildcard);
    if (activeRhsArguments != null && activeRhsArguments.contains(rhsTypeArgument)) {
      return true;
    }
    if (!provisional.add(key)) {
      if (completedWildcardTraces != null) {
        NullabilityMismatches.SharedComparison completed = completedWildcardTraces.get(key);
        if (completed != null) {
          castToNonNull(mismatches).reuse(completed);
        }
      }
      return true;
    }
    if (activeRhsArguments == null) {
      activeRhsArguments = Collections.newSetFromMap(new IdentityHashMap<>());
      active.put(lhsWildcard, activeRhsArguments);
    }
    activeRhsArguments.add(rhsTypeArgument);
    NullabilityMismatches.Scope saved = null;
    NullabilityMismatches.SharedComparison trace = null;
    if (mismatches != null) {
      trace = new NullabilityMismatches.SharedComparison();
      saved = mismatches.begin(trace);
    }
    try {
      boolean result =
          switch (lhsWildcard.kind) {
            case UNBOUND, EXTENDS ->
                upperBoundContains(lhsWildcard, lhsUpperBound, rhsTypeArgument, rhsUpperBound);
            case SUPER -> superWildcardContains(lhsWildcard, rhsTypeArgument);
          };
      if (trace != null) {
        castToNonNull(completedWildcardTraces).put(key, trace);
      }
      // A nested success may rely on an unfinished check. It can be reused outside this comparison
      // only if the outer check passes.
      if (outermost && result) {
        if (successfulWildcardComparisons == null) {
          successfulWildcardComparisons = new HashSet<>();
        }
        successfulWildcardComparisons.addAll(provisional);
      }
      return result;
    } finally {
      restore(saved);
      activeRhsArguments.remove(rhsTypeArgument);
      if (activeRhsArguments.isEmpty()) {
        active.remove(lhsWildcard);
      }
      if (outermost) {
        provisionalWildcardComparisons = null;
        if (completedWildcardTraces != null) {
          completedWildcardTraces.clear();
        }
      }
    }
  }

  /**
   * Returns whether the upper bound of the actual type argument on the right is a subtype of the
   * upper bound of the formal {@code ? extends S} or {@code ?} on the left.
   */
  private boolean upperBoundContains(
      Type.WildcardType lhsWildcard, Type lhsUpperBound, Type rhsTypeArgument, Type rhsUpperBound) {
    NullabilityMismatches.Scope saved =
        mismatches == null
            ? null
            : mismatches.enterUpperBounds(
                lhsWildcard,
                lhsUpperBound,
                GenericsUtils.asWildcard(rhsTypeArgument) == null ? null : rhsTypeArgument,
                rhsUpperBound);
    try {
      return typeArgumentSubtype(lhsUpperBound, rhsUpperBound);
    } finally {
      restore(saved);
    }
  }

  /**
   * Returns whether a formal {@code ? super S} contains the actual type argument on the right. For
   * concrete actuals {@code T} and wildcard actuals {@code ? super T}, containment holds when
   * {@code S <: T}, interpreted with NullAway's nullability-aware subtype relation.
   */
  private boolean superWildcardContains(Type.WildcardType lhsWildcard, Type rhsTypeArgument) {
    // caller must ensure that lhsWildcard has a super bound
    Type lhsBound = castToNonNull(lhsWildcard.getSuperBound());
    Type.WildcardType rhsWildcard = GenericsUtils.asWildcard(rhsTypeArgument);
    if (rhsWildcard != null) {
      if (rhsWildcard.kind != BoundKind.SUPER) {
        // This case cannot occur outside of inference: if the rhs is ? extends T, that is never
        // assignable to ? super S, since the rhs could be an arbitrary subtype of T (which may be a
        // subtype of S).
        // TODO handle when we implement inference
        return true;
      }
      Type rhsBound = castToNonNull(rhsWildcard.getSuperBound());
      NullabilityMismatches.Scope saved =
          mismatches == null
              ? null
              : mismatches.enterLowerBounds(lhsWildcard, lhsBound, rhsTypeArgument, rhsBound);
      try {
        return typeArgumentSubtype(rhsBound, lhsBound);
      } finally {
        restore(saved);
      }
    }
    NullabilityMismatches.Scope saved =
        mismatches == null
            ? null
            : mismatches.enterLowerBounds(lhsWildcard, lhsBound, null, rhsTypeArgument);
    try {
      return typeArgumentSubtype(rhsTypeArgument, lhsBound);
    } finally {
      restore(saved);
    }
  }

  /**
   * Returns whether the actual type argument on the right is a nullability-aware subtype of the
   * formal type argument on the left. This check first rejects flows from nullable to non-null at
   * the top level of the type argument, then compares the nested nullability with {@link
   * #isSubtype}.
   */
  private boolean typeArgumentSubtype(Type lhsType, Type rhsType) {
    boolean isLHSNullableAnnotated = genericsChecks.isNullableAnnotated(lhsType);
    boolean isRHSNullableAnnotated = genericsChecks.isNullableAnnotated(rhsType);
    if (isRHSNullableAnnotated && !isLHSNullableAnnotated) {
      reject(NullabilityMismatches.Relation.SUBTYPE, lhsType, rhsType);
      return false;
    }
    return isSubtype(lhsType, rhsType);
  }
}
