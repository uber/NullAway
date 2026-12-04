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

package com.uber.nullaway.handlers.temporary;

import com.google.common.collect.ImmutableSet;
import com.google.errorprone.VisitorState;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.Tree;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.Config;
import com.uber.nullaway.NullabilityUtil;
import com.uber.nullaway.Nullness;
import com.uber.nullaway.handlers.Handler;
import java.util.Arrays;
import javax.lang.model.element.Name;

/**
 * This handler provides a temporary workaround due to our lack of support for generics, which
 * allows natural usage of Futures/FluentFuture Guava APIs. It can potentially introduce false
 * negatives, however, and should be deprecated as soon as full generic support is available.
 *
 * <p>This works by special casing the return nullability of {@link com.google.common.base.Function}
 * and {@link com.google.common.util.concurrent.AsyncFunction} to be e.g. {@code Function<@Nullable
 * T>} whenever these functional interfaces are implemented as a lambda expression passed to a list
 * of specific methods of {@link com.google.common.util.concurrent.FluentFuture} or {@link
 * com.google.common.util.concurrent.Futures}. We cannot currently check that {@code T} for {@code
 * FluentFuture<T>} is a {@code @Nullable} type, so this is unsound. However, we have found many
 * cases in practice where these lambdas include {@code null} returns, which were already being
 * ignored (due to a bug) before PR #765. This handler offers the best possible support for these
 * cases, at least until our generics support is mature enough to handle them.
 *
 * <p>The handler is not registered in JSpecify mode, where generic method inference decides whether
 * the lambda may return {@code null}.
 *
 * <p>Note: Package {@code com.uber.nullaway.handlers.temporary} is meant for this sort of temporary
 * workaround handler, to be removed as future NullAway features make them unnecessary. This is a
 * hack, but the best of a bunch of bad options.
 */
public class FluentFutureHandler implements Handler {

  private static final String GUAVA_FUNCTION_CLASS_NAME = "com.google.common.base.Function";
  private static final String GUAVA_ASYNC_FUNCTION_CLASS_NAME =
      "com.google.common.util.concurrent.AsyncFunction";

  private static final ImmutableSet<String> FUTURES_CLASS_NAMES =
      ImmutableSet.of(
          "com.google.common.util.concurrent.FluentFuture",
          "com.google.common.util.concurrent.Futures");
  private static final String FUNCTION_APPLY_METHOD_NAME = "apply";
  private static final String[] FLUENT_FUTURE_INCLUDE_LIST_METHODS = {
    "catching", "catchingAsync", "transform", "transformAsync"
  };

  private final ImmutableSet<String> futuresClassNames;

  public FluentFutureHandler(Config config) {
    ImmutableSet.Builder<String> builder = ImmutableSet.builder();
    builder.addAll(FUTURES_CLASS_NAMES);
    builder.addAll(config.getExtraFuturesClasses());
    futuresClassNames = builder.build();
  }

  private static boolean isGuavaFunctionDotApply(Symbol.MethodSymbol methodSymbol) {
    Name className = methodSymbol.enclClass().flatName();
    return (className.contentEquals(GUAVA_FUNCTION_CLASS_NAME)
            || className.contentEquals(GUAVA_ASYNC_FUNCTION_CLASS_NAME))
        && methodSymbol.name.contentEquals(FUNCTION_APPLY_METHOD_NAME);
  }

  private boolean isFluentFutureIncludeListMethod(Symbol.MethodSymbol methodSymbol) {
    Name className = methodSymbol.enclClass().flatName();
    return futuresClassNames.contains(className.toString())
        && Arrays.stream(FLUENT_FUTURE_INCLUDE_LIST_METHODS)
            .anyMatch(s -> methodSymbol.name.contentEquals(s));
  }

  @Override
  public Nullness onOverrideMethodReturnNullability(
      Symbol.MethodSymbol methodSymbol,
      VisitorState state,
      boolean isAnnotated,
      Nullness returnNullness) {
    // We only care about lambda's implementing Guava's Function
    if (!isGuavaFunctionDotApply(methodSymbol)) {
      return returnNullness;
    }
    // Check if we are inside a lambda passed as an argument to a method call.  For a lambda with
    // an expression body, the path ends at the lambda itself, which findEnclosingNode skips
    Tree leaf = state.getPath().getLeaf();
    LambdaExpressionTree enclosingLambda =
        leaf instanceof LambdaExpressionTree lambdaLeaf
            ? lambdaLeaf
            : ASTHelpers.findEnclosingNode(state.getPath(), LambdaExpressionTree.class);
    if (enclosingLambda == null
        || !NullabilityUtil.getFunctionalInterfaceMethod(enclosingLambda, state.getTypes())
            .equals(methodSymbol)) {
      return returnNullness;
    }
    MethodInvocationTree methodInvocation =
        ASTHelpers.findEnclosingNode(state.getPath(), MethodInvocationTree.class);
    if (methodInvocation == null
        || methodInvocation.getArguments().stream()
            .noneMatch(arg -> enclosingLambda.equals(ASTHelpers.stripParentheses(arg)))) {
      return returnNullness;
    }
    // Check if that method call is one of the FluentFuture APIs we care about
    Symbol.MethodSymbol lambdaConsumerMethodSymbol = ASTHelpers.getSymbol(methodInvocation);
    if (!isFluentFutureIncludeListMethod(lambdaConsumerMethodSymbol)) {
      return returnNullness;
    }
    return Nullness.NULLABLE;
  }
}
