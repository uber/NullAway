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

import com.google.errorprone.BugCheckerRefactoringTestHelper;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class AutoSuggestNoCastTest {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  private BugCheckerRefactoringTestHelper makeTestHelperWithSuppressionComment() {
    return BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(
            "-d",
            temporaryFolder.getRoot().getAbsolutePath(),
            "-XepOpt:NullAway:AnnotatedPackages=com.uber,com.ubercab,io.reactivex",
            "-XepOpt:NullAway:SuggestSuppressions=true",
            "-XepOpt:NullAway:AutoFixSuppressionComment=PR #000000");
  }

  private BugCheckerRefactoringTestHelper makeTestHelper() {
    return BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(
            "-d",
            temporaryFolder.getRoot().getAbsolutePath(),
            "-XepOpt:NullAway:AnnotatedPackages=com.uber,com.ubercab,io.reactivex",
            "-XepOpt:NullAway:SuggestSuppressions=true");
  }

  @Test
  public void suggestSuppressionWithComment() {
    makeTestHelperWithSuppressionComment()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              Object test1() {
                return null;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            // Can we actually check comments?
            """
            package com.uber;
            class Test {
              @SuppressWarnings("NullAway") /* PR #000000 */ Object test1() {
                return null;
              }
            }
            """)
        .doTest(); // Yes we can!
  }

  @Test
  public void suggestSuppressionWithoutComment() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              Object test1() {
                return null;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            class Test {
              @SuppressWarnings("NullAway") Object test1() {
                return null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suggestSuppressionFieldLambdaDeref() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Object foo;
              private final Runnable runnable =
                () -> {
                  foo.toString();
                };
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Object foo;
              @SuppressWarnings("NullAway")
              private final Runnable runnable =
                () -> {
                  foo.toString();
                };
            }
            """)
        .doTest();
  }

  @Test
  public void suggestSuppressionFieldLambdaUnbox() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              static int id(int x) { return x; }
              private final Runnable runnable =
                () -> {
                  id(foo);
                };
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              static int id(int x) { return x; }
              @SuppressWarnings("NullAway")
              private final Runnable runnable =
                () -> {
                  id(foo);
                };
            }
            """)
        .doTest();
  }

  @Test
  public void suggestSuppressionFieldLambdaAssignment() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              static int id(int x) { return x; }
              private final Runnable runnable =
                () -> {
                  int x = foo + 1;
                };
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              static int id(int x) { return x; }
              private final Runnable runnable =
                () -> {
                  @SuppressWarnings("NullAway")
                  int x = foo + 1;
                };
            }
            """)
        .doTest();
  }

  @Test
  public void suggestLambdaAssignInMethod() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              @Nullable private java.util.function.Function<Object, Integer> f;
              void m1() {
                f = (x) -> { return foo + 1; };
              }
              void m2() {
                java.util.function.Function<Object,Integer> g = (x) -> { return foo + 1; };
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable private Integer foo;
              @Nullable private java.util.function.Function<Object, Integer> f;
              @SuppressWarnings("NullAway")
              void m1() {
                f = (x) -> { return foo + 1; };
              }
              void m2() {
                @SuppressWarnings("NullAway")
                java.util.function.Function<Object,Integer> g = (x) -> { return foo + 1; };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suppressMethodRefOverrideParam() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static interface I {
                public void foo(@Nullable Object o);
              }
              static void biz(Object p) {}
              static void callFoo(I i) { i.foo(null); }
              static void bar() {
                callFoo(Test::biz);
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static interface I {
                public void foo(@Nullable Object o);
              }
              static void biz(Object p) {}
              static void callFoo(I i) { i.foo(null); }
              @SuppressWarnings("NullAway")
              static void bar() {
                callFoo(Test::biz);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suppressMethodRefOverrideReturn() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static interface I {
                public Object foo();
              }
              @Nullable
              static Object biz() { return null; }
              static void callFoo(I i) { i.foo(); }
              static void bar() {
                callFoo(Test::biz);
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static interface I {
                public Object foo();
              }
              @Nullable
              static Object biz() { return null; }
              static void callFoo(I i) { i.foo(); }
              @SuppressWarnings("NullAway")
              static void bar() {
                callFoo(Test::biz);
              }
            }
            """)
        .doTest();
  }
}
