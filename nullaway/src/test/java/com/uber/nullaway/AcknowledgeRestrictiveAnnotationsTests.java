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

public class AcknowledgeRestrictiveAnnotationsTests extends NullAwayTestsBase {

  @Test
  public void generatedAsUnannotatedPlusRestrictive() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:TreatGeneratedAsUnannotated=true",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Generated.java",
            """
            package com.uber;
            @javax.annotation.processing.Generated("foo")
            public class Generated {
              @javax.annotation.Nullable
              public Object retNull() {
                return null;
              }
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            class Test {
              void foo() { (new Generated()).retNull().toString(); }
            }
            """)
        .doTest();
  }

  @Test
  public void defaultPermissiveOnUnannotated() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=false"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedClass;
            class Test {
              Object test() {
                // Assume methods take @Nullable, even if annotated otherwise
                RestrictivelyAnnotatedClass.consumesObjectUnannotated(null);
                RestrictivelyAnnotatedClass.consumesObjectNonNull(null);
                // Ignore explict @Nullable return
                return RestrictivelyAnnotatedClass.returnsNull();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void acknowledgeRestrictiveAnnotationsWhenFlagSet() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedClass;
            class Test {
              Object test() {
                RestrictivelyAnnotatedClass.consumesObjectUnannotated(null);
                // BUG: Diagnostic contains: @NonNull is required
                RestrictivelyAnnotatedClass.consumesObjectNonNull(null);
                // BUG: Diagnostic contains: @NonNull is required
                RestrictivelyAnnotatedClass.consumesObjectNotNull(null);
                // BUG: Diagnostic contains: returning @Nullable
                return RestrictivelyAnnotatedClass.returnsNull();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void defaultPermissiveOnRecently() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                // should be permissive even when AcknowledgeRestrictiveAnnotations is set
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.AndroidRecentlyAnnotatedClass;
            class Test {
              Object test() {
                // Assume methods take @Nullable, even if annotated otherwise
                AndroidRecentlyAnnotatedClass.consumesObjectUnannotated(null);
                AndroidRecentlyAnnotatedClass.consumesObjectNonNull(null);
                // Ignore explict @Nullable return
                return AndroidRecentlyAnnotatedClass.returnsNull();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void acknowledgeRecentlyAnnotationsWhenFlagSet() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true",
                "-XepOpt:NullAway:AcknowledgeAndroidRecent=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.AndroidRecentlyAnnotatedClass;
            class Test {
              Object test() {
                AndroidRecentlyAnnotatedClass.consumesObjectUnannotated(null);
                // BUG: Diagnostic contains: @NonNull is required
                AndroidRecentlyAnnotatedClass.consumesObjectNonNull(null);
                // BUG: Diagnostic contains: returning @Nullable
                return AndroidRecentlyAnnotatedClass.returnsNull();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void restrictivelyAnnotatedMethodsWorkWithNullnessFromDataflow() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedClass;
            class Test {
              Object test1(RestrictivelyAnnotatedClass instance) {
                if (instance.getField() != null) {
                  return instance.getField();
                }
                throw new Error();
              }
              Object test2(RestrictivelyAnnotatedClass instance) {
                if (instance.field != null) {
                  return instance.field;
                }
                throw new Error();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void restrictivelyAnnotatedMethodsWorkWithNullnessFromDataflow2() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedGenericContainer;
            class Test {
              String test(RestrictivelyAnnotatedGenericContainer<Integer> instance) {
                if (instance.getField() == null) {
                  return "";
                }
                return instance.getField().toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void overridingRestrictivelyAnnotatedMethod() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "TestNegativeCases.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedClass;
            import org.checkerframework.checker.nullness.qual.NonNull;
            import javax.annotation.Nullable;
            public class TestNegativeCases extends RestrictivelyAnnotatedClass {
               TestNegativeCases(){ super(new Object()); }
               @Override public void acceptsNonNull(@Nullable Object o) { }
               @Override public void acceptsNonNull2(Object o) { }
               @Override public void acceptsNullable2(@Nullable Object o) { }
               @Override public Object returnsNonNull() { return new Object(); }
               @Override public Object returnsNullable() { return new Object(); }
               @Override public @Nullable Object returnsNullable2() { return new Object();}
            }
            """)
        .addSourceLines(
            "TestPositiveCases.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedClass;
            import org.checkerframework.checker.nullness.qual.NonNull;
            import javax.annotation.Nullable;
            public class TestPositiveCases extends RestrictivelyAnnotatedClass {
               TestPositiveCases(){ super(new Object()); }
               // BUG: Diagnostic contains: parameter o is @NonNull
               public void acceptsNullable(Object o) { }
               // BUG: Diagnostic contains: method returns @Nullable
               public @Nullable Object returnsNonNull2() { return new Object(); }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaPlusRestrictivePositive() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFI;
            import javax.annotation.Nullable;
            public class Test {
              void foo() {
                RestrictivelyAnnotatedFI func = (x) -> {
                  // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                  x.toString();
                  return new Object();
                };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaPlusRestrictiveNegative() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFI;
            import javax.annotation.Nullable;
            public class Test {
              void foo() {
                RestrictivelyAnnotatedFI func = (x) -> {
                  // no error since AcknowledgeRestrictiveAnnotations disabled
                  x.toString();
                  return new Object();
                };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaReturnPlusRestrictiveNonNullReturnPositive() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "NonNullReturnFI.java",
            """
            package com.uber.lib.unannotated;
            import javax.annotation.Nonnull;
            public interface NonNullReturnFI {
              @Nonnull Object get();
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.NonNullReturnFI;
            public class Test {
              void expressionBody() {
                // BUG: Diagnostic contains: returning @Nullable expression
                NonNullReturnFI f = () -> null;
              }
              void blockBody() {
                // BUG: Diagnostic contains: returning @Nullable expression
                NonNullReturnFI f = () -> { return null; };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaReturnPlusRestrictiveNonNullReturnNegative() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated"))
        .addSourceLines(
            "NonNullReturnFI.java",
            """
            package com.uber.lib.unannotated;
            import javax.annotation.Nonnull;
            public interface NonNullReturnFI {
              @Nonnull Object get();
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.NonNullReturnFI;
            public class Test {
              void expressionBody() {
                // no error since AcknowledgeRestrictiveAnnotations disabled
                NonNullReturnFI f = () -> null;
              }
              void blockBody() {
                // no error since AcknowledgeRestrictiveAnnotations disabled
                NonNullReturnFI f = () -> { return null; };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void explicitlyTypedLambdaPlusRestrictivePositive() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFI;
            public class Test {
              void foo() {
                // BUG: Diagnostic contains: parameter x is @NonNull, but parameter in functional interface method
                RestrictivelyAnnotatedFI func = (Object x) -> new Object();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void explicitlyTypedLambdaPlusRestrictiveNegative() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFI;
            public class Test {
              void foo() {
                // no error since AcknowledgeRestrictiveAnnotations disabled
                RestrictivelyAnnotatedFI func = (Object x) -> new Object();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void varargsOverrideOfRestrictiveMethodUsesArrayNullness() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Unannotated.java",
            """
            package com.example;
            public class Unannotated {
              public interface NullableElements {
                void apply(@javax.annotation.Nullable Object... inputs);
              }
              public interface NullableArray {
                void apply(Object @org.jspecify.annotations.Nullable ... inputs);
              }
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.example.Unannotated;
            public class Test {
              void foo() {
                Unannotated.NullableElements elements =
                    new Unannotated.NullableElements() {
                      @Override
                      public void apply(Object... inputs) {}
                    };
                Unannotated.NullableArray array =
                    new Unannotated.NullableArray() {
                      @Override
                      // BUG: Diagnostic contains: parameter inputs is @NonNull, but parameter in superclass method
                      public void apply(Object... inputs) {}
                    };
              }
            }
            """)
        .doTest();
  }

  @Test
  public void varargsMethodRefToRestrictiveMethodUsesArrayNullness() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Unannotated.java",
            """
            package com.example;
            public class Unannotated {
              public static void nonNullElements(@javax.annotation.Nonnull Object... inputs) {}
              public static void nonNullArray(Object @org.jspecify.annotations.NonNull ... inputs) {}
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.example.Unannotated;
            import org.jspecify.annotations.Nullable;
            public class Test {
              interface NullableArrayFi {
                void apply(Object @Nullable ... inputs);
              }
              void foo() {
                NullableArrayFi elements = Unannotated::nonNullElements;
                // BUG: Diagnostic contains: parameter inputs of referenced method is @NonNull
                NullableArrayFi array = Unannotated::nonNullArray;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void annotatedVsUnannotatedMethodRefOverrideChecks() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.nullaway.[a-zA-Z0-9.]+.unannotated",
                // Note: this is the OFF case.
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=false"))
        .addSourceLines(
            "AnnotatedStringIDFunctions.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class AnnotatedStringIDFunctions {
                public static String idRetNonNull(String s) {
                    return s;
                }
                @Nullable
                public static String idRetNullable(String s) {
                    return s;
                }
            }
            """)
        .addSourceLines(
            "UnannotatedStringIDFunctions.java",
            """
            package com.uber.nullaway.lib.unannotated;
            import javax.annotation.Nullable;
            public class UnannotatedStringIDFunctions {
                public static String idRetNonNull(String s) {
                    return s;
                }
                @Nullable
                public static String idRetNullable(String s) {
                    return s;
                }
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.google.common.base.Function; // is Function<String, String!> from model
            import com.google.common.collect.Maps;
            import com.uber.nullaway.lib.unannotated.UnannotatedStringIDFunctions;
            import java.util.List;
            import java.util.Map;
            import javax.annotation.Nullable;
            class Test {
                public static Map<String, String> testFunctionOverrideMethodRef1(List<String> keys) {
                    return Maps.toMap(keys,
                            /* is Function<String, String!> */ AnnotatedStringIDFunctions::idRetNonNull);
                }
                public static Map<String, String> testFunctionOverrideMethodRef2(List<String> keys) {
                    return Maps.toMap(keys,
                            // BUG: Diagnostic contains: method returns @Nullable, but functional interface
                            /* is Function<String, String?> */ AnnotatedStringIDFunctions::idRetNullable);
                }
                public static Map<String, String> testFunctionOverrideMethodRef3(List<String> keys) {
                    return Maps.toMap(keys,
                            /* is Function<String, String!> */ UnannotatedStringIDFunctions::idRetNonNull);
                }
                public static Map<String, String> testFunctionOverrideMethodRef4(List<String> keys) {
                    // No report, since idRetNullable() is unannotated and restrictive annotations are off
                    return Maps.toMap(keys,
                            /* is Function<String, String?> */ UnannotatedStringIDFunctions::idRetNullable);
                }
            }
            """)
        .doTest();
  }

  @Test
  public void annotatedVsUnannotatedMethodRefOverrideWithRestrictiveAnnotations() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.nullaway.[a-zA-Z0-9.]+.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "AnnotatedStringIDFunctions.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class AnnotatedStringIDFunctions {
                public static String idRetNonNull(String s) {
                    return s;
                }
                @Nullable
                public static String idRetNullable(String s) {
                    return s;
                }
            }
            """)
        .addSourceLines(
            "UnannotatedStringIDFunctions.java",
            """
            package com.uber.nullaway.lib.unannotated;
            import javax.annotation.Nullable;
            public class UnannotatedStringIDFunctions {
                public static String idRetNonNull(String s) {
                    return s;
                }
                @Nullable
                public static String idRetNullable(String s) {
                    return s;
                }
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.google.common.base.Function; // is Function<String, String!> from model
            import com.google.common.collect.Maps;
            import com.uber.nullaway.lib.unannotated.UnannotatedStringIDFunctions;
            import java.util.List;
            import java.util.Map;
            import javax.annotation.Nullable;
            class Test {
                public static Map<String, String> testFunctionOverrideMethodRef1(List<String> keys) {
                    return Maps.toMap(keys,
                            /* is Function<String, String!> */ AnnotatedStringIDFunctions::idRetNonNull);
                }
                public static Map<String, String> testFunctionOverrideMethodRef2(List<String> keys) {
                    return Maps.toMap(keys,
                            // BUG: Diagnostic contains: method returns @Nullable, but functional interface
                            /* is Function<String, String?> */ AnnotatedStringIDFunctions::idRetNullable);
                }
                public static Map<String, String> testFunctionOverrideMethodRef3(List<String> keys) {
                    return Maps.toMap(keys,
                            /* is Function<String, String!> */ UnannotatedStringIDFunctions::idRetNonNull);
                }
                public static Map<String, String> testFunctionOverrideMethodRef4(List<String> keys) {
                    // Note: doesn't matter that the method ref is unannotated, since restrictive annotations
                    // are on.
                    return Maps.toMap(keys,
                            // BUG: Diagnostic contains: method returns @Nullable, but functional interface
                            /* is Function<String, String?> */ UnannotatedStringIDFunctions::idRetNullable);
                }
            }
            """)
        .doTest();
  }

  @Test
  public void methodRefToNullUnmarked() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
              interface I {
                void m(@Nullable Object o);
              }
              @NullUnmarked
              void unmarkedParam(Object o) {}
              @NullUnmarked
              void nonNullParam(@NonNull Object o) {}
              void test() {
                I i = this::unmarkedParam;
                // BUG: Diagnostic contains: parameter o of referenced method is @NonNull
                I i2 = this::nonNullParam;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void methodRefToNullUnmarkedVarargs() {
    makeTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true"))
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
              interface I {
                void m(Object @Nullable ... o);
              }
              @NullUnmarked
              void unmarkedParam(Object... o) {}
              @NullUnmarked
              void nonNullParam(Object @NonNull ... o) {}
              void test() {
                I i = this::unmarkedParam;
                // BUG: Diagnostic contains: parameter o of referenced method is @NonNull
                I i2 = this::nonNullParam;
              }
            }
            """)
        .doTest();
  }
}
