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

package com.uber.nullaway.fixserialization;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import com.google.errorprone.VisitorState;
import com.sun.source.tree.Tree;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.CodeAnnotationInfo;
import com.uber.nullaway.Config;
import com.uber.nullaway.ErrorMessage;
import com.uber.nullaway.fixserialization.out.ErrorInfo;
import com.uber.nullaway.fixserialization.out.NullableExpressionInfo;
import com.uber.nullaway.fixserialization.scanners.OriginLocation;
import com.uber.nullaway.handlers.Handler;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** A facade class to interact with fix serialization package. */
public class SerializationService {

  /** Special characters that need to be escaped in TSV files. */
  private static final ImmutableMap<Character, Character> escapes =
      ImmutableMap.of(
          '\n', 'n',
          '\t', 't',
          '\f', 'f',
          '\b', 'b',
          '\r', 'r');

  /**
   * Escapes special characters in string to conform with TSV file formats. The most common
   * convention for lossless conversion is to escape special characters with a backslash according
   * to <a
   * href="https://en.wikipedia.org/wiki/Tab-separated_values#Conventions_for_lossless_conversion_to_TSV">
   * Conventions for lossless conversion to TSV</a>
   *
   * @param str String to process.
   * @return returns modified str which its special characters are escaped.
   */
  public static String escapeSpecialCharacters(String str) {
    // regex needs "\\" to match character '\', each must also be escaped in string to create "\\",
    // therefore we need four "\".
    // escape existing backslashes
    str = str.replaceAll(Pattern.quote("\\"), Matcher.quoteReplacement("\\\\"));
    // escape special characters
    for (Map.Entry<Character, Character> entry : escapes.entrySet()) {
      str =
          str.replaceAll(
              String.valueOf(entry.getKey()), Matcher.quoteReplacement("\\" + entry.getValue()));
    }
    return str;
  }

  /**
   * Serializes the reporting error.
   *
   * @param config NullAway config.
   * @param state Visitor state.
   * @param errorTree Tree of the element involved in the reporting error.
   * @param errorMessage Error caused by the target.
   * @param origins Symbol of the elements contributing to the nullability of the expression.
   * @param nullableExpressionInfo structured metadata about the nullable expression, or {@code
   *     null} if not applicable.
   * @param codeAnnotationInfo used to determine whether origin symbols come from annotated code.
   * @param handler NullAway handler, required by {@code codeAnnotationInfo}.
   */
  public static void serializeReportingError(
      Config config,
      VisitorState state,
      Tree errorTree,
      @Nullable Symbol target,
      ErrorMessage errorMessage,
      Set<OriginLocation> origins,
      @Nullable NullableExpressionInfo nullableExpressionInfo,
      CodeAnnotationInfo codeAnnotationInfo,
      Handler handler) {
    Serializer serializer = config.getSerializationConfig().getSerializer();
    Preconditions.checkNotNull(
        serializer, "Serializer shouldn't be null at this point, error in configuration setting!");
    serializer.serializeErrorInfo(
        new ErrorInfo(
            state.getPath(),
            errorTree,
            errorMessage,
            target,
            origins,
            nullableExpressionInfo,
            config,
            codeAnnotationInfo,
            handler));
  }
}
