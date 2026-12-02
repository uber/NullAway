/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.uber.nullaway.handlers;

import com.google.errorprone.VisitorState;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.Tree;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Types;
import com.sun.tools.javac.util.Context;
import com.uber.nullaway.CodeAnnotationInfo;
import com.uber.nullaway.Config;
import com.uber.nullaway.MethodParameterNullness;
import com.uber.nullaway.NullAway;
import com.uber.nullaway.NullabilityUtil;
import com.uber.nullaway.Nullness;
import com.uber.nullaway.annotations.Initializer;
import com.uber.nullaway.dataflow.AccessPath;
import com.uber.nullaway.dataflow.AccessPathNullnessPropagation;
import org.checkerframework.nullaway.dataflow.cfg.node.FieldAccessNode;
import org.checkerframework.nullaway.dataflow.cfg.node.MethodInvocationNode;
import org.jspecify.annotations.Nullable;

public class RestrictiveAnnotationHandler implements Handler {

  private final Config config;
  private Handler mainHandler;

  RestrictiveAnnotationHandler(Config config) {
    this.config = config;
  }

  @Initializer
  public void initMainHandler(Handler mainHandler) {
    this.mainHandler = mainHandler;
  }

  /**
   * Returns true iff the symbol is considered unannotated but restrictively annotated
   * {@code @Nullable} under {@code AcknowledgeRestrictiveAnnotations=true} logic.
   *
   * <p>In particular, this means the symbol is explicitly annotated as {@code @Nullable} and, if
   * {@code TreatGeneratedAsUnannotated=true}, it is not within generated code.
   *
   * @param symbol the symbol being checked
   * @param context Javac Context or Error Prone SubContext
   * @return whether this handler would generally override the nullness of {@code symbol} as
   *     nullable.
   */
  private boolean isSymbolRestrictivelyNullable(Symbol symbol, Context context) {
    CodeAnnotationInfo codeAnnotationInfo = getCodeAnnotationInfo(context);
    return (codeAnnotationInfo.isSymbolUnannotated(symbol, config, mainHandler)
        // with the generated-as-unannotated option enabled, we want to ignore annotations in
        // generated code no matter what
        && !(config.treatGeneratedAsUnannotated() && codeAnnotationInfo.isGenerated(symbol, config))
        && Nullness.hasNullableAnnotation(symbol, config));
  }

  @Override
  public boolean onOverrideMayBeNullExpr(
      NullAway analysis,
      ExpressionTree expr,
      @Nullable Symbol exprSymbol,
      VisitorState state,
      boolean exprMayBeNull) {
    if (exprMayBeNull) {
      return true;
    }
    Tree.Kind exprKind = expr.getKind();
    if (exprSymbol != null
        && (exprKind == Tree.Kind.METHOD_INVOCATION || exprKind == Tree.Kind.IDENTIFIER)
        && isSymbolRestrictivelyNullable(exprSymbol, state.context)) {
      return true;
    }
    return false;
  }

  private @Nullable CodeAnnotationInfo codeAnnotationInfo;

  private CodeAnnotationInfo getCodeAnnotationInfo(Context context) {
    if (codeAnnotationInfo == null) {
      codeAnnotationInfo = CodeAnnotationInfo.instance(context);
    }
    return codeAnnotationInfo;
  }

  @Override
  public MethodParameterNullness onOverrideMethodInvocationParametersNullability(
      Context context,
      Symbol.MethodSymbol methodSymbol,
      boolean isAnnotated,
      MethodParameterNullness argumentNullness) {
    if (isAnnotated) {
      // We ignore isAnnotated code here, since annotations in code considered isAnnotated are
      // already handled by NullAway's core algorithm.
      return argumentNullness;
    }
    for (int i = 0; i < methodSymbol.getParameters().size(); ++i) {
      boolean isVarargsParam =
          methodSymbol.isVarArgs() && i == methodSymbol.getParameters().size() - 1;
      Symbol.VarSymbol varargsParamSymbol =
          isVarargsParam ? methodSymbol.getParameters().get(i) : null;
      if (Nullness.paramHasNonNullAnnotation(methodSymbol, i, config)) {
        if (varargsParamSymbol != null) {
          // Special handling: ignore org.jetbrains.annotations.NotNull on varargs parameters
          // to handle kotlinc generated jars (see #720)
          boolean jetBrainsNotNullAnnotated =
              NullabilityUtil.hasJetBrainsNotNullDeclarationAnnotation(varargsParamSymbol);
          if (!jetBrainsNotNullAnnotated) {
            argumentNullness.setParameterNullness(i, Nullness.NONNULL);
          }
        } else {
          argumentNullness.setParameterNullness(i, Nullness.NONNULL);
        }
      } else if (Nullness.paramHasNullableAnnotation(methodSymbol, i, config)) {
        argumentNullness.setParameterNullness(i, Nullness.NULLABLE);
      }
      if (varargsParamSymbol != null) {
        if (Nullness.varargsArrayIsNonNull(varargsParamSymbol, config)) {
          argumentNullness.setVarargsArrayNullness(Nullness.NONNULL);
        } else if (Nullness.varargsArrayIsNullable(varargsParamSymbol, config)) {
          argumentNullness.setVarargsArrayNullness(Nullness.NULLABLE);
        }
      }
    }
    return argumentNullness;
  }

  @Override
  public Nullness onOverrideMethodReturnNullability(
      Symbol.MethodSymbol methodSymbol,
      VisitorState state,
      boolean isAnnotated,
      Nullness returnNullness) {
    // Note that, for the purposes of overriding/subtyping, either @Nullable or @NonNull
    // can be considered restrictive annotations, depending on whether the unannotated method
    // is overriding or being overridden.
    if (isAnnotated) {
      return returnNullness;
    }
    if (Nullness.hasNullableAnnotation(methodSymbol, config)) {
      return Nullness.NULLABLE;
    } else if (Nullness.hasNonNullAnnotation(methodSymbol, config)) {
      return Nullness.NONNULL;
    }
    return returnNullness;
  }

  @Override
  public NullnessHint onDataflowVisitMethodInvocation(
      MethodInvocationNode node,
      Symbol.MethodSymbol methodSymbol,
      VisitorState state,
      AccessPath.AccessPathContext apContext,
      AccessPathNullnessPropagation.SubNodeValues inputs,
      AccessPathNullnessPropagation.Updates thenUpdates,
      AccessPathNullnessPropagation.Updates elseUpdates,
      AccessPathNullnessPropagation.Updates bothUpdates) {
    return isSymbolRestrictivelyNullable(methodSymbol, state.context)
        ? NullnessHint.HINT_NULLABLE
        : NullnessHint.UNKNOWN;
  }

  @Override
  public NullnessHint onDataflowVisitFieldAccess(
      FieldAccessNode node,
      Symbol symbol,
      Types types,
      Context context,
      AccessPath.AccessPathContext apContext,
      AccessPathNullnessPropagation.SubNodeValues inputs,
      AccessPathNullnessPropagation.Updates updates) {
    return isSymbolRestrictivelyNullable(symbol, context)
        ? NullnessHint.HINT_NULLABLE
        : NullnessHint.UNKNOWN;
  }
}
