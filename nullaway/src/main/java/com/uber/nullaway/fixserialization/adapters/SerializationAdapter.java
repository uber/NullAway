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

package com.uber.nullaway.fixserialization.adapters;

import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.fixserialization.out.ErrorInfo;

/**
 * Adapter for serialization service to provide its output according to the requested serialization
 * version. Outputs are currently produced in TSV format and columns in these files may change
 * future releases. Subclasses of this interface are used to maintain backward compatibility and
 * produce the exact output of previous NullAway versions.
 */
public interface SerializationAdapter {

  /**
   * Latest version number. If version is not defined by the user, NullAway will use the
   * corresponding adapter to this version in its serialization.
   */
  int LATEST_VERSION = 4;

  /**
   * Returns header of "errors.tsv" which contains all serialized {@link ErrorInfo} reported by
   * NullAway.
   *
   * @return Header of "errors.tsv".
   */
  String getErrorsOutputFileHeader();

  /**
   * Serializes contents of the given {@link ErrorInfo} according to the defined header into a
   * string with each field separated by a tab.
   *
   * @param errorInfo Given errorInfo to serialize.
   * @return String representation of the given {@link ErrorInfo}. The returned string should be
   *     ready to get appended to a tsv file as a row.
   */
  String serializeError(ErrorInfo errorInfo);

  /**
   * Returns the associated version number with this adapter.
   *
   * @return Supporting serialization version number.
   */
  int getSerializationVersion();

  /**
   * Serializes the signature of the given {@link Symbol.MethodSymbol} to a string.
   *
   * @param methodSymbol The method symbol to serialize.
   * @return The serialized method symbol.
   */
  String serializeMethodSignature(Symbol.MethodSymbol methodSymbol);

  /**
   * Gets the adapter for the given version number.
   *
   * @param version Version number of the adapter.
   * @return Adapter for the given version.
   */
  static SerializationAdapter getAdapterForVersion(int version) {
    return switch (version) {
      case 1 -> new SerializationV1Adapter();
      case 2 ->
          throw new RuntimeException(
              "Serialization version v2 is skipped and was used for an alpha version of the auto-annotator tool. Please use version 3 instead.");
      case 3 -> new SerializationV3Adapter();
      case 4 -> new SerializationV4Adapter();
      default ->
          throw new RuntimeException(
              "Unrecognized NullAway serialization version: "
                  + version
                  + ". Supported versions: 1 to "
                  + SerializationAdapter.LATEST_VERSION
                  + ".");
    };
  }
}
