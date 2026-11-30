/*
 * Copyright (c) 2022 Uber Technologies, Inc.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package com.uber.nullaway;

import com.google.errorprone.BugCheckerRefactoringTestHelper;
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
public class CustomLibraryModelsTests {

  private CompilationTestHelper makeLibraryModelsTestHelperWithArgs(List<String> args) {
    return CompilationTestHelper.newInstance(NullAway.class, getClass()).setArgs(args);
  }

  @Rule public final TemporaryFolder temporaryFolder = new TemporaryFolder();

  @Test
  public void conditionalReturnMethodReferenceChecksEveryModeledParameter() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                List.of("-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.ConditionalReturns;
            import java.util.function.BiFunction;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              BiFunction<Object, Object, Object> nonNullInputs() {
                return ConditionalReturns::both;
              }

              BiFunction<@Nullable Object, Object, Object> nullableFirstInput() {
                // BUG: Diagnostic contains: referenced method returns @Nullable
                return ConditionalReturns::both;
              }

              BiFunction<Object, @Nullable Object, Object> nullableSecondInput() {
                // BUG: Diagnostic contains: referenced method returns @Nullable
                return ConditionalReturns::both;
              }

              BiFunction<@Nullable Object, @Nullable Object, @Nullable Object> nullableResult() {
                return ConditionalReturns::both;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableReturnModelOnConstructorReferenceDoesNotCrash() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                List.of("-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.ConditionalReturns;
            import java.util.function.Function;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              // Even a nullable return model cannot make a constructor allocation nullable.
              Function<Object, ConditionalReturns> nonNullInput() {
                return ConditionalReturns::new;
              }

              Function<@Nullable Object, ConditionalReturns> nullableInput() {
                return ConditionalReturns::new;
              }
            }
            """)
        .doTest();
  }

  /** Pins the existing conservative behavior: references to varargs methods skip the hook. */
  @Test
  public void conditionalReturnModelDoesNotRefineVarargsMethodReference() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                List.of("-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.ConditionalReturns;
            import java.util.function.Function;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              Function<Object[], Object> fixedArity() {
                // BUG: Diagnostic contains: referenced method returns @Nullable
                return ConditionalReturns::varargs;
              }

              Function<Object, Object> variableArity() {
                // BUG: Diagnostic contains: referenced method returns @Nullable
                return ConditionalReturns::varargs;
              }

              Function<Object[], @Nullable Object> nullableResult() {
                return ConditionalReturns::varargs;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void allowLibraryModelsOverrideAnnotations() {
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber"))
        .addSourceLines(
            "AnnotatedWithModels.java",
            """
            package com.uber;
            public class AnnotatedWithModels {
               Object field = new Object();
               // implicitly @Nullable due to library model
               Object returnsNullFromModel() {
                  // null is valid here only because of the library model
                  return null;
               }
               Object nullableReturn() {
                   // BUG: Diagnostic contains: returning @Nullable
                   return returnsNullFromModel();
               }
               void run() {
                   // just to make sure, flow analysis is also impacted by library models information
                  Object temp = returnsNullFromModel();
                   // BUG: Diagnostic contains: assigning @Nullable
                  this.field = temp;
               }
            }
            """)
        .doTest();
  }

  @Test
  public void libraryModelsOverrideRestrictiveAnnotations() {
    makeLibraryModelsTestHelperWithArgs(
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
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFIWithModelOverride;
            import javax.annotation.Nullable;
            public class Test {
              void bar(RestrictivelyAnnotatedFIWithModelOverride f) {
                 // Param is @NullableDecl in bytecode, overridden by library model
                 // BUG: Diagnostic contains: passing @Nullable parameter 'null' where @NonNull
                 f.apply(null);
              }
              void foo() {
                RestrictivelyAnnotatedFIWithModelOverride func = (x) -> {
                 // Param is @NullableDecl in bytecode, overridden by library model, thus safe
                 return x.toString();
                };
              }
              void baz() {
                 // Safe to pass, since Function can't have a null instance parameter
                 bar(Object::toString);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaReturnIsCheckedAgainstModeledNonNullReturnOfUnannotatedInterface() {
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.NonNullReturnFunction;
            import java.util.function.Function;
            class Test {
              static void takeModeled(NonNullReturnFunction<String, String> f) {}
              static void takeUnmodeled(Function<String, String> f) {}
              static void expressionBodyToModeled() {
                // BUG: Diagnostic contains: returning @Nullable expression
                takeModeled(x -> null);
              }
              static void blockBodyToModeled() {
                // BUG: Diagnostic contains: returning @Nullable expression
                takeModeled(x -> { return null; });
              }
              static void expressionBodyToUnmodeled() {
                takeUnmodeled(x -> null);
              }
              static void blockBodyToUnmodeled() {
                takeUnmodeled(x -> { return null; });
              }
            }
            """)
        .doTest();
  }

  @Test
  public void libraryModelsAndSelectiveSkippingViaCommandLineOptions() {
    // First test with the library models in effect
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated"))
        .addSourceLines(
            "CallMethods.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.UnannotatedWithModels;
            import javax.annotation.Nullable;
            public class CallMethods {
              Object testWithoutCheck(UnannotatedWithModels u) {
                 // BUG: Diagnostic contains: returning @Nullable expression from method with @NonNull return type
                 return u.returnsNullUnannotated();
              }
              Object testWithCheck(@Nullable Object o) {
                 if (UnannotatedWithModels.isNonNull(o)) {
                   return o;
                 }
                 return new Object();
              }
            }
            """)
        .addSourceLines(
            "OverrideCheck.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.UnannotatedWithModels;
            import javax.annotation.Nullable;
            public class OverrideCheck extends UnannotatedWithModels {
              @Nullable
              public Object returnsNullUnannotated() {
                 return null;
              }
            }
            """)
        .doTest();
    // Now test disabling the library model
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:IgnoreLibraryModelsFor=com.uber.lib.unannotated.UnannotatedWithModels.returnsNullUnannotated,com.uber.lib.unannotated.UnannotatedWithModels.isNonNull"))
        .addSourceLines(
            "CallMethods.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.UnannotatedWithModels;
            import javax.annotation.Nullable;
            public class CallMethods {
              Object testWithoutCheck(UnannotatedWithModels u) {
                 // Ok. Library model ignored
                 return u.returnsNullUnannotated();
              }
              Object testWithoutCheckNonIgnoredMethod(UnannotatedWithModels u) {
                 // BUG: Diagnostic contains: returning @Nullable expression from method with @NonNull return type
                 return u.returnsNullUnannotated2();
              }
              Object testWithCheck(@Nullable Object o) {
                 if (UnannotatedWithModels.isNonNull(o)) {
                   // BUG: Diagnostic contains: returning @Nullable expression from method with @NonNull return type
                   return o;
                 }
                 return new Object();
              }
            }
            """)
        .addSourceLines(
            "OverrideCheck.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.UnannotatedWithModels;
            import javax.annotation.Nullable;
            public class OverrideCheck extends UnannotatedWithModels {
              @Nullable // Still safe, because the method is not @NonNull, it's unannotated
            // without model!
              public Object returnsNullUnannotated() {
                 return null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void libraryModelsAndSelectiveSkippingViaCommandLineOptions2() {
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:UnannotatedSubPackages=com.uber.lib.unannotated",
                "-XepOpt:NullAway:AcknowledgeRestrictiveAnnotations=true",
                "-XepOpt:NullAway:IgnoreLibraryModelsFor=com.uber.lib.unannotated.RestrictivelyAnnotatedFIWithModelOverride.apply"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.RestrictivelyAnnotatedFIWithModelOverride;
            import javax.annotation.Nullable;
            public class Test {
              void bar(RestrictivelyAnnotatedFIWithModelOverride f) {
                 // Param is @NullableDecl in bytecode, and library model making it non-null is skipped
                 f.apply(null);
              }
              void foo() {
                RestrictivelyAnnotatedFIWithModelOverride func = (x) -> {
                 // Param is @NullableDecl in bytecode, and overriding library model is ignored, thus unsafe
                 // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                 return x.toString();
                };
              }
              void baz() {
                 // BUG: Diagnostic contains: unbound instance method reference cannot be used
                 bar(Object::toString);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void modeledNullableParameterUsedByFilterMethodReference() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:AnnotatedPackages=com.uber")))
        .addSourceLines(
            "List.java",
            """
            package com.uber;

            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            public interface List<T extends @Nullable Object> {
              Stream<T> stream();
            }
            """)
        .addSourceLines(
            "Stream.java",
            """
            package com.uber;

            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            public interface Stream<T extends @Nullable Object> {
              Stream<T> filter(Predicate<? super T> predicate);
              boolean anyMatch(Predicate<? super T> predicate);
            }
            """)
        .addSourceLines(
            "Predicate.java",
            """
            package com.uber;

            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            public interface Predicate<T extends @Nullable Object> {
              boolean test(T value);
            }
            """)
        .addSourceLines(
            "Test.java",
            """
            package com.uber;

            import com.uber.lib.unannotated.UnannotatedWithModels;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              static boolean hasNonNullString(List<@Nullable String> strings) {
                return strings.stream()
                    // we expect no warning here, since a library model indicates
                    // the parameter of isNonNull is @Nullable
                    .filter(UnannotatedWithModels::isNonNull)
                    .anyMatch(string -> true);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void libraryModelsAndOverridingFieldNullability() {
    makeLibraryModelsTestHelperWithArgs(
            Arrays.asList(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.UnannotatedWithModels;
            public class Test {
               UnannotatedWithModels uwm = new UnannotatedWithModels();
               Object nonnullField = new Object();
               void assignNullableFromLibraryModelField() {
                  // BUG: Diagnostic contains: assigning @Nullable
                  this.nonnullField = uwm.nullableFieldUnannotated1;
                  // BUG: Diagnostic contains: assigning @Nullable
                  this.nonnullField = uwm.nullableFieldUnannotated2;
               }
               void flowTest() {
                  if(uwm.nullableFieldUnannotated1 != null) {
                     // no error here, to check that library models only initialize  flow store
                     this.nonnullField = uwm.nullableFieldUnannotated1;
                  }
               }
               String dereferenceTest() {
                  // BUG: Diagnostic contains: dereferenced expression 'uwm.nullableFieldUnannotated1' is @Nullable
                  return uwm.nullableFieldUnannotated1.toString();
               }
               void assignmentTest() {
                  uwm.nullableFieldUnannotated1 = null;
               }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1194() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:AnnotatedPackages=com.uber")))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.ProviderNullMarkedViaModel;
            import org.jspecify.annotations.Nullable;
            public class Test {
              void use(Object o) {}
              void f(Object o) {
                use(o);
                // BUG: Diagnostic contains: passing @Nullable parameter
                use(provider.get());
              }
              ProviderNullMarkedViaModel<@Nullable Object> provider = () -> null;
            }
            """)
        .doTest();
  }

  @Test
  public void methodTypeVarNullableUpperBound() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.ProviderNullMarkedViaModel;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void test() {
                ProviderNullMarkedViaModel<@Nullable Object> p = ProviderNullMarkedViaModel.of(null);
                // BUG: Diagnostic contains: dereferenced expression 'p.get()' is @Nullable
                p.get().toString();
                // BUG: Diagnostic contains: passing @Nullable parameter 'null' where @NonNull is required
                ProviderNullMarkedViaModel<Object> q = ProviderNullMarkedViaModel.of(null);
                ProviderNullMarkedViaModel<Object> r = ProviderNullMarkedViaModel.of(new Object());
                r.get().toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedTypeAnnotation() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void test() {
                NestedAnnots<@Nullable String> g = NestedAnnots.genericMethod(String.class);
                NestedAnnots<Integer> g2 = NestedAnnots.genericMethod(Integer.class);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void topLevelAnnotationOnWildcardSubstitutedMethodType() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import com.uber.lib.unannotated.Box;
            import org.jspecify.annotations.*;

            @NullMarked
            class Test {
              void use(Object source, Box<?> box) {
                // We have a library model on the orElse method making its parameter and return type @Nullable.
                // This test ensures we do not crash when we invoke orElse on a Box<?>; before we tried to create
                // the invalid type `@Nullable ?` which led to an assertion failure
                Object sourceToUse =
                    source instanceof Box<?> matched ? matched.orElse(null) : source;
                // BUG: Diagnostic contains: dereferenced expression 'box.orElse(null)' is @Nullable
                box.orElse(null).toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void deeplyNestedTypeAnnot() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testPositive(NestedAnnots<NestedAnnots<String>> p) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> type argument for T of NestedAnnots: a non-wildcard type argument must have the same nullability in source and target; source has String where target requires @Nullable String
                NestedAnnots.deeplyNested(p);
              }
              void testNegative(NestedAnnots<NestedAnnots<@Nullable String>> p) {
                NestedAnnots.deeplyNested(p);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedArray1() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testPositive() {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> component type -> type argument for T of NestedAnnots: source has @Nullable String where target requires String
                NestedAnnots<NestedAnnots<String>[]> unused = NestedAnnots.nestedArray1();
              }
              void testNegative() {
                NestedAnnots<NestedAnnots<@Nullable String>[]> unused = NestedAnnots.nestedArray1();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedArray2() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testPositive() {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots: source has String @Nullable [] where target requires String []
                NestedAnnots<String[]> unused = NestedAnnots.nestedArray2();
              }
              void testNegative() {
                NestedAnnots<String @Nullable []> unused = NestedAnnots.nestedArray2();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedWildcards() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testUpper(NestedAnnots<@Nullable String> t) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> upper bound of wildcard: source has @Nullable String where target requires String
                NestedAnnots.wildcardUpper(t);
              }
              void testLower(NestedAnnots<String> t) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> lower bound of wildcard: source has String where target requires a supertype of @Nullable String
                NestedAnnots.wildcardLower(t);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nestedWildcardWithCapturedTypeVariableBound() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {

              NestedAnnots<? extends String> testDirect(
                  NestedAnnots<? extends String> receiver) {
                // should reject since return type of wildcardUpperTypeVariable
                // is modeled to be NestedAnnots<? extends @Nullable T>, which
                // here is incompatible with the return type NestedAnnots<? extends String>
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> upper bound of wildcard: source has @Nullable String where target requires String
                return receiver.wildcardUpperTypeVariable();
              }

              NestedAnnots<? extends String> testWithSelf(
                  NestedAnnots<? extends String> receiver) {
                // should reject since return type of wildcardUpperTypeVariable
                // is modeled to be NestedAnnots<? extends @Nullable T>, which
                // here is incompatible with the return type NestedAnnots<? extends String>
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> upper bound of wildcard: source has @Nullable String where target requires String
                return receiver.self().wildcardUpperTypeVariable();
              }


              NestedAnnots<? extends String> testWithVar(
                  NestedAnnots<? extends String> receiver) {
                var foo = receiver;
                // should reject since return type of wildcardUpperTypeVariable
                // is modeled to be NestedAnnots<? extends @Nullable T>, which
                // here is incompatible with the return type NestedAnnots<? extends String>
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots -> upper bound of wildcard: source has @Nullable String where target requires String
                return foo.wildcardUpperTypeVariable();
              }

            }
            """)
        .doTest();
  }

  @Test
  public void nestedAnnotationsOnUnboundedWildcardBounds() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.UnboundWildcards;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {

              UnboundWildcards<? extends Object> testLiteral() {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of UnboundWildcards -> upper bound of wildcard: source has @Nullable Object where target requires Object
                return UnboundWildcards.literalWildcard();
              }

              UnboundWildcards<? extends @Nullable Object> testLiteralCompatible() {
                return UnboundWildcards.literalWildcard();
              }

              UnboundWildcards<? extends Object> testCaptured(
                  UnboundWildcards<?> receiver) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of UnboundWildcards -> upper bound of wildcard: source has @Nullable Object where target requires Object
                return receiver.self().typeVariable();
              }

              UnboundWildcards<? extends @Nullable Object> testCapturedCompatible(
                  UnboundWildcards<?> receiver) {
                return receiver.self().typeVariable();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void multipleArgs() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.NestedAnnots;
            import org.jspecify.annotations.*;
            @NullMarked
            public class Test {
              void testPositive() {
                NestedAnnots.multipleArgs(
                    // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots: source has @Nullable String where target requires String
                    new NestedAnnots<@Nullable String>(),
                    // BUG: Diagnostic contains: incompatible nullability in type argument for T of NestedAnnots: a non-wildcard type argument must have the same nullability in source and target; source has Integer where target requires @Nullable Integer
                    new NestedAnnots<Integer>());
              }
              void testNegative() {
                NestedAnnots.multipleArgs(
                    new NestedAnnots<String>(), new NestedAnnots<@Nullable Integer>());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void lambdaReturnUsesNestedLibraryModelAnnotation() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.LambdaBox;
            import com.uber.lib.unannotated.LambdaModel;
            import org.jspecify.annotations.*;

            @NullMarked
            class Test {
              LambdaBox<String> test() {
                return LambdaModel.map(unused -> null);
              }

              LambdaBox<String> testExplicitTypeArgument() {
                return LambdaModel.<String>map(unused -> null);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void methodReferenceReturnUsesNestedLibraryModelAnnotation() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.LambdaBox;
            import com.uber.lib.unannotated.LambdaModel;
            import org.jspecify.annotations.*;

            @NullMarked
            class Test {
              LambdaBox<String> test() {
                return LambdaModel.map(Test::returnsNullable);
              }

              LambdaBox<String> testExplicitTypeArgument() {
                return LambdaModel.<String>map(Test::returnsNullable);
              }

              static @Nullable String returnsNullable(String unused) {
                return null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nonGenericModeledMethodUsesModeledFunctionReturn() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.LambdaModel;
            import org.jspecify.annotations.*;

            @NullMarked
            class Test {
              void test() {
                LambdaModel.apply(unused -> null);
                LambdaModel.apply(Test::returnsNullable);
                LambdaModel.apply((unused -> null));
                LambdaModel.apply((Test::returnsNullable));
              }

              static @Nullable String returnsNullable(String unused) {
                return null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void functionalInterfaceParameterUsesNestedLibraryModelLowerBound() {
    makeLibraryModelsTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                Arrays.asList(
                    "-d",
                    temporaryFolder.getRoot().getAbsolutePath(),
                    "-XepOpt:NullAway:OnlyNullMarked=true")))
        .addSourceLines(
            "Test.java",
            """
            import com.uber.lib.unannotated.LambdaModel;
            import org.jspecify.annotations.*;

            @NullMarked
            class Test {
              void test() {
                LambdaModel.consume(value -> {
                  // BUG: Diagnostic contains: dereferenced expression 'value' is @Nullable
                  value.length();
                });
                LambdaModel.consume(Test::acceptsNullable);
                // BUG: Diagnostic contains: parameter value of referenced method is @NonNull
                LambdaModel.consume(Test::acceptsNonNull);
              }

              static void acceptsNullable(@Nullable String value) {}

              static void acceptsNonNull(String value) {}
            }
            """)
        .doTest();
  }

  @Test
  public void suggestRemovingUnnecessaryCastToNonNullFromLibraryModel() {
    var testHelper =
        BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
            .setArgs(
                "-d",
                temporaryFolder.getRoot().getAbsolutePath(),
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:SuggestSuppressions=true");
    testHelper
        .addInputLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              public static <T> T castToNonNull(String reason, T value, int line) {
                if (value == null) {
                  throw new NullPointerException(reason + " at line " + line);
                }
                return value;
              }
              Object test1(Object o) {
                return Test.castToNonNull("CAST_REASON",o,42);
              }
            }
            """)
        .addOutputLines(
            "out/Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              public static <T> T castToNonNull(String reason, T value, int line) {
                if (value == null) {
                  throw new NullPointerException(reason + " at line " + line);
                }
                return value;
              }
              Object test1(Object o) {
                return o;
              }
            }
            """)
        .doTest();
  }
}
