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

import static com.uber.nullaway.NullAwayTestDataConstants.UTIL_SOURCE;

import com.google.errorprone.BugCheckerRefactoringTestHelper;
import com.sun.source.tree.Tree;
import java.io.IOException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

@RunWith(JUnit4.class)
public class AutoSuggestTest {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  private BugCheckerRefactoringTestHelper makeTestHelper() {
    return BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(
            "-d",
            temporaryFolder.getRoot().getAbsolutePath(),
            "-XepOpt:NullAway:AnnotatedPackages=com.uber,com.ubercab,io.reactivex",
            "-XepOpt:NullAway:CastToNonNullMethod=com.uber.nullaway.testdata.Util.castToNonNull",
            "-XepOpt:NullAway:SuggestSuppressions=true");
  }

  @Test
  public void correctCastToNonNull() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            class Test {
              Object test1(@Nullable Object o) {
                return castToNonNull(o);
              }
            }
            """)
        .expectUnchanged()
        .doTest();
  }

  @Test
  public void suggestCastToNonNull() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable Object o;
              Object test1() {
                return o;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            import javax.annotation.Nullable;
            class Test {
              @Nullable Object o;
              Object test1() {
                return castToNonNull(o);
              }
            }
            """)
        .doTest();
  }

  /**
   * Test for cases where we heuristically decide not to wrap an expression in castToNonNull; see
   * {@link ErrorBuilder#canBeCastToNonNull(Tree)}
   */
  @Test
  public void suppressInsteadOfCastToNonNull() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              Object f = new Object();
              Object test1(@Nullable Object o) {
                return o;
              }
              Object test2() {
                return null;
              }
              void test3() {
                f = null;
              }
              @Nullable Object m() { return null; }
              Object shouldAddCast() {
                return m();
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            import javax.annotation.Nullable;
            class Test {
              Object f = new Object();
              @SuppressWarnings("NullAway") Object test1(@Nullable Object o) {
                return o;
              }
              @SuppressWarnings("NullAway") Object test2() {
                return null;
              }
              @SuppressWarnings("NullAway") void test3() {
                f = null;
              }
              @Nullable Object m() { return null; }
              Object shouldAddCast() {
                return castToNonNull(m());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void removeUnnecessaryCastToNonNull() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            class Test {
              Object test1(Object o) {
                return castToNonNull(o);
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            class Test {
              Object test1(Object o) {
                return o;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void removeUnnecessaryCastToNonNullMultiLine() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            class Test {
              static class Foo { Object getObj() { return new Object(); } }
              Object test1(Foo f) {
                return castToNonNull(f
                                     // comment that should not be deleted
                                     .getObj());
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            class Test {
              static class Foo { Object getObj() { return new Object(); } }
              Object test1(Foo f) {
                return f
                    // comment that should not be deleted
                    .getObj();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suggestSuppressionOnMethodRef() throws IOException {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              public @Nullable Object doReturnNullable() {
                return null;
              }
              public static void takesNonNull(Object o) {
                System.out.println(o.toString());
              }
              public <R> R execute(io.reactivex.functions.Function<Test,R> f) throws Exception {
                return f.apply(this);
              }
              void test() throws Exception {
                takesNonNull(execute(Test::doReturnNullable));
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              public @Nullable Object doReturnNullable() {
                return null;
              }
              public static void takesNonNull(Object o) {
                System.out.println(o.toString());
              }
              public <R> R execute(io.reactivex.functions.Function<Test,R> f) throws Exception {
                return f.apply(this);
              }
              @SuppressWarnings("NullAway") void test() throws Exception {
                takesNonNull(execute(Test::doReturnNullable));
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suggestCastToNonNullPreserveComments() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              Object x = new Object();
              static class Foo { @Nullable Object getObj() { return null; } }
              Object test1(Foo f) {
                return f
                       // comment that should not be deleted
                       .getObj();
              }
              void test2(Foo f) {
                x = f.getObj(); // comment that should not be deleted
              }
              Object test3(Foo f) {
                return f./* keep this comment */getObj();
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import static com.uber.nullaway.testdata.Util.castToNonNull;

            import javax.annotation.Nullable;
            class Test {
              Object x = new Object();
              static class Foo { @Nullable Object getObj() { return null; } }
              Object test1(Foo f) {
                return castToNonNull(f
                       // comment that should not be deleted
                       .getObj());
              }
              void test2(Foo f) {
                x = castToNonNull(f.getObj()); // comment that should not be deleted
              }
              Object test3(Foo f) {
                return castToNonNull(f./* keep this comment */getObj());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void suggestInitSuppressionOnConstructor() {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              Object f;
              Object g;
              Test() {}
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              Object f;
              Object g;
              @SuppressWarnings("NullAway.Init") Test() {}
            }
            """)
        .doTest();
  }

  @Test
  public void suggestInitSuppressionOnField() throws IOException {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              Object f;
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @SuppressWarnings("NullAway.Init") Object f;
            }
            """)
        .doTest();
  }

  @Test
  public void updateExtantSuppressWarnings() throws IOException {
    makeTestHelper()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @SuppressWarnings("unused") Object f;
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @SuppressWarnings({"unused","NullAway.Init"}) Object f;
            }
            """)
        .doTest();
  }

  @Test
  public void castToNonNullForUnboxing() throws IOException {
    makeTestHelper()
        .addInputLines("Util.java", UTIL_SOURCE)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              @Nullable Integer i;
              int test1() {
                return i;
              }
              void test2() {
                int x = i;
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import static com.uber.nullaway.testdata.Util.castToNonNull;
            import javax.annotation.Nullable;
            class Test {
              @Nullable Integer i;
              int test1() {
                return castToNonNull(i);
              }
              void test2() {
                int x = castToNonNull(i);
              }
            }
            """)
        .doTest();
  }
}
