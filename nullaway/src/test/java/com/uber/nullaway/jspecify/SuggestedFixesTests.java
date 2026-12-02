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

package com.uber.nullaway.jspecify;

import com.google.common.collect.ImmutableList;
import com.google.errorprone.BugCheckerRefactoringTestHelper;
import com.uber.nullaway.NullAway;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.io.IOException;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tests for combining fix suggestions with JSpecify mode. */
public class SuggestedFixesTests {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  /** Creates a helper with optional flags in addition to JSpecify and suppression suggestions. */
  private BugCheckerRefactoringTestHelper makeTestHelper(String... extraArgs) {
    List<String> args =
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            List.of(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:SuggestSuppressions=true"));
    return BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(ImmutableList.<String>builder().addAll(args).add(extraArgs).build());
  }

  @Test
  public void suggestSuppressionForAssigningNullableIntoNonNullArray() throws IOException {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              void test() {
                Object[] arr = new Object[1];
                arr[0] = null;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              @SuppressWarnings("NullAway")
              void test() {
                Object[] arr = new Object[1];
                arr[0] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suggestArraySuppressionWithCastToNonNullConfigured() {
    makeTestHelper("-XepOpt:NullAway:CastToNonNullMethod=com.uber.Test.castToNonNull")
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static Object castToNonNull(@Nullable Object value) {
                return new Object();
              }
              void test(Object[] array, @Nullable Object value) {
                array[0] = value;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static Object castToNonNull(@Nullable Object value) {
                return new Object();
              }
              @SuppressWarnings("NullAway")
              void test(Object[] array, @Nullable Object value) {
                array[0] = value;
              }
            }
            """)
        .doTest();
  }
}
