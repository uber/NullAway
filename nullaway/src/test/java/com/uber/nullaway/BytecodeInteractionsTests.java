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

import org.junit.Test;

public class BytecodeInteractionsTests extends NullAwayTestsBase {
  @Test
  public void typeUseJarReturn() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.*;
            class Test {
              void foo(CFNullableStuff.NullableReturn r) {
                // BUG: Diagnostic contains: dereferenced expression
                r.get().toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseJarParam() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.*;
            class Test {
              void foo(CFNullableStuff.NullableParam p) {
                p.doSomething(null);
                // BUG: Diagnostic contains: passing @Nullable parameter
                p.doSomething2(null, new Object());
                p.doSomething2(new Object(), null);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseJarField() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.*;
            class Test {
              void foo(CFNullableStuff c) {
                // BUG: Diagnostic contains: dereferenced expression 'c.f' is @Nullable
                c.f.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseJarOverride() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.*;
            import org.checkerframework.checker.nullness.qual.Nullable;
            class Test {
              class Test1 implements CFNullableStuff.NullableReturn {
                public @Nullable Object get() { return null; }
              }
              class Test2 implements CFNullableStuff.NullableParam {
                // BUG: Diagnostic contains: parameter o is @NonNull
                public void doSomething(Object o) {}
                // BUG: Diagnostic contains: parameter p is @NonNull
                public void doSomething2(Object o, Object p) {}
              }
              class Test3 implements CFNullableStuff.NullableParam {
                public void doSomething(@Nullable Object o) {}
                public void doSomething2(Object o, @Nullable Object p) {}
              }
            }
            """)
        .doTest();
  }
}
