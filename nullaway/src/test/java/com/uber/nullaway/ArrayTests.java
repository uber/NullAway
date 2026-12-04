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
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class ArrayTests extends NullAwayTestsBase {
  @Test
  public void arrayDeclarationAnnotation() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static @Nullable String [] fizz = {"1"};
              static Object o1 = new Object();
              static void foo() {
                  // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
                  o1 = fizz;
                  // BUG: Diagnostic contains: dereferenced expression 'fizz' is @Nullable
                  o1 = fizz.length;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseAnnotationOnArray() {
    defaultCompilationHelper
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              // @Nullable is not applied on top-level of array
              // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
              @Nullable Object[] foo1 = null;
              // ok according to spec
              Object @Nullable[] foo2 = null;
              // ok according to spec
              @Nullable Object @Nullable [] foo3 = null;
              // @Nullable is not applied on top-level of array
              // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
              @Nullable Object [][] foo4 = null;
              // ok according to spec
              Object @Nullable [][] foo5 = null;
              // @Nullable is not applied on top-level of array
              // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
              Object [] @Nullable [] foo6 = null;
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseAndDeclarationAnnotationOnArray() {
    defaultCompilationHelper
        .addSourceLines(
            "Nullable.java",
            """
            package com.uber;
            import java.lang.annotation.ElementType;
            import java.lang.annotation.Target;
            @Target({ElementType.METHOD, ElementType.FIELD, ElementType.PARAMETER, ElementType.LOCAL_VARIABLE, ElementType.TYPE_USE})
            public @interface Nullable {}
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              @Nullable Object[] foo1 = null;
              Object @Nullable[] foo2 = null;
              @Nullable Object @Nullable [] foo3 = null;
              @Nullable Object [][] foo4 = null;
              Object @Nullable [][] foo5 = null;
              // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
              Object [] @Nullable [] foo6 = null;
            }
            """)
        .doTest();
  }
}
