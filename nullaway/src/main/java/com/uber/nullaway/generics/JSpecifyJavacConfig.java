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

import com.google.errorprone.VisitorState;
import com.sun.tools.javac.util.Options;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Helper methods for checking validity of the javac configuration for JSpecify mode and for
 * configuring NullAway compilation tests that rely on JSpecify annotations.
 *
 * <p>For tests, this utility ensures that they always pass {@code
 * -XepOpt:NullAway:JSpecifyMode=true}, {@code -XDaddTypeAnnotationsToSymbol=true}, and the JSpecify
 * experimental-features flag together. The experimental-features flag enables wildcard support,
 * generic inference failure warnings, JSpecify JDK models, and PolyNull library models.
 */
public final class JSpecifyJavacConfig {

  public static final String JSPECIFY_MODE_FLAG = "-XepOpt:NullAway:JSpecifyMode=true";
  public static final String ADD_TYPE_ANNOTATIONS_FLAG_NAME = "addTypeAnnotationsToSymbol";
  public static final String ADD_TYPE_ANNOTATIONS_FLAG =
      "-XD" + ADD_TYPE_ANNOTATIONS_FLAG_NAME + "=true";
  public static final String HANDLE_WILDCARD_GENERICS_FLAG =
      "-XepOpt:NullAway:HandleWildcardGenerics=true";
  public static final String JSPECIFY_EXPERIMENTAL = "-XepOpt:NullAway:JSpecifyExperimental=true";

  private static final List<String> JSPECIFY_MODE_ARGS =
      List.of(JSPECIFY_MODE_FLAG, ADD_TYPE_ANNOTATIONS_FLAG, JSPECIFY_EXPERIMENTAL);

  private static final boolean JAVAC_SUPPORTS_TYPE_ANNOTATIONS_ON_SYMBOLS =
      Runtime.version().feature() > 21 || javacOnJDK17Or21SupportsAddTypeAnnotationsToSymbol();

  private JSpecifyJavacConfig() {}

  /**
   * Returns a copy of {@code args} with the JSpecify-specific compiler arguments appended.
   *
   * @param args the base compiler arguments
   */
  public static List<String> withJSpecifyModeArgs(List<String> args) {
    List<String> result = new ArrayList<>(args.size() + JSPECIFY_MODE_ARGS.size());
    result.addAll(args);
    result.addAll(JSPECIFY_MODE_ARGS);
    return Collections.unmodifiableList(result);
  }

  public enum JavacConfigValidityResult {
    /** valid configuration */
    VALID,
    /** {@code -XDaddTypeAnnotationsToSymbol=true} is missing */
    FLAG_NOT_SET_TO_TRUE,
    /** JDK 17 or 21 and {@code -XDaddTypeAnnotationsToSymbol} is not supported */
    FLAG_NOT_SUPPORTED_BY_JAVAC
  }

  /**
   * Checks that in JSpecify mode, either (1) we are running on JDK 22 or above, or (2) the user has
   * passed {@code -XDaddTypeAnnotationsToSymbol=true} to javac _and_ the running javac version
   * supports that flag
   *
   * @param state the visitor state
   * @return a {@link JavacConfigValidityResult} indicating whether the config is valid or why it is
   *     invalid
   */
  public static JavacConfigValidityResult isValidJavacConfigForJSpecifyMode(VisitorState state) {
    Runtime.Version version = Runtime.version();
    if (version.feature() < 22) {
      Options opts = Options.instance(state.context);
      // The flag must be set to true
      if (!opts.isSet(ADD_TYPE_ANNOTATIONS_FLAG_NAME)
          || !Boolean.parseBoolean(opts.get(ADD_TYPE_ANNOTATIONS_FLAG_NAME))) {
        return JavacConfigValidityResult.FLAG_NOT_SET_TO_TRUE;
      }
      // we must also be running on a JDK version that supports the flag
      return JAVAC_SUPPORTS_TYPE_ANNOTATIONS_ON_SYMBOLS
          ? JavacConfigValidityResult.VALID
          : JavacConfigValidityResult.FLAG_NOT_SUPPORTED_BY_JAVAC;
    } else {
      // JDK 22+ always has type annotations on symbols
      return JavacConfigValidityResult.VALID;
    }
  }

  /**
   * Detects whether the {@code -XDaddTypeAnnotationsToSymbol} flag is supported on JDK 17 or 21, by
   * using reflection to detect the presence of a corresponding field on {@code ClassReader}. This
   * is fragile, but, the relevant field name in JDKs 17 / 21 is unlikely to change.
   */
  static boolean javacOnJDK17Or21SupportsAddTypeAnnotationsToSymbol() {
    try {
      Class<?> classReader =
          Class.forName(
              "com.sun.tools.javac.jvm.ClassReader",
              false,
              JSpecifyJavacConfig.class.getClassLoader());
      var ignored = classReader.getDeclaredField("addTypeAnnotationsToSymbol");
      return true;
    } catch (ReflectiveOperationException | LinkageError | SecurityException e) {
      return false;
    }
  }
}
