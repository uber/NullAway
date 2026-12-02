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

package com.uber.nullaway.generics;

import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;

/**
 * A call-specific type-variable symbol retaining its declaration for library-model lookups.
 *
 * <p>The symbol can escape its creating solver through provisional lambda parameter types. A
 * separate solver treating it as fixed must still be able to find the declaration's modeled bound
 * nullability without copying modeled nullability into type annotations.
 */
final class FreshTypeVariableSymbol extends Symbol.TypeVariableSymbol {

  final Symbol.TypeVariableSymbol declaredSymbol;

  /**
   * Creates a distinct symbol and type whose bound references can be rebound by the creating
   * solver.
   */
  FreshTypeVariableSymbol(Symbol.TypeVariableSymbol declaredSymbol) {
    super(0, declaredSymbol.name, declaredSymbol.type, declaredSymbol.owner);
    this.declaredSymbol = declaredSymbol;
    Type.TypeVar declared = (Type.TypeVar) declaredSymbol.type;
    type = new Type.TypeVar(this, declared.getUpperBound(), declared.getLowerBound());
  }
}
