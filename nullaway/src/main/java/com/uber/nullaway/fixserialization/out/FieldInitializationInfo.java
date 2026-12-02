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

package com.uber.nullaway.fixserialization.out;

import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.fixserialization.Serializer;
import com.uber.nullaway.fixserialization.adapters.SerializationAdapter;
import com.uber.nullaway.fixserialization.location.SymbolLocation;

/**
 * Stores information regarding a method that initializes a class field and leaves it
 * {@code @NonNull} at exit point.
 */
public class FieldInitializationInfo {

  /** Symbol of the initializer method. */
  private final SymbolLocation initializerMethodLocation;

  /** Symbol of the initialized class field. */
  private final Symbol field;

  public FieldInitializationInfo(Symbol.MethodSymbol initializerMethod, Symbol field) {
    this.initializerMethodLocation = SymbolLocation.createLocationFromSymbol(initializerMethod);
    this.field = field;
  }

  /**
   * Returns string representation of content of an object.
   *
   * @param adapter adapter used to serialize symbols.
   * @return string representation of contents of an object in a line seperated by tabs.
   */
  public String tabSeparatedToString(SerializationAdapter adapter) {
    return initializerMethodLocation.tabSeparatedToString(adapter)
        + '\t'
        + Serializer.serializeSymbol(field, adapter);
  }

  /**
   * Creates header of an output file containing all {@link FieldInitializationInfo} written in
   * string which values are separated by tabs.
   *
   * @return string representation of the header separated by tabs.
   */
  public static String header() {
    return SymbolLocation.header() + '\t' + "field";
  }
}
