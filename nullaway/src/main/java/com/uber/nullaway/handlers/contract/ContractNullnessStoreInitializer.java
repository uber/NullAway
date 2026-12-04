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

package com.uber.nullaway.handlers.contract;

import static com.uber.nullaway.Nullness.NONNULL;
import static com.uber.nullaway.Nullness.NULLABLE;

import com.google.common.base.Verify;
import com.google.errorprone.util.ASTHelpers;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.MethodTree;
import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Types;
import com.sun.tools.javac.util.Context;
import com.uber.nullaway.Config;
import com.uber.nullaway.Nullness;
import com.uber.nullaway.dataflow.AccessPath;
import com.uber.nullaway.dataflow.NullnessStore;
import com.uber.nullaway.dataflow.NullnessStoreInitializer;
import com.uber.nullaway.handlers.Handler;
import java.util.List;
import javax.lang.model.element.Element;
import org.checkerframework.nullaway.dataflow.cfg.UnderlyingAST;
import org.checkerframework.nullaway.dataflow.cfg.node.LocalVariableNode;

/**
 * Nullness Store initializer in case of dataflow for contract check. The nullability of parameters
 * in this case is determined from @Contract annotation.
 */
public class ContractNullnessStoreInitializer extends NullnessStoreInitializer {

  @Override
  public NullnessStore getInitialStore(
      UnderlyingAST underlyingAST,
      List<LocalVariableNode> parameters,
      Handler handler,
      Context context,
      Types types,
      Config config) {
    Verify.verify(
        underlyingAST.getKind() == UnderlyingAST.Kind.METHOD,
        "Expected AST for method but got %s",
        underlyingAST.getKind());

    MethodTree methodTree = ((UnderlyingAST.CFGMethod) underlyingAST).getMethod();
    ClassTree classTree = ((UnderlyingAST.CFGMethod) underlyingAST).getClassTree();
    Symbol.MethodSymbol callee = ASTHelpers.getSymbol(methodTree);
    String[] clauses = ContractUtils.getContractClauses(callee, config);

    if (clauses.length == 0) {
      throw new IllegalStateException("expected a contract clause for method " + callee);
    }

    String[] antecedent = ContractUtils.parseAntecedent(clauses[0]);

    NullnessStore envStore = getEnvNullnessStoreForClass(classTree, context);
    NullnessStore.Builder result = envStore.toBuilder();

    for (int i = 0; i < antecedent.length; ++i) {
      String valueConstraint = antecedent[i].trim();

      LocalVariableNode param = parameters.get(i);
      Element element = param.getElement();

      Nullness assumed = NULLABLE;

      // There are 2 cases when we assume that the parameter is NONNULL
      // 1. if the contract specifies it as (!null)
      // 2. if there is no @nullable annotation to the parameter in the function signature
      if (valueConstraint.equals("!null")
          || !Nullness.hasNullableAnnotation((Symbol) element, config)) {
        assumed = NONNULL;
      }

      result.setInformation(AccessPath.fromLocal(param), assumed);
    }

    return result.build();
  }
}
