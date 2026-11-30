/*
 * Copyright (c) 2024 Uber Technologies, Inc.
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

package com.uber.nullaway.jspecify;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.NullAwayTestsBase;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.Arrays;
import org.junit.Assume;
import org.junit.Test;

public class JSpecifyArrayTests extends NullAwayTestsBase {

  @Test
  public void arrayTopLevelAnnotationDereference() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static Integer @Nullable [] fizz = {1};
              static void foo() {
                // BUG: Diagnostic contains: dereferenced expression 'fizz' is @Nullable
                int bar = fizz.length;
              }
              static void bar() {
                // BUG: Diagnostic contains: dereferenced expression 'fizz' is @Nullable
                int bar = fizz[0];
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayTopLevelAnnotationAssignment() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              Object foo = new Object();
              void m( Integer @Nullable [] bar) {
                  // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
                  foo = bar;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayContentsAnnotationDereference() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String [] fizz = {"1"};
              static Object foo = new Object();
              static void foo() {
                  // BUG: Diagnostic contains: dereferenced expression 'fizz[0]' is @Nullable
                  int bar = fizz[0].length();
                  // OK: valid dereference since only elements of the array can be null
                  foo = fizz.length;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayContentsAnnotationAssignment() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              Object fizz = new Object();
              void m( @Nullable Integer [] foo) {
                  // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
                  fizz = foo[0];
                  // OK: valid assignment since only elements can be null
                  fizz = foo;
              }
            }
            """)
        .doTest();
  }

  /**
   * Currently in JSpecify mode, JSpecify syntax only applies to type-use annotations. Declaration
   * annotations preserve their existing behavior, with annotations being treated on the top-level
   * type. We will very likely revisit this design in the future.
   */
  @Test
  public void arrayDeclarationAnnotation() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import javax.annotation.Nullable;
            class Test {
              static @Nullable String [] fizz = {"1"};
              static Object o1 = new Object();
              static void foo() {
                  // This should not report an error while using JSpecify type-use annotation
                  // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
                  o1 = fizz;
                  // This should not report an error while using JSpecify type-use annotation
                  // BUG: Diagnostic contains: dereferenced expression 'fizz' is @Nullable
                  o1 = fizz.length;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayContentsAndTopLevelAnnotation() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String @Nullable [] fizz = {"1"};
              static Object foo = new Object();
              static void foo() {
                 if (fizz != null) {
                    String s = fizz[0];
                    // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                    int l1 = s.length();
                    if (s != null){
                       // OK: handled by null check
                       int l2 = s.length();
                    }
                 }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableElementReadKeepsWhatDataflowKnows() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void readWithoutCheck(@Nullable String[] array) {
                String element = array[0];
                // BUG: Diagnostic contains: dereferenced expression 'element' is @Nullable
                element.hashCode();
              }
              static void readWhenNull(@Nullable String[] array) {
                if (array[0] == null) {
                  String element = array[0];
                  // BUG: Diagnostic contains: dereferenced expression 'element' is @Nullable
                  element.hashCode();
                }
              }
              static void readWhenNonNull(@Nullable String[] array) {
                if (array[0] != null) {
                  String element = array[0];
                  element.hashCode();
                }
              }
              static void readAfterNullStore(@Nullable String[] array) {
                array[0] = null;
                String element = array[0];
                // BUG: Diagnostic contains: dereferenced expression 'element' is @Nullable
                element.hashCode();
              }
              static String returnWhenNull(@Nullable String[] array) {
                if (array[0] == null) {
                  // BUG: Diagnostic contains: returning @Nullable expression
                  return array[0];
                }
                return "";
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableAssignmentNonnullArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static String [] foo = new String[10];
              static void foo() {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                foo[1] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void inheritedArrayElementTakesNullnessFromSupertypeArgument() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class Holder<T extends @Nullable Object> {
                T[] array;
                T[][] matrix;
                Holder(T[] array, T[][] matrix) {
                  this.array = array;
                  this.matrix = matrix;
                }
              }
              static class NullableHolder extends Holder<@Nullable String> {
                NullableHolder(@Nullable String[] array, @Nullable String[][] matrix) {
                  super(array, matrix);
                }
                void store() {
                  array[0] = null;
                }
                void storeIntoInnerArray() {
                  matrix[0][0] = null;
                }
              }
              static class NonNullHolder extends Holder<String> {
                NonNullHolder(String[] array, String[][] matrix) {
                  super(array, matrix);
                }
                void store() {
                  // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                  array[0] = null;
                }
                void storeIntoInnerArray() {
                  // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                  matrix[0][0] = null;
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableAssignmentNullableArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String [] foo = new String[10];
              static void foo() {
                // OK: since array elements are @Nullable
                foo[1] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableAssignmentLocalArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void foo() {
                String [] nonNullArray = new String[10];
                @Nullable String [] nullableArray = new String[10];
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                nonNullArray[1] = null;
                // OK: since array elements are @Nullable
                nullableArray[1] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableAssignmentParameterArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void fizz(String[] nonNullArray, @Nullable String[] nullableArray) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                nonNullArray[1] = null;
                // OK: since array elements are @Nullable
                nullableArray[1] = null;
              }
              public static void main(String[] args) {
                String[] foo = new String[10];
                @Nullable String[] bar = new String[10];
                fizz(foo, bar);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1800() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Test<E> {
              void nullableElements(@Nullable Test[] array) {
                array[0] = null;
                Objects.requireNonNull(array)[0] = null;
              }
              void nonNullElements(Test[] array) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                array[0] = null;
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                Objects.requireNonNull(array)[0] = null;
              }
            }
            """)
        .doTest();
  }

  /**
   * An enhanced-for loop variable gets its array type from {@code getEnhancedForLoopElementType},
   * which the parameter in {@link #issue1800} does not reach.
   */
  @Test
  public void issue1800EnhancedForLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Test<E> {
              void nullableElements(@Nullable Test[][] array) {
                for (var row : array) {
                  // OK: @Nullable binds to the innermost element, so row has @Nullable contents
                  row[0] = null;
                }
              }
              void nonNullElements(Test[][] array) {
                for (var row : array) {
                  // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                  row[0] = null;
                }
              }
            }
            """)
        .doTest();
  }

  /**
   * A conditional expression in an array store gets its type from {@code
   * getConditionalExpressionType}, which the parameter in {@link #issue1800} does not reach.
   */
  @Test
  public void issue1800Ternary() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Test<E> {
              void nullableElements(boolean b, @Nullable Test[] array) {
                // OK: since array elements are @Nullable
                (b ? array : array)[0] = null;
              }
              void nonNullElements(boolean b, Test[] array) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                (b ? array : array)[0] = null;
              }
            }
            """)
        .doTest();
  }

  /**
   * A raw array and a parameterized array type are compared on the nullability of their components
   * alone, so a missing type argument is not reported on its own.
   */
  @Test
  public void rawArrayToParameterizedArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Test<E> {
              static void takesParameterized(Test<String>[] array) {}
              static void passNonNullElements(Test[] array) {
                // OK: the components agree on nullability
                takesParameterized(array);
              }
              static void passNullableElements(@Nullable Test[] array) {
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Test where target requires Test<String>
                takesParameterized(array);
              }
              static Test<String>[] returnNonNullElements(Test[] array) {
                // OK: the components agree on nullability
                return array;
              }
              static Test<String>[] returnNullableElements(@Nullable Test[] array) {
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Test where target requires Test<String>
                return array;
              }
              static void assignNonNullElements(Test[] array) {
                // OK: the components agree on nullability
                Test<String>[] assigned = array;
              }
              static void assignNullableElements(@Nullable Test[] array) {
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Test where target requires Test<String>
                Test<String>[] assigned = array;
              }
              static void passNonNullElementsThroughTernary(boolean b, Test[] array) {
                // OK: the components agree on nullability
                takesParameterized(b ? array : array);
              }
              static void passNullableElementsThroughTernary(boolean b, @Nullable Test[] array) {
                // BUG: Diagnostic contains: Conditional expression must have type Test<String> [] but the sub-expression has type @Nullable Test []
                takesParameterized(b ? array : array);
              }
            }
            """)
        .doTest();
  }

  /**
   * An array with a raw component type reaches generic method inference, since {@code
   * generateConstraintsForPseudoAssignment} bails out only on a null {@code getTreeType} result.
   */
  @Test
  public void rawArrayAsGenericMethodArgument() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Test<E> {
              static <T> void takesArray(T[] array) {}
              static void nonNullElements(Test[] array) {
                // OK: the components are @NonNull, so T is not constrained to be @Nullable
                takesArray(array);
              }
              static void nullableElements(@Nullable Test[] array) {
                // BUG: Diagnostic contains: inference failure: type variable T is constrained to be @Nullable, but its upper bound requires it to be @NonNull
                takesArray(array);
              }
            }
            """)
        .doTest();
  }

  /**
   * An array-element write follows the component nullability when the element type is a
   * parameterized type, which no other test covers. {@code Gen<String>} is not raw, so this case
   * cannot fail if the rule for raw array types regresses.
   */
  @Test
  public void nullableAssignmentParameterArrayWithParameterizedElementType() {
    makeHelper()
        .addSourceLines(
            "Gen.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            public class Gen<E> {
              void nullableElements(@Nullable Gen<String>[] array) {
                // OK: since array elements are @Nullable
                array[0] = null;
              }
              void nonNullElements(Gen<String>[] array) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                array[0] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arraySubtyping() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void test(@Nullable Integer[] nullableIntArr, Integer[] nonnullIntArr) {
                // legal
                Integer[] x1 = nonnullIntArr;
                // legal
                @Nullable Integer[] x2 = nullableIntArr;
                // legal (covariant array subtypes)
                x2 = nonnullIntArr;
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Integer where target requires Integer
                x1 = nullableIntArr;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arraySubtypingWithNewExpression() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void test() {
                // legal
                Integer[] x1 = new Integer[0];
                // legal (covariant array subtypes)
                @Nullable Integer[] x2 = new Integer[0];
                // legal
                x2 = new @Nullable Integer[0];
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Integer where target requires Integer
                x1 = new @Nullable Integer[0];
              }
            }
            """)
        .doTest();
  }

  @Test
  public void multiDimensionalArraySubtypingWithNewExpression() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void test() {
                // legal; the nullability of the element type must be preserved across every
                // dimension of the creation expression
                @Nullable Integer[][] x1 = new @Nullable Integer[3][4];
                @Nullable Integer[][][] x2 = new @Nullable Integer[1][2][3];
                // BUG: Diagnostic contains: incompatible nullability in component type -> component type: source has @Nullable Integer where target requires Integer
                Integer[][] x3 = new @Nullable Integer[3][4];
                // an array creation with an initializer has no explicit dimension expressions, but
                // still creates a single-dimension array
                @Nullable Integer[] x4 = new @Nullable Integer[]{null};
                // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Integer where target requires Integer
                Integer[] x5 = new @Nullable Integer[]{null};
                // the reverse direction is legal by covariant array subtyping
                @Nullable Integer[] y1 = new Integer[3];
                @Nullable Integer[][] y2 = new Integer[3][4];
              }
            }
            """)
        .doTest();
  }

  @Test
  public void multiDimensionalArrayCovariance() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void test(
                  Integer[][] nonnull2D,
                  Integer[][][] nonnull3D,
                  @Nullable Integer[][] nullableElems2D,
                  @Nullable Integer[][][] nullableElems3D,
                  Integer[] @Nullable [] nullableInner) {
                // legal; covariance applies at every dimension, not just the outermost one
                @Nullable Integer[][] x1 = nonnull2D;
                @Nullable Integer[][][] x2 = nonnull3D;
                // legal; the nullable dimension here is the inner array level
                Integer[] @Nullable [] x3 = nonnull2D;
                // legal; covariance at two levels at once, on the inner arrays and on the
                // innermost elements
                @Nullable Integer[] @Nullable [] x4 = new Integer[3][4];
                // an error, and one that went unreported before #1711: a rank mismatch between
                // the declared type and the type computed for the creation expression made
                // CheckIdenticalNullabilityVisitor#visitArrayType bail out, so the innermost
                // element types were never compared
                // BUG: Diagnostic contains: incompatible nullability in component type -> component type: source has @Nullable Integer where target requires Integer
                Integer[] @Nullable [] y4 = new @Nullable Integer[3][4];
                // BUG: Diagnostic contains: incompatible nullability in component type -> component type: source has @Nullable Integer where target requires Integer
                Integer[][] y1 = nullableElems2D;
                // BUG: Diagnostic contains: incompatible nullability in component type -> component type -> component type: source has @Nullable Integer where target requires Integer
                Integer[][][] y2 = nullableElems3D;
                // BUG: Diagnostic contains: incompatible nullability in component type: source has Integer @Nullable [] where target requires Integer []
                Integer[][] y3 = nullableInner;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arraysAndGenerics() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            class Test {
              void foo(List<@Nullable Integer[]> l) {}
              void testPositive(List<Integer[]> p) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for E of List -> component type: a non-wildcard type argument must have the same nullability in source and target; source has Integer where target requires @Nullable Integer
                foo(p);
              }
              void testNegative(List<@Nullable Integer[]> p) {
                foo(p);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void genericArraysReturnedAndPassed() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static class Foo<T> {}
              static class Bar<T> {
                Foo<T>[] getFoosPositive() {
                  @Nullable Foo<T>[] result = new Foo[0];
                  // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Foo<T> where target requires Foo<T>
                  return result;
                }
                Foo<T>[] getFoosNegative() {
                  Foo<T>[] result = new Foo[0];
                  return result;
                }
                void takeFoos(Foo<T>[] foos) {}
                void callTakeFoosPositive(@Nullable Foo<T>[] p) {
                  // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Foo<T> where target requires Foo<T>
                  takeFoos(p);
                }
                void callTakeFoosNegative(Foo<T>[] p) {
                  takeFoos(p);
                }
                void takeFoosVarargs(Foo<T>[]... foos) {}
                void callTakeFoosVarargsPositive(@Nullable Foo<T>[] p, Foo<T>[] p2) {
                  // Under the hood, a @Nullable Foo<T>[][] is passed, which is not a subtype
                  // of the formal parameter type Foo<T>[][]
                  // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Foo<T> where target requires Foo<T>
                  takeFoosVarargs(p);
                  // BUG: Diagnostic contains: incompatible nullability in component type: source has @Nullable Foo<T> where target requires Foo<T>
                  takeFoosVarargs(p2, p);
                }
                void callTakeFoosVarargsNegative(Foo<T>[] p) {
                  takeFoosVarargs(p);
                }
                void takeNullableFoosVarargs(@Nullable Foo<T>[]... foos) {}
                void callTakeNullableFoosVarargsNegative(@Nullable Foo<T>[] p1, Foo<T>[] p2) {
                  takeNullableFoosVarargs(p1);
                  takeNullableFoosVarargs(p2);
                  takeNullableFoosVarargs(p1, p2);
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void overridesReturnType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            class Test {
              class Super {
                @Nullable Integer[] foo() { return new @Nullable Integer[0]; }
                Integer[] bar() { return new Integer[0]; }
              }
              class Sub extends Super {
                @Override
                Integer[] foo() { return new Integer[0]; }
                @Override
                // BUG: Diagnostic contains: Method returns @Nullable Integer [], but overridden method returns Integer []
                @Nullable Integer[] bar() { return new @Nullable Integer[0]; }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void overridesParameterType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            class Test {
              class Super {
                void foo(@Nullable Integer[] p) { }
                void bar(Integer[] p) { }
              }
              class Sub extends Super {
                @Override
                // BUG: Diagnostic contains: Parameter has type Integer [], but overridden method has parameter type @Nullable Integer []
                void foo(Integer[] p) { }
                @Override
                void bar(@Nullable Integer[] p) { }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void explicitlyTypedLambdaParameterType() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              interface NullableElementsFi {
                void apply(@Nullable Integer[] p);
              }
              interface NonNullElementsFi {
                void apply(Integer[] p);
              }
              void test() {
                // BUG: Diagnostic contains: Parameter has type Integer [], but overridden method has parameter type @Nullable Integer []
                NullableElementsFi nonNullElements = (Integer[] p) -> {};
                NullableElementsFi nullableElements = (@Nullable Integer[] p) -> {};
                NullableElementsFi implicit = p -> {};
                NonNullElementsFi contravariant = (@Nullable Integer[] p) -> {};
              }
            }
            """)
        .doTest();
  }

  @Test
  public void ternaryOperator() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static Integer[] testPositive(Integer[] p, boolean t) {
                // BUG: Diagnostic contains: Conditional expression must have type Integer []
                Integer[] t1 = t ? new Integer[0] : new @Nullable Integer[0];
                // BUG: Diagnostic contains: Conditional expression must have type
                return t ? new @Nullable Integer[0] : new @Nullable Integer[0];
              }
              static void testPositiveTernaryMethodArgument(boolean t) {
                // BUG: Diagnostic contains: Conditional expression must have type
                Integer[] a = testPositive(t ? new Integer[0] : new @Nullable Integer[0], t);
              }
              static @Nullable Integer[] testNegative(boolean n) {
                @Nullable Integer[] t1 = n ? new @Nullable Integer[0] : new @Nullable Integer[0];
                @Nullable Integer[] t2 = n ? new Integer[0] : new @Nullable Integer[0];
                return n ? new @Nullable Integer[0] : new @Nullable Integer[0];
              }
              static void testNegativeTernaryMethodArgument(boolean t) {
                Integer[] a = testPositive(t ? new Integer[0] : new Integer[0], t);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void fieldAccessIndexArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String [] fizz = {"1"};
              static final int i = 0;
              static void foo() {
              if (fizz[i]!=null) {
               fizz[i].toString();
            }
                // BUG: Diagnostic contains: dereferenced expression 'fizz[i]' is @Nullable
               fizz[i].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void constantIndexArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String [] fizz = {"1"};
              static void foo() {
              if (fizz[0]!=null) {
                // OK: constant integer indexes are handled by dataflow
               fizz[0].toString();
            }
                // BUG: Diagnostic contains: dereferenced expression 'fizz[0]' is @Nullable
               fizz[0].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void localVariableIndexArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1"};
              static void foo() {
                int index = 1;
                if (fizz[index] != null) {
                // OK: local variable indexes are handled by dataflow
                  fizz[index].toString();
                }
                // BUG: Diagnostic contains: dereferenced expression 'fizz[index]' is @Nullable
                fizz[index].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void loopVariableIndex() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1"};
              static void foo() {
                for (int i = 0; i < fizz.length; i++) {
                  if (fizz[i] != null) {
                    fizz[i].toString();
                  }
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void forEachLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1"};
              static void foo() {
                for (String s : fizz) {
                  if (s != null) {
                    s.toString();
                  }
                  // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                  s.toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void methodInvocationIndexArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1"};
              static int getIndex() {
                return 0;
              }
              static final Integer i = 0;
              static void foo() {
                if (fizz[getIndex()] != null) {
                // index methods aren't handled by dataflow
                // BUG: Diagnostic contains: dereferenced expression 'fizz[getIndex()]' is @Nullable
                  fizz[getIndex()].toString();
                }
                if (fizz[i] != null) {
                // wrapper class indexes aren't handled by dataflow
                // BUG: Diagnostic contains: dereferenced expression 'fizz[i]' is @Nullable
                  fizz[i].toString();
                }
                // BUG: Diagnostic contains: dereferenced expression 'fizz[getIndex()]' is @Nullable
                fizz[getIndex()].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arithmeticIndexArray() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1", null};
              static void foo() {
                int i = 0;
                if (fizz[i+1] != null) {
                // index expressions aren't handled by dataflow
                // BUG: Diagnostic contains: dereferenced expression 'fizz[i+1]' is @Nullable
                  fizz[i+1].toString();
                }
                // BUG: Diagnostic contains: dereferenced expression 'fizz[i+1]' is @Nullable
                fizz[i+1].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayMethodInvocationIndex() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] getArray() { return new String[] {"1", null}; }
              static void foo() {
                if (getArray()[0] != null) {
                // array resulting from method invocation isn't handled by dataflow
                // BUG: Diagnostic contains: dereferenced expression 'getArray()[0]' is @Nullable
                  getArray()[0].toString();
                }
                // BUG: Diagnostic contains: dereferenced expression 'getArray()[0]' is @Nullable
                getArray()[0].toString();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void mismatchedIndexUse() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1", null};
              static void foo() {
                int i = 0;
                if (fizz[i] != null) {
                  // BUG: Diagnostic contains: dereferenced expression 'fizz[i+1]' is @Nullable
                  fizz[i+1].toString();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void indexUnderCastToItsOwnTypeIsTheSameIndex() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[] fizz = {"1"};
              static String intLiteralIndex() {
                if (fizz[0] != null) {
                  return fizz[(int) (0)].toString();
                }
                return "";
              }
              static String intVariableIndex(int i) {
                if (fizz[i] != null) {
                  return fizz[(int) (i)].toString();
                }
                return "";
              }
              static String narrowedLongIndex(long l) {
                // (int) l converts l, so fizz[(int) l] has no access path
                if (fizz[(int) l] != null) {
                  // BUG: Diagnostic contains: dereferenced expression 'fizz[(int) l]' is @Nullable
                  return fizz[(int) l].toString();
                }
                return "";
              }
            }
            """)
        .doTest();
  }

  @Test
  public void typeUseAndDeclarationAnnotationOnArray() {
    makeHelper()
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
              static String @Nullable[] foo2 = null;
              static void bar() {
                  if (foo2 !=null){
                       // annotation is treated as declaration
                       String bar = foo2[0].toString();
                  }
                  // BUG: Diagnostic contains: dereferenced expression 'foo2' is @Nullable
                  String bar = foo2[0].toString();
              }
              static @Nullable String @Nullable [] foo3 = null;
              static void fizz() {
                  if (foo3 !=null){
                       // annotation is also applied to the elements
                  // BUG: Diagnostic contains: dereferenced expression 'foo3[0]' is @Nullable
                       String bar = foo3[0].toString();
                  }
                  // BUG: Diagnostic contains: dereferenced expression 'foo3' is @Nullable
                  String bar = foo3[0].toString();
              }
              @Nullable Object [][] foo4 = null;
              Object @Nullable [][] foo5 = null;
              // BUG: Diagnostic contains: assigning @Nullable expression to @NonNull field
              Object [] @Nullable [] foo6 = null;
            }
            """)
        .doTest();
  }

  @Test
  public void unboxForEachLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
               void f(@Nullable Integer[] array) {
                 // BUG: Diagnostic contains: unboxing of a @Nullable value
                 for (int x : array) {}
               }
            }
            """)
        .doTest();
  }

  @Test
  public void unboxForEachLoopNonNull() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
               void f(Integer[] array) {
                 for (int x : array) {}
               }
            }
            """)
        .doTest();
  }

  @Test
  public void unboxArrayElement() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
               void f(@Nullable Integer[] array) {
                 for (int i = 0; i < array.length; i++) {
                   // BUG: Diagnostic contains: unboxing of a @Nullable expression 'array[i]'
                   int x = array[i];
                 }
               }
            }
            """)
        .doTest();
  }

  @Test
  public void unboxArrayElementNonNull() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class Test {
               void f(Integer[] array) {
                 for (int i = 0; i < array.length; i++) {
                   int x = array[i];
                 }
               }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1416() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.function.Function;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            class Test {
              void use(AsyncTask<AsyncTask<@Nullable Void>[]> tasks) {
                tasks.flatMap(readyTasks -> consume(readyTasks));
              }
              interface AsyncTask<T extends @Nullable Object> {
                <U extends @Nullable Object> AsyncTask<U> flatMap(
                    Function<T, ? extends AsyncTask<U>> mapper
                );
              }
              AsyncTask<@Nullable Void> consume(AsyncTask<@Nullable Void>[] tasks) {
                throw new UnsupportedOperationException("TODO");
              }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1417() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import org.jspecify.annotations.*;
            @NullMarked
            class NullableGenericInArray {
                interface Container<T extends @Nullable Object> {}
                Container<@Nullable Void> partOf(Container<@Nullable Void>[] tasks) {
                    return tasks[0];
                }
                Container<@Nullable Void> partOfWrong(@Nullable Container<@Nullable Void>[] tasks) {
                    // BUG: Diagnostic contains: returning @Nullable expression from method with @NonNull return type
                    return tasks[0];
                }
                @Nullable Container<@Nullable Void>[] partOfMulti(@Nullable Container<@Nullable Void>[][] tasks) {
                    return tasks[0];
                }
            }
            """)
        .doTest();
  }

  @Test
  public void recordConstructorParameter() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.Objects;
            import org.jspecify.annotations.*;
            @NullMarked
            public record Test(Object type, String filename, byte @Nullable [] value) {
              public static Test file(final String filename) {
                return new Test(new Object(), filename, null);
              }
              public Test {
                Objects.requireNonNull(type, "type");
                Objects.requireNonNull(filename, "filename");
              }
            }
            """)
        .doTest();
  }

  @Test
  public void issue1521() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            import java.util.Objects;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;

            @NullMarked
            // The annotation on the created array is what this test is about
            @SuppressWarnings("JSpecifyUnrecognizedAnnotationLocation")
            public class Test {
              private char @Nullable [] @Nullable [] foo = null;

              void test() {
                Objects.requireNonNull(foo)[0] = null;
              }

              void stillErrorsOnNonNullContents() {
                String @Nullable [] bar = null;
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                Objects.requireNonNull(bar)[0] = null;
              }

              static <T extends @Nullable Object> T id(T t) {
                return t;
              }

              void requireNonNullThroughIdentity() {
                Objects.requireNonNull(id(foo))[0] = null;
              }

              // char @Nullable [][] : the array reference is @Nullable; elements (char[]) are
              // @NonNull. Writing null into a[0] must still be reported.
              void nullableArrayOfNonNullInnerArrays() {
                char @Nullable [][] a = new char @Nullable [][]{};
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                a[0] = null;
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                Objects.requireNonNull(new char @Nullable [][]{})[0] = null;
              }

              // char [] @Nullable [] : outer elements are @Nullable char[]. Writes of null OK.
              // (Syntax suggested by reviewer for multi-dim element nullability.)
              void nullableOuterElementsOf2dArray() {
                char [] @Nullable [] b = new char [] @Nullable []{};
                b[0] = null;
                Objects.requireNonNull(new char [] @Nullable []{})[0] = null;
              }

              void bothDimensionsNullableWithoutRequireNonNull() {
                char @Nullable [] @Nullable [] c = new char @Nullable [] @Nullable []{};
                c[0] = null;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void nullableTypeArgumentStoredInWildcardArraySlot() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.concurrent.CompletableFuture;
            import org.jspecify.annotations.Nullable;
            class Test {
              static void concreteArrayStore(CompletableFuture<String> value) {
                var futures = new CompletableFuture<?>[1];
                futures[0] = value;
              }

              static void nullableLocalStore() {
                CompletableFuture<?> future = CompletableFuture.runAsync(() -> {});
              }

              static void nullableArrayStore() {
                var futures = new CompletableFuture<?>[1];
                futures[0] = CompletableFuture.runAsync(() -> {});
              }

              static void nullableExplicitArrayStore() {
                CompletableFuture<?>[] futures = new CompletableFuture<?>[1];
                futures[0] = CompletableFuture.runAsync(() -> {});
              }

              static void nullableTypeArgumentRejectedFromNonNullBoundedWildcardArray(
                  CompletableFuture<? extends String>[] futures,
                  CompletableFuture<@Nullable String> value) {
                // BUG: Diagnostic contains: incompatible nullability in type argument for T of CompletableFuture -> upper bound of wildcard: source has @Nullable String where target requires String
                futures[0] = value;
              }
            }
            """)
        .doTest();
  }

  /**
   * An array type in the qualifier of a method reference is never dereferenced, and the array a
   * constructor reference creates is never null, so a type-use annotation on the array type leaves
   * NullAway silent. NullAway used to crash on such a qualifier with RuntimeException "whoops,
   * better handle ANNOTATED_TYPE" (issue #1992).
   */
  @Test
  public void constructorReferenceOnAnnotatedArrayTypeIsNeitherDereferencedNorNullable() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.function.Function;
            import org.jspecify.annotations.Nullable;
            class Test {
              @SuppressWarnings("JSpecifyUnrecognizedAnnotationLocation")
              Function<Integer, String[]> arrayConstructor = String @Nullable []::new;
            }
            """)
        .doTest();
  }

  @Test
  public void constructorReferenceOnAnnotatedPrimitiveArrayTypeIsNeitherDereferencedNorNullable() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.function.IntFunction;
            import org.jspecify.annotations.Nullable;
            class Test {
              @SuppressWarnings("JSpecifyUnrecognizedAnnotationLocation")
              IntFunction<int[]> arrayConstructor = int @Nullable []::new;
            }
            """)
        .doTest();
  }

  @Test
  public void methodReferenceOnAnnotatedArrayTypeIsNotADereference() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.function.UnaryOperator;
            import org.jspecify.annotations.Nullable;
            class Test {
              @SuppressWarnings("JSpecifyUnrecognizedAnnotationLocation")
              UnaryOperator<String[]> arrayClone = String @Nullable []::clone;
            }
            """)
        .doTest();
  }

  /**
   * javac 17 through 25 places a leading type-use annotation, as in {@code @Nullable
   * String[]::new}, on the array type; javac 26 and later places it on the element type
   * (JDK-8369489), so the source no longer reaches the annotated-array path there.
   */
  @Test
  public void
      constructorReferenceWithLeadingAnnotationOnArrayTypeIsNeitherDereferencedNorNullable() {
    Assume.assumeTrue(Runtime.version().feature() < 26);
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.function.Function;
            import org.jspecify.annotations.Nullable;
            class Test {
              @SuppressWarnings("JSpecifyUnrecognizedAnnotationLocation")
              Function<Integer, String[]> arrayConstructor = @Nullable String[]::new;
            }
            """)
        .doTest();
  }

  @Test
  public void arrayReadTakesElementNullnessFromArrayExpression() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[][] nullableElements2d = {};
              static String[][] nonNullElements2d = {};
              static String[] nonNullElements = {};
              static String[] nonNullElements() {
                return nonNullElements;
              }
              static class Box<T extends @Nullable Object> {
                T[][] elements2d;
                Box(T[][] elements2d) {
                  this.elements2d = elements2d;
                }
              }
              void dereferenceNullableElementOfNestedFieldOfParameterizedReceiver(
                  Box<@Nullable String> box) {
                // BUG: Diagnostic contains: dereferenced expression 'box.elements2d[0][1]' is @Nullable
                box.elements2d[0][1].length();
              }
              void dereferenceNonNullElementOfNestedFieldOfParameterizedReceiver(Box<String> box) {
                box.elements2d[0][1].length();
              }
              void dereferenceNullableElementOfCast(Object o) {
                // BUG: Diagnostic contains: dereferenced expression '((@Nullable String[]) o)[0]' is @Nullable
                ((@Nullable String[]) o)[0].length();
              }
              void dereferenceNullableElementOfParenthesizedCast(Object o) {
                // BUG: Diagnostic contains: dereferenced expression '(((@Nullable String[]) o))[0]' is @Nullable
                (((@Nullable String[]) o))[0].length();
              }
              void dereferenceLocalReadFromNullableElementOfCast(Object o) {
                String s = ((@Nullable String[]) o)[0];
                // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                s.length();
              }
              <T> void dereferenceNullableTypeVariableElementOfCast(Object o) {
                // BUG: Diagnostic contains: dereferenced expression '((@Nullable T[]) o)[0]' is @Nullable
                ((@Nullable T[]) o)[0].hashCode();
              }
              <T> void dereferenceLocalReadFromNullableTypeVariableElementOfCast(Object o) {
                T t = ((@Nullable T[]) o)[0];
                // BUG: Diagnostic contains: dereferenced expression 't' is @Nullable
                t.hashCode();
              }
              <T> void dereferenceTypeVariableElementOfCast(Object o) {
                ((T[]) o)[0].hashCode();
              }
              void dereferenceLoopVariableOverNullableElementsOfCast(Object o) {
                for (String s : (@Nullable String[]) o) {
                  // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                  s.length();
                }
              }
              void dereferenceLoopVariableOverNonNullElementsOfCast(Object o) {
                for (String s : (String[]) o) {
                  s.length();
                }
              }
              void dereferenceNonNullElementOfCast(Object o) {
                ((String[]) o)[0].length();
              }
              void dereferenceLocalReadFromNonNullElementOfCast(Object o) {
                String s = ((String[]) o)[0];
                s.length();
              }
              void unboxLoopVariableOverNullableElementsOfCast(Object o) {
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int i : (@Nullable Integer[]) o) {}
              }
              void unboxLoopVariableOverNonNullElementsOfCast(Object o) {
                for (int i : (Integer[]) o) {}
              }
              void dereferenceNullableElementOfNestedArray() {
                // BUG: Diagnostic contains: dereferenced expression 'nullableElements2d[0][1]' is @Nullable
                nullableElements2d[0][1].length();
              }
              void dereferenceNonNullElementOfNestedArray() {
                nonNullElements2d[0][1].length();
              }
              void dereferenceNullableElementOfNestedLocalArray() {
                @Nullable String[][] local = new @Nullable String[1][1];
                // BUG: Diagnostic contains: dereferenced expression 'local[0][1]' is @Nullable
                local[0][1].length();
              }
              void dereferenceNullableElementOfParenthesizedNestedLocalArray() {
                @Nullable String[][] local = new @Nullable String[1][1];
                // BUG: Diagnostic contains: dereferenced expression '((local)[0])[1]' is @Nullable
                ((local)[0])[1].length();
              }
              void dereferenceLocalReadFromNullableElementOf3dLocalArray() {
                @Nullable String[][][] local = new @Nullable String[1][1][1];
                String s = local[0][0][0];
                // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                s.length();
              }
              void dereferenceNullableElementOfNestedLambdaParameterArray() {
                java.util.function.Function<@Nullable String[][], Integer> f =
                    (@Nullable String[][] lambdaParam) ->
                        // BUG: Diagnostic contains: dereferenced expression 'lambdaParam[0][1]' is @Nullable
                        lambdaParam[0][1].length();
              }
              void dereferenceNullableElementOfNestedParameterArray(@Nullable String[][] param) {
                // BUG: Diagnostic contains: dereferenced expression 'param[0][1]' is @Nullable
                param[0][1].length();
              }
              void dereferenceNonNullElementOfNestedParameterArray(String[][] param) {
                param[0][1].length();
              }
              void dereferenceNullableElementOfNestedVarLocalArray() {
                var local = new @Nullable String[1][1];
                // BUG: Diagnostic contains: dereferenced expression 'local[0][1]' is @Nullable
                local[0][1].length();
              }
              void dereferenceNonNullElementOfNestedVarLocalArray() {
                var local = new String[1][1];
                local[0][1].length();
              }
              void dereferenceNullableElementOfPatternVariableArray(Object o) {
                // BUG: Diagnostic contains: A nullness annotation on a type in a pattern has no meaning under JSpecify
                if (o instanceof @Nullable String[] arr) {
                  // BUG: Diagnostic contains: dereferenced expression 'arr[0]' is @Nullable
                  arr[0].length();
                }
              }
              void dereferenceNullableElementOfNestedPatternVariableArray(Object o) {
                // BUG: Diagnostic contains: A nullness annotation on a type in a pattern has no meaning under JSpecify
                if (o instanceof @Nullable String[][] arr) {
                  // BUG: Diagnostic contains: dereferenced expression 'arr[0][1]' is @Nullable
                  arr[0][1].length();
                }
              }
              void unboxLoopVariableOverNullableElementsOfPatternVariableArray(Object o) {
                // BUG: Diagnostic contains: A nullness annotation on a type in a pattern has no meaning under JSpecify
                if (o instanceof @Nullable Integer[] arr) {
                  // BUG: Diagnostic contains: unboxing of a @Nullable value
                  for (int i : arr) {}
                }
              }
              void dereferenceNonNullElementOfPatternVariableArray(Object o) {
                if (o instanceof String[] arr) {
                  arr[0].length();
                }
              }
              void dereferenceNullableElementOfVarLocalArrayFromCast(Object o) {
                var a = (@Nullable String[]) o;
                // BUG: Diagnostic contains: dereferenced expression 'a[0]' is @Nullable
                a[0].length();
              }
              void dereferenceNullableElementOfVarLocalArray() {
                var a = new @Nullable String[1];
                // BUG: Diagnostic contains: dereferenced expression 'a[0]' is @Nullable
                a[0].length();
              }
              void unboxLoopVariableOverNullableElementsOfVarLocalArray(Object o) {
                var a = (@Nullable Integer[]) o;
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int i : a) {}
              }
              void dereferenceNonNullElementOfVarLocalArrayFromCast(Object o) {
                var a = (String[]) o;
                a[0].length();
              }
              void dereferenceNonNullElementOfFieldArray() {
                nonNullElements[0].length();
              }
              void dereferenceNonNullElementOfMethodResultArray() {
                nonNullElements()[0].length();
              }
              void dereferenceNonNullElementOfVarLocalArray() {
                var a = new String[1];
                a[0].length();
              }
              void dereferenceNonNullElementOfNestedImplicitLambdaParameterArray() {
                java.util.function.Function<String[][], Integer> f =
                    implicitParam -> implicitParam[0][1].length();
              }
              void dereferenceNonNullElementOfNestedLocalArray() {
                String[][] local = new String[1][1];
                local[0][1].length();
              }
              void dereferenceLocalReadFromParenthesizedNullableLocal() {
                @Nullable String[] a = new @Nullable String[1];
                String s = (a)[0];
                // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                s.length();
              }
              void dereferenceLocalReadFromParenthesizedDeclarationNullableVarargs(
                  @javax.annotation.Nullable String... args) {
                String s = (args)[0];
                // BUG: Diagnostic contains: dereferenced expression 's' is @Nullable
                s.length();
              }
              void dereferenceElementOfParenthesizedDeclarationNullableVarargs(
                  @javax.annotation.Nullable String... args) {
                // BUG: Diagnostic contains: dereferenced expression '(args)[0]' is @Nullable
                (args)[0].length();
              }
              void dereferenceLocalReadFromParenthesizedNonNullLocal() {
                String[] a = new String[1];
                String s = (a)[0];
                s.length();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void arrayAccessTakesTypeFromArrayExpression() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.List;
            import java.util.function.Consumer;
            import org.jspecify.annotations.Nullable;
            class Test {
              static @Nullable String[][] nullableElements2d = {};
              static String[][] nonNullElements2d = {};
              static class Box<T extends @Nullable Object> {
                T[][] elements2d;
                Box(T[][] elements2d) {
                  this.elements2d = elements2d;
                }
              }
              void writeNullIntoNullableElementOfNestedFieldArray() {
                nullableElements2d[0][1] = null;
              }
              void writeNullIntoNonNullElementOfNestedFieldArray() {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                nonNullElements2d[0][1] = null;
              }
              void writeNullIntoNullableElementOfNestedParameterArray(@Nullable String[][] param) {
                param[0][1] = null;
              }
              void writeNullIntoNonNullElementOfNestedParameterArray(String[][] param) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                param[0][1] = null;
              }
              void writeNullIntoNullableElementOfNestedFieldOfParameterizedReceiver(
                  Box<@Nullable String> box) {
                box.elements2d[0][1] = null;
              }
              void writeNullIntoNonNullElementOfNestedFieldOfParameterizedReceiver(Box<String> box) {
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                box.elements2d[0][1] = null;
              }
              void writeNullIntoNullableElementOfNestedLocalArray() {
                @Nullable String[][] local = new @Nullable String[1][1];
                local[0][1] = null;
              }
              void writeNullIntoNonNullElementOfNestedLocalArray() {
                String[][] local = new String[1][1];
                // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                local[0][1] = null;
              }
              void writeNullIntoNullableElementOfParenthesizedNestedLocalArray() {
                @Nullable String[][] local = new @Nullable String[1][1];
                ((local)[0])[1] = null;
              }
              void writeNullIntoNullableElementOfNestedLambdaParameterArray() {
                Consumer<@Nullable String[][]> c =
                    (@Nullable String[][] lambdaParam) -> lambdaParam[0][1] = null;
              }
              void writeNullIntoNonNullElementOfNestedLambdaParameterArray() {
                Consumer<String[][]> c =
                    (String[][] lambdaParam) ->
                        // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                        lambdaParam[0][1] = null;
              }
              void writeNullIntoNullableElementOfVarLoopVariableOverNestedLocalArray() {
                @Nullable String[][][] local = new @Nullable String[1][1][1];
                for (var a : local[0]) {
                  a[0] = null;
                }
              }
              void writeNullIntoNonNullElementOfVarLoopVariableOverNestedLocalArray() {
                String[][][] local = new String[1][1][1];
                for (var a : local[0]) {
                  // BUG: Diagnostic contains: Writing @Nullable expression into array with @NonNull contents
                  a[0] = null;
                }
              }
              void assignNullableTypeArgumentElementOfLocalArray() {
                List<@Nullable String>[] local = new List[1];
                // BUG: Diagnostic contains: incompatible nullability in type argument for E of List: source has @Nullable String where target requires String
                List<String> l = local[0];
              }
              void assignMatchingTypeArgumentElementOfLocalArray() {
                List<@Nullable String>[] local = new List[1];
                List<@Nullable String> l = local[0];
              }
              void dereferenceNullableTypeArgumentOfLocalArrayElement() {
                List<@Nullable String>[] local = new List[1];
                // BUG: Diagnostic contains: dereferenced expression 'local[0].get(0)' is @Nullable
                local[0].get(0).length();
              }
              void dereferenceNonNullTypeArgumentOfLocalArrayElement() {
                List<String>[] local = new List[1];
                local[0].get(0).length();
              }
            }
            """)
        .doTest();
  }

  private CompilationTestHelper makeHelper() {
    return makeTestHelperWithArgs(
        JSpecifyJavacConfig.withJSpecifyModeArgs(
            Arrays.asList("-XepOpt:NullAway:AnnotatedPackages=com.uber")));
  }
}
