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

import java.util.Arrays;
import org.junit.Test;

/**
 * Tests for preserving environment nullness facts for lambdas passed to nullness preserving methods
 * (methods annotated with @PureExceptLambda). Variables captured in such lambdas should not be
 * treated as automatically nullable; instead, the facts at the call site should be visible in the
 * lambda body.
 */
public class PureExceptLambdaTests extends NullAwayTestsBase {

  @Test
  public void methodLambdaPreservesFacts() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber"))
        .addSourceLines(
            "com/example/library/PureLibrary.java",
            """
            package com.example.library;
            import com.uber.nullaway.annotations.PureExceptLambda;
            import java.util.function.Consumer;
            public class PureLibrary {
              @PureExceptLambda
              public static <T> void withConsumer(T t, Consumer<T> consumer) {
                consumer.accept(t);
              }
            }
            """)
        .addSourceLines(
            "com/uber/Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            import com.example.library.PureLibrary;
            public class Test {
              private @Nullable Object f;
              public void test1() {
                if (this.f == null) {
                  throw new IllegalArgumentException();
                }
                // f is known non-null after the check; that fact should be visible in the lambda
                PureLibrary.withConsumer("x", v -> System.out.println(this.f.toString()));
              }
            }
            """)
        .doTest();
  }

  @Test
  public void methodLambdaDoesNotPreserveFacts() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber"))
        .addSourceLines(
            "com/example/library/OrdinaryLibrary.java",
            """
            package com.example.library;
            import java.util.function.Consumer;
            public class OrdinaryLibrary {
              public static <T> void withConsumer(T t, Consumer<T> consumer) {
                consumer.accept(t);
              }
            }
            """)
        .addSourceLines(
            "com/uber/Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            import com.example.library.OrdinaryLibrary;
            public class Test {
              private @Nullable Object f;
              public void test1() {
                if (this.f == null) {
                  throw new IllegalArgumentException();
                }
                // Without nullness preserving annotation, we should not propagate the non-null fact into the lambda
                // BUG: Diagnostic contains: dereferenced expression 'this.f' is @Nullable
                OrdinaryLibrary.withConsumer("x", v -> System.out.println(this.f.toString()));
              }
            }
            """)
        .doTest();
  }
}
