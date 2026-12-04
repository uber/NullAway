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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.google.errorprone.VisitorState;
import com.sun.source.tree.Tree;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.NullAway;
import org.junit.Before;
import org.junit.Test;

public class ContractUtilsTest {

  private Tree tree;
  private NullAway analysis;
  private VisitorState state;
  private Symbol symbol;

  @Before
  public void setUp() {
    tree = mock(Tree.class);
    analysis = mock(NullAway.class, RETURNS_MOCKS);
    state = mock(VisitorState.class);
    symbol = mock(Symbol.class);
  }

  @Test
  public void getEmptyAntecedent() {
    String[] antecedent = ContractUtils.getAntecedent("->_", tree, analysis, state, symbol, 0);

    assertArrayEquals(new String[0], antecedent);
    verifyNoInteractions(tree, state, analysis, symbol);
  }

  @Test
  public void getMismatchedAntecedent() {
    String[] antecedent =
        ContractUtils.getAntecedent("!null -> !null", tree, analysis, state, symbol, 0);

    assertNull(antecedent);
    verifyNoInteractions(tree, state, analysis, symbol);
  }
}
