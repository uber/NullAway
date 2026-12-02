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

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.Collections;
import org.junit.Test;

/** Source regressions for explicit non-null components of computed intersection bounds. */
public class IntersectionBoundNarrowingTests extends NullAwayTestsBase {

  @Test
  public void oneExplicitNonNullComponentPreventsNullableDeclarationFallback() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.NonNull;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              interface A {}
              interface B {}
              interface Result<T extends @Nullable A & @Nullable B> {}
              interface FirstNonNull<T extends @NonNull A & B> {
                Result<T> result();
              }
              interface LastNonNull<T extends A & @NonNull B> {
                Result<T> result();
              }
              interface AllNullable<T extends @Nullable A & @Nullable B> {
                Result<T> result();
              }

              // Member substitution carries the source capture into Result without generic-call
              // inference annotating every component. Result's nullable declaration is fallback
              // information, not permission to widen an explicitly non-null computed bound.
              Result<? extends A> acceptsExplicitNonNullFirstComponent(FirstNonNull<?> source) {
                return source.result();
              }

              Result<? extends B> acceptsExplicitNonNullLastComponent(LastNonNull<?> source) {
                return source.result();
              }

              Result<? extends @Nullable A> acceptsAllNullableFirstComponent(AllNullable<?> source) {
                return source.result();
              }

              Result<? extends @Nullable B> acceptsAllNullableLastComponent(AllNullable<?> source) {
                return source.result();
              }

              Result<? extends A> rejectsAllNullableFirstComponent(AllNullable<?> source) {
                // BUG: Diagnostic contains: incompatible types
                return source.result();
              }

              Result<? extends B> rejectsAllNullableLastComponent(AllNullable<?> source) {
                // BUG: Diagnostic contains: incompatible types
                return source.result();
              }
            }
            """)
        .doTest();
  }

  /** Creates a NullAway compilation helper with wildcard-aware JSpecify checking. */
  private CompilationTestHelper makeHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Collections.singletonList("-XepOpt:NullAway:OnlyNullMarked=true")));
  }
}
