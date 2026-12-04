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

package com.uber.nullaway.dataflow;

import com.google.common.base.Preconditions;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.Tree;
import com.sun.tools.javac.util.Context;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.lang.model.element.NestingKind;
import org.jspecify.annotations.Nullable;

/**
 * Stores info on nullness of local variables in enclosing environments, used when performing
 * dataflow analysis on lambdas or methods in anonymous classes that may access these locals
 */
public class EnclosingEnvironmentNullness {

  public static final Context.Key<EnclosingEnvironmentNullness>
      ENCLOSING_ENVIRONMENT_NULLNESS_ANALYSIS_KEY = new Context.Key<>();

  private final Map<Tree, NullnessStore> environmentNullness = new LinkedHashMap<>();

  public static EnclosingEnvironmentNullness instance(Context context) {
    EnclosingEnvironmentNullness instance =
        context.get(ENCLOSING_ENVIRONMENT_NULLNESS_ANALYSIS_KEY);
    if (instance == null) {
      instance = new EnclosingEnvironmentNullness();
      context.put(ENCLOSING_ENVIRONMENT_NULLNESS_ANALYSIS_KEY, instance);
    }
    return instance;
  }

  public void addEnvironmentMapping(Tree t, NullnessStore s) {
    Preconditions.checkArgument(isValidTreeType(t), "cannot store environment for node %s", t);
    environmentNullness.put(t, s);
  }

  public @Nullable NullnessStore getEnvironmentMapping(Tree t) {
    Preconditions.checkArgument(isValidTreeType(t));
    return environmentNullness.get(t);
  }

  public void clear() {
    environmentNullness.clear();
  }

  /** Is t an anonymous inner class or a lambda? */
  private boolean isValidTreeType(Tree t) {
    if (t instanceof LambdaExpressionTree) {
      return true;
    }
    if (t instanceof ClassTree classTree) {
      NestingKind nestingKind = ASTHelpers.getSymbol(classTree).getNestingKind();
      return nestingKind.equals(NestingKind.ANONYMOUS) || nestingKind.equals(NestingKind.LOCAL);
    }
    return false;
  }
}
