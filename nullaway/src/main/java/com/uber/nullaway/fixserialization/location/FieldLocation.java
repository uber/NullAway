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

package com.uber.nullaway.fixserialization.location;

import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.fixserialization.Serializer;
import com.uber.nullaway.fixserialization.adapters.SerializationAdapter;
import javax.lang.model.element.ElementKind;

/** subtype of {@link AbstractSymbolLocation} targeting class fields. */
public class FieldLocation extends AbstractSymbolLocation {

  /** Symbol of targeted class field */
  protected final Symbol.VarSymbol variableSymbol;

  public FieldLocation(Symbol target) {
    super(ElementKind.FIELD, target);
    variableSymbol = (Symbol.VarSymbol) target;
  }

  @Override
  public String tabSeparatedToString(SerializationAdapter adapter) {
    return String.join(
        "\t",
        type.toString(),
        Serializer.serializeSymbol(enclosingClass, adapter),
        "null",
        Serializer.serializeSymbol(variableSymbol, adapter),
        "null",
        path != null ? path.toString() : "null");
  }
}
