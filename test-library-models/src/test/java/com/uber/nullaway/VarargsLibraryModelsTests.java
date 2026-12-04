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

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.Arrays;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class VarargsLibraryModelsTests {

  private CompilationTestHelper makeLibraryModelsTestHelperWithArgs(List<String> args) {
    return CompilationTestHelper.newInstance(NullAway.class, getClass()).setArgs(args);
  }

  @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

  @Test
  public void jspecifyModeNullMarked() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NullMarkedVarargsWithModel;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testNegative() {
                String x = null;
                String[] y = null;
                NullMarkedVarargsWithModel.nullableContents(x, x);
                NullMarkedVarargsWithModel.nullableArray(y);
                NullMarkedVarargsWithModel.bothNullable(x, x);
                NullMarkedVarargsWithModel.bothNullable(y);
              }
              void testPositive() {
                String x = null;
                String[] y = null;
                // BUG: Diagnostic contains: passing @Nullable parameter 'y' where @NonNull is required
                NullMarkedVarargsWithModel.nullableContents(y);
                // BUG: Diagnostic contains: passing @Nullable parameter 'x' where @NonNull is required
                NullMarkedVarargsWithModel.nullableArray(x, x);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void jspecifyModeRestrictive() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NullUnmarkedVarargsWithModel;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testNegative() {
                String x = null;
                String[] y = null;
                NullUnmarkedVarargsWithModel.nonNullContents(y);
                NullUnmarkedVarargsWithModel.nonNullArray(x, x);
              }
              void testPositive() {
                String x = null;
                String[] y = null;
                // BUG: Diagnostic contains: passing @Nullable parameter 'y' where @NonNull is required
                NullUnmarkedVarargsWithModel.nonNullArray(y);
                // BUG: Diagnostic contains: passing @Nullable parameter 'x' where @NonNull is required
                NullUnmarkedVarargsWithModel.nonNullContents(x, x);
                // BUG: Diagnostic contains: passing @Nullable parameter 'y' where @NonNull is required
                NullUnmarkedVarargsWithModel.bothNonNull(y);
                // BUG: Diagnostic contains: passing @Nullable parameter 'x' where @NonNull is required
                NullUnmarkedVarargsWithModel.bothNonNull(x, x);
              }
            }
            """)
        .doTest();
  }
}
