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
import java.util.Arrays;
import org.junit.Test;

public class ContractsBooleanTests extends NullAwayTestsBase {

  @Test
  public void nonNullCheckIsTrueIsNotNullable() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import java.util.Map;
            class Test {
              String test1(@Nullable Object o1) {
                Validation.checkTrue(o1 != null);
                return o1.toString();
              }
              String test1WithMsg(@Nullable Object o1) {
                Validation.checkTrue(o1 != null, "o1 should not be null!");
                return o1.toString();
              }
              String test2(Map<String, String> map) {
                Validation.checkTrue(map.get("key") != null);
                return map.get("key").toString();
              }
              interface HasNullableGetter {
                @Nullable Object get();
              }
              String test3(HasNullableGetter obj) {
                Validation.checkTrue(obj.get() != null);
                return obj.get().toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nonNullCheckIsTrueIsNotNullableReversed() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import java.util.Map;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkTrue(null != o1);
                return o1.toString();
              }
              String test2(Map<String, String> map) {
                Validation.checkTrue(null != map.get("key"));
                return map.get("key").toString();
              }
              interface HasNullableGetter {
                @Nullable Object get();
              }
              String test3(HasNullableGetter obj) {
                Validation.checkTrue(null != obj.get());
                return obj.get().toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullCheckIsFalseIsNotNullable() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkFalse(o1 == null);
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullCheckIsFalseIsNotNullableReversed() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkFalse(null == o1);
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullCheckIsTrueIsNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkTrue(o1 == null);
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullCheckIsTrueIsNullReversed() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkTrue(null == o1);
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nonNullCheckIsFalseIsNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkFalse(o1 != null);
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nonNullCheckIsFalseIsNullReversed() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkFalse(null != o1);
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void compositeNullCheckAndStringEquality() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import java.util.Map;
            class Test {
              String test1(@Nullable Object o1) {
                Validation.checkTrue(o1 != null && o1.toString().equals(""));
                return o1.toString();
              }
              String test2(@Nullable Object o1) {
                Validation.checkTrue(o1 != null ||
                  // BUG: Diagnostic contains: dereferenced expression
                  o1.toString().equals(""));
                return o1.toString();
              }
              String test3(Map<String, String> map) {
                Validation.checkTrue(map.get("key") != null && map.get("key").toString().equals(""));
                return map.get("key").toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void compositeNullCheckMultipleNonNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1, @Nullable Object o2) {
                Validation.checkTrue(o1 != null && o2 != null);
                return o1.toString() + o2.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void compositeNullCheckFalseAndStringEquality() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                Validation.checkFalse(o1 == null || o1.toString().equals(""));
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void compositeNullCheckFalseMultipleNonNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test1(@Nullable Object o1, @Nullable Object o2) {
                Validation.checkFalse(o1 == null || o2 == null);
                return o1.toString() + o2.toString();
              }
              String test2(@Nullable Object o1, @Nullable Object o2) {
                Validation.checkFalse(o1 == null && o2 == null);
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString()
                  // BUG: Diagnostic contains: dereferenced expression
                  + o2.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void unconditionalFail() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test1(@Nullable Object o1) {
                if (o1 == null) {
                  Validation.fail("o1 should not be null");
                }
                return o1.toString();
              }
              String test2(@Nullable Object o1) {
                if (o1 != null) {
                  Validation.fail("o1 should be null");
                }
                // BUG: Diagnostic contains: dereferenced expression
                return o1.toString();
              }
              String test3(@Nullable Object o1) {
                Validation.fail("always fail");
                // this is unreachable code, so we do not report an error
                return o1.toString();
              }
              String test4(@Nullable Object o1) {
                if (o1 != null) {
                  System.out.println(o1.toString());
                } else {
                  Validation.fail("o1 should not be null");
                }
                return o1.toString();
              }
              String test5(@Nullable Object o1) {
                if (o1 == null) {
                  Validation.fail();
                }
                return o1.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void identityNotNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                if (Validation.identity(null != o1)) {
                  return o1.toString();
                } else {
                  // BUG: Diagnostic contains: dereferenced expression
                  return o1.toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void complexIdentityNotNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1, Object o2) {
                if (Validation.identity(null != o1, o2)) {
                  return o1.toString();
                } else {
                  // BUG: Diagnostic contains: dereferenced expression
                  return o1.toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void identityIsNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1) {
                if (Validation.identity(null == o1)) {
                  // BUG: Diagnostic contains: dereferenced expression
                  return o1.toString();
                } else {
                  return o1.toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void complexContractIdentityIsNull() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o1, Object o2) {
                if (Validation.identity(null == o1, o2)) {
                  // BUG: Diagnostic contains: dereferenced expression
                  return o1.toString();
                } else {
                  return o1.toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void checkAndReturn() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import org.jetbrains.annotations.Contract;
            class Test {
              @Contract("false -> fail")
              static boolean checkAndReturn(boolean value) {
                if (!value) {
                  throw new RuntimeException();
                }
                return true;
              }
              String test1(@Nullable Object o1, @Nullable Object o2) {
                if (checkAndReturn(o1 != null) && o2 != null) {
                  return o1.toString() + o2.toString();
                } else {
                  return o1.toString() +
                  // BUG: Diagnostic contains: dereferenced expression
                    o2.toString();
                }
              }
              boolean test2(@Nullable Object o1, @Nullable Object o2) {
                return checkAndReturn(o1 != null) && o1.toString().isEmpty();
              }
              boolean test3(@Nullable Object o1, @Nullable Object o2) {
                return checkAndReturn(o1 == null)
                  // BUG: Diagnostic contains: dereferenced expression
                  && o1.toString().isEmpty();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void complexCheckAndReturn() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import org.jetbrains.annotations.Contract;
            class Test {
              @Contract("false, _ -> fail")
              static boolean checkAndReturn(boolean value, Object other) {
                if (!value) {
                  throw new RuntimeException();
                }
                return true;
              }
              String test1(@Nullable Object o1, @Nullable Object o2, Object other) {
                if (checkAndReturn(o1 != null, other) && o2 != null) {
                  return o1.toString() + o2.toString();
                } else {
                  return o1.toString() +
                  // BUG: Diagnostic contains: dereferenced expression
                    o2.toString();
                }
              }
              boolean test2(@Nullable Object o1, @Nullable Object o2, Object other) {
                return checkAndReturn(o1 != null, other) && o1.toString().isEmpty();
              }
              boolean test3(@Nullable Object o1, @Nullable Object o2, Object other) {
                return checkAndReturn(o1 == null, other)
                  // BUG: Diagnostic contains: dereferenced expression
                  && o1.toString().isEmpty();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void contractUnreachablePath() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              String test(Object required) {
                return Validation.identity(required == null)
                  ? required.toString()
                  : required.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void complexContractUnreachablePath() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              String test(Object required, Object other) {
                return Validation.identity(required == null, other)
                  ? required.toString()
                  : required.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void contractUnreachablePathAfterFailure() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o) {
                Validation.checkTrue(o == null);
                return Validation.identity(o == null)
                  // BUG: Diagnostic contains: dereferenced expression
                  ? o.toString()
            // This path is unreachable because o is guaranteed to be null
            // after checkTrue(o == null). No failures should be reported.
            // Note that we're not doing general reachability analysis,
            // rather ensuring that we don't incorrectly produce errors.
                  : o.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void contractNestedBooleanNullness() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o) {
                return Validation.identity(o == null)
                  ? (Validation.identity(o != null)
                    ? o.toString()
                    // BUG: Diagnostic contains: dereferenced expression
                    : o.toString())
                  : (Validation.identity(o != null)
                    ? o.toString()
                    : o.toString());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void complexContractNestedBooleanNullness() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object o, Object other) {
                return Validation.identity(o == null, other)
                  ? (Validation.identity(o != null, other)
                    ? o.toString()
                    // BUG: Diagnostic contains: dereferenced expression
                    : o.toString())
                  : (Validation.identity(o != null, other)
                    ? o.toString()
                    : o.toString());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nonNullBooleanDoubleContractTest() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import org.jetbrains.annotations.Contract;
            class Test {
              @Contract("false, false -> fail")
              static void falseFalseFail(boolean b1, boolean b2) {
                if (!b1 && !b2) {
                  throw new RuntimeException();
                }
              }
              String test1(@Nullable Object maybe, Object required) {
            // 'required == null' is known to be false, so if we go past this line,
            // we know 'maybe != null' evaluates to true, hence both args are @NonNull.
                falseFalseFail(maybe != null, required == null);
                return maybe.toString() + required.toString();
              }
              String test2(@Nullable Object maybe) {
                String ref = null;
            // 'ref != null' is known to be false, so if we go past this line,
            // we know 'maybe != null' evaluates to true.
                falseFalseFail(maybe != null, ref != null);
                return maybe.toString();
              }
              String test3(@Nullable Object maybe) {
                String ref = "";
                ref = null;
            // 'ref != null' is known to be false, so if we go past this line,
            // we know 'maybe != null' evaluates to true.
                falseFalseFail(maybe != null, ref != null);
                return maybe.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!(m == null), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedReversedNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!(null == m), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNullCheckOfKnownNullArgumentKeepsTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m) {
                String r = null;
                Validation.checkEither(m != null, !(r == null));
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNullChecksInBothArgumentsSatisfyTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m) {
                String r = null;
                Validation.checkEither(!(m == null), !(r == null));
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void doublyNegatedNonNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!!(m != null), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedParenthesizedNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!((m == null)), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNullCheckSatisfiesOneArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m) {
                Validation.checkTrue((boolean) (m != null));
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither((boolean) (m != null), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNullCheckOfNonNullArgumentKeepsTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(m != null, (boolean) (r == null));
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedCastNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!((boolean) (m == null)), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNegatedNullCheckSatisfiesTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither((boolean) !(m == null), r == null);
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNullCheckLeavesArgumentNullableAfterTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither((boolean) (m == null), r == null);
                // BUG: Diagnostic contains: dereferenced expression
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNonNullCheckLeavesArgumentNullableAfterTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!(m != null), r == null);
                // BUG: Diagnostic contains: dereferenced expression
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void doublyNegatedNullCheckLeavesArgumentNullableAfterTwoArgumentFailContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!!(m == null), r == null);
                // BUG: Diagnostic contains: dereferenced expression
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedComparisonWithNonNullValueLeavesArgumentNullable() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object r) {
                Validation.checkEither(!(m == r), r == null);
                // BUG: Diagnostic contains: dereferenced expression
                return m.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNullChecksOfTwoUnknownArgumentsLeaveBothNullable() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, @Nullable Object n) {
                Validation.checkEither(!(m == null), !(n == null));
                // BUG: Diagnostic contains: dereferenced expression 'm'
                String s = m.toString();
                // BUG: Diagnostic contains: dereferenced expression 'n'
                return s + n.toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNullCheckSatisfiesTrueImpliesTrueContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object other) {
                if (Validation.identity(!(m == null), other)) {
                  return m.toString();
                }
                return "";
              }
            }
            """)
        .doTest();
  }

  @Test
  public void negatedNonNullCheckLeavesArgumentNullableUnderTrueImpliesTrueContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object other) {
                if (Validation.identity(!(m != null), other)) {
                  // BUG: Diagnostic contains: dereferenced expression
                  return m.toString();
                }
                return "";
              }
            }
            """)
        .doTest();
  }

  @Test
  public void castNullCheckSatisfiesTrueImpliesTrueContract() {
    helper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              String test(@Nullable Object m, Object other) {
                if (Validation.identity((boolean) (m != null), other)) {
                  return m.toString();
                }
                return "";
              }
            }
            """)
        .doTest();
  }

  private CompilationTestHelper helper() {
    return makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber"))
        .addSourceLines(
            "Validation.java",
            """
            package com.uber;
            import org.jetbrains.annotations.Contract;
            import javax.annotation.Nullable;
            public final class Validation {
              @Contract("false -> fail")
              static void checkTrue(boolean value) {
                if (!value) throw new RuntimeException();
              }
              @Contract("false, _ -> fail")
              static void checkTrue(boolean value, String msg) {
                if (!value) throw new RuntimeException(msg);
              }
              @Contract("false, false -> fail")
              static void checkEither(boolean first, boolean second) {
                if (!first && !second) throw new RuntimeException();
              }
              @Contract("true -> fail")
              static void checkFalse(boolean value) {
                if (value) throw new RuntimeException();
              }
              @Contract("_ -> fail")
              static void fail(String msg) {
                throw new RuntimeException(msg);
              }
              @Contract(" -> fail")
              static void fail() {
                throw new RuntimeException("something failed");
              }
              @Contract("true -> true; false -> false")
              static boolean identity(boolean value) {
                return value;
              }
              @Contract("true, _ -> true; false, _ -> false")
              static boolean identity(boolean value, @Nullable Object other) {
                return value;
              }
            }
            """);
  }
}
