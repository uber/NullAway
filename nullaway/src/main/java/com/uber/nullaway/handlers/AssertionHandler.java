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

import static com.uber.nullaway.Nullness.NONNULL;

import com.google.errorprone.VisitorState;
import com.google.errorprone.util.ASTHelpers;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.dataflow.AccessPath;
import com.uber.nullaway.dataflow.AccessPathNullnessPropagation;
import java.util.List;
import org.checkerframework.nullaway.dataflow.cfg.node.MethodInvocationNode;
import org.checkerframework.nullaway.dataflow.cfg.node.Node;
import org.jspecify.annotations.Nullable;

/** This Handler deals with assertions which ensure that their arguments cannot be null. */
public class AssertionHandler implements Handler {

  private final MethodNameUtil methodNameUtil;

  AssertionHandler(MethodNameUtil methodNameUtil) {
    this.methodNameUtil = methodNameUtil;
  }

  @Override
  public NullnessHint onDataflowVisitMethodInvocation(
      MethodInvocationNode node,
      Symbol.MethodSymbol callee,
      VisitorState state,
      AccessPath.AccessPathContext apContext,
      AccessPathNullnessPropagation.SubNodeValues inputs,
      AccessPathNullnessPropagation.Updates thenUpdates,
      AccessPathNullnessPropagation.Updates elseUpdates,
      AccessPathNullnessPropagation.Updates bothUpdates) {
    if (!methodNameUtil.isUtilInitialized()) {
      methodNameUtil.initializeMethodNames(callee.name.table);
    }

    // Look for statements of the form: assertThat(A).isNotNull() or
    // assertThat(A).isInstanceOf(Foo.class)
    // A will not be NULL after this statement.
    if (methodNameUtil.isMethodIsNotNull(callee, state)
        || methodNameUtil.isMethodHasSize(callee, state)
        || methodNameUtil.isMethodIsInstanceOf(callee, state)) {
      AccessPath ap = getAccessPathForNotNullAssertThatExpr(node, state, apContext);
      if (ap != null) {
        bothUpdates.set(ap, NONNULL);
      }
    }

    // Look for statements of the form:
    //    * assertThat(A, is(not(nullValue())))
    //    * assertThat(A, is(notNullValue()))
    //    * assertThat(A, is(instanceOf(Foo.class)))
    //    * assertThat(A, isA(Foo.class))
    if (methodNameUtil.isMethodHamcrestAssertThat(callee)
        || methodNameUtil.isMethodJunitAssertThat(callee)) {
      List<Node> args = node.getArguments();
      if (args.size() == 2
          && (methodNameUtil.isMatcherIsNotNull(args.get(1))
              || methodNameUtil.isMatcherIsInstanceOf(args.get(1)))) {
        AccessPath ap = AccessPath.getAccessPathForNode(args.get(0), state, apContext);
        if (ap != null) {
          bothUpdates.set(ap, NONNULL);
        }
      }
    }

    return NullnessHint.UNKNOWN;
  }

  /**
   * Returns the AccessPath for the argument of an assertThat() call, if present as a valid nested
   * receiver expression of a method invocation
   *
   * @param node the method invocation node
   * @param state the visitor state
   * @param apContext the access path context
   * @return the AccessPath for the argument of the assertThat() call, if present, otherwise {@code
   *     null}
   */
  private @Nullable AccessPath getAccessPathForNotNullAssertThatExpr(
      MethodInvocationNode node, VisitorState state, AccessPath.AccessPathContext apContext) {
    Node receiver = node.getTarget().getReceiver();
    if (receiver instanceof MethodInvocationNode receiver_method) {
      Symbol.MethodSymbol receiver_symbol = ASTHelpers.getSymbol(receiver_method.getTree());
      if (methodNameUtil.isMethodAssertThat(receiver_symbol)) {
        Node arg = receiver_method.getArgument(0);
        return AccessPath.getAccessPathForNode(arg, state, apContext);
      } else if (methodNameUtil.isMethodAssertJDescribedAs(receiver_symbol)) {
        // For calls to as() or describedAs(), we recursively search for the assertThat() call
        return getAccessPathForNotNullAssertThatExpr(receiver_method, state, apContext);
      }
    }
    return null;
  }
}
