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

package com.uber.nullaway;

import com.sun.tools.javac.code.Symbol;
import java.util.Optional;
import javax.lang.model.element.ElementKind;

/**
 * Backports of {@link com.google.errorprone.util.ASTHelpers} routines to maintain compatibility
 * with older Error Prone versions
 */
public class ASTHelpersBackports {

  private ASTHelpersBackports() {}

  /** We can remove this method when we require Error Prone 2.49.0 */
  public static Optional<Symbol.PackageSymbol> enclosingPackage(Symbol sym) {
    Symbol curr = sym;
    while (curr != null) {
      if (curr.getKind().equals(ElementKind.PACKAGE)) {
        return Optional.of((Symbol.PackageSymbol) curr);
      }
      curr = curr.owner;
    }
    return Optional.empty();
  }
}
