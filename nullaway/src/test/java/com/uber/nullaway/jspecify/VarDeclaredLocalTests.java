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
import java.util.Arrays;
import org.junit.Test;

public class VarDeclaredLocalTests extends NullAwayTestsBase {

  @Test
  public void wildcardCompletableFutureHandleWithVar() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.concurrent.CompletableFuture;
            class Test {
              private static CompletableFuture<?> supply() {
                return CompletableFuture.completedFuture("x");
              }

              static void crash() {
                var future = supply();
                var ready = future.handle((result, error) -> "x");
              }
            }
            """)
        .doTest();
  }

  @Test
  public void wildcardCompletableFutureHandleWithVarChecksCallbackNullability() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.concurrent.CompletableFuture;
            class Test {
              private static CompletableFuture<?> supply() {
                return CompletableFuture.completedFuture("x");
              }

              static void test() {
                var future = supply();
                var ready = future.handle((result, error) -> {
                  // BUG: Diagnostic contains: dereferenced expression 'error' is @Nullable
                  error.toString();
                  return "x";
                });
              }
            }
            """)
        .doTest();
  }

  @Test
  public void genericInferenceForVarLocal() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              static <U extends @Nullable Object> Foo<U> make(U u) {
                throw new RuntimeException();
              }
              void test() {
                var foo1 = make(null);
                // BUG: Diagnostic contains: dereferenced expression 'foo1.get()' is @Nullable
                foo1.get().hashCode();
                var foo2 = make(new Object());
                foo2.get().hashCode();
                var foo3 = make(null);
                // BUG: Diagnostic contains: dereferenced expression 'foo3.get()' is @Nullable
                foo3.get().hashCode();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void varLocalDoesNotProvideTargetTypeForGenericMethodInference() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Box<T extends @Nullable Object> {
                T get();
              }
              static <U extends @Nullable Object> Box<U> box(U u) {
                throw new RuntimeException();
              }
              void test() {
                var inferredFromInitializer = box(null);
                // BUG: Diagnostic contains: dereferenced expression 'inferredFromInitializer.get()' is @Nullable
                inferredFromInitializer.get().hashCode();
                // BUG: Diagnostic contains: inference failure
                Box<String> explicitNonNullTarget = box(null);
                Box<@Nullable String> explicitNullableTarget = box(null);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void varLocalReassigned() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              static <U extends @Nullable Object> Foo<U> make(U u) {
                throw new RuntimeException();
              }
              static <U extends @Nullable Object> Foo<Foo<U>> makeNested(Foo<U> f) {
                throw new RuntimeException();
              }
              void testPositive() {
                var foo = make(new Object());
                // BUG: Diagnostic contains: inference failure
                foo = make(null);
              }
              void testPositive2(Foo<@Nullable Object> f1, Foo<Object> f2) {
                var foo = makeNested(f1);
                // BUG: Diagnostic contains: inference failure
                foo = makeNested(f2);
              }
              void testNegative() {
                var foo = make(null);
                // no warning here since NullAway infers the type argument to be @Nullable Object
                // based on the constraint from the assignment context, and it's legal to pass
                // new Object() as a parameter
                foo = make(new Object());
              }
            }
            """)
        .doTest();
  }

  @Test
  public void conditionalVarInitializerReassignmentUsesDeclaredTypeDuringDataflow() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Box<T extends @Nullable Object> {
                T get();
              }
              static <T> T id(T t) {
                return t;
              }
              static <T extends @Nullable Object> Box<T> box(T value) {
                throw new RuntimeException();
              }
              static <T> T supplied(java.util.function.Supplier<T> supplier) {
                return supplier.get();
              }
              boolean flag = true;
              // The field's type must not become a target for the local initializer.
              Box<@Nullable String> fieldInitializer = switch (0) {
                default -> {
                  String s = "value";
                  s.length();
                  Box<String> nonNull = box(s);
                  var x = flag ? nonNull : nonNull;
                  x = id(nonNull);
                  x.get().length();
                  yield box(null);
                }
              };
              void acceptsSameType(boolean b, String s) {
                // From #2090
                s.length(); // Trigger dataflow before visiting the var declaration.
                var x = b ? s : s;
                x = id(s);
              }
              void acceptsSameTypeWithNestedConditional(boolean b, boolean c, String s) {
                s.length();
                var x = b ? s : (c ? s : s);
                x = id(s);
              }
              void acceptsSameTypeInLambda(boolean b, String s) {
                Runnable action = () -> {
                  s.length();
                  var x = b ? s : s;
                  x = id(s);
                };
                action.run();
              }
              void usesVarInGenericLambdaReturn(boolean b, String s) {
                String result = supplied(() -> {
                  var x = b ? s : s;
                  return id(x);
                });
                result.length();
              }
              void capturesFlowRefinedVarInNestedGenericLambda(@Nullable String s) {
                String result = supplied(() -> {
                  if (s == null) {
                    return "";
                  }
                  // Inferring x from its captured use must retain this outer null check.
                  var x = box(s);
                  return supplied(() -> x.get());
                });
                result.length();
              }
              void acceptsSameTypeInInitializer(boolean b, String s) {
                class Local {
                  {
                    s.length();
                    var x = b ? s : s;
                    x = id(s);
                  }
                }
                new Local();
              }
              void rejectsIncompatibleTypeArgument(
                  boolean b, String s, Box<String> nonNull, Box<@Nullable String> nullable) {
                s.length();
                var x = b ? nonNull : nonNull;
                // BUG: Diagnostic contains: incompatible types: Box<@Nullable String> cannot be converted to Box<String>
                x = id(nullable);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void varInTryWithResources() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.*;
            import java.util.stream.*;
            @NullMarked
            class Test {
              void test(Iterator<@Nullable Object> iterator) {
                // just testing that we don't crash here
                try (var stream = StreamSupport.stream(
                  Spliterators.spliteratorUnknownSize(iterator, Spliterator.ORDERED), false)) {
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void sameNameVarInLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              static <U extends @Nullable Object> Foo<U> make(U u) {
                throw new RuntimeException();
              }
              void test() {
                for (var foo1 = make(null); foo1 == null; ) {
                  // BUG: Diagnostic contains: dereferenced expression 'foo1.get()' is @Nullable
                  foo1.get().hashCode();
                }
                for (var foo1 = make(new Object()); foo1 == null; ) {
                  foo1.get().hashCode();
                }
                for (var foo1 = make(null); foo1 == null; ) {
                  // BUG: Diagnostic contains: dereferenced expression 'foo1.get()' is @Nullable
                  foo1.get().hashCode();
                }
              }
            }""")
        .doTest();
  }

  @Test
  public void varGenericInferenceFromDataflowInLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              static <U extends @Nullable Object> Foo<U> make(U u) {
                throw new RuntimeException();
              }
              void test() {
                String s = "hello";
                while (true) {
                  var foo = make(s);
                  // BUG: Diagnostic contains: dereferenced expression 'foo.get()' is @Nullable
                  foo.get().hashCode();
                  s = null;
                }
              }
            }""")
        .doTest();
  }

  @Test
  public void genericInferenceForVarLocalWithDuplicateNameInAnonymousClass() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              interface Runner {
                void run();
              }
              static <U extends @Nullable Object> Foo<U> make(U u) {
                throw new RuntimeException();
              }
              void test() {
                var foo = make(new Object());
                new Runner() {
                  @Override
                  public void run() {
                    var foo = make(null);
                    // BUG: Diagnostic contains: dereferenced expression 'foo.get()' is @Nullable
                    foo.get().hashCode();
                  }
                };
                foo.get().hashCode();
              }
            }
            """)
        .doTest();
  }

  @Test
  public void enhancedForLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.*;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              void test(List<Foo<@Nullable String>> l) {
                for (var foo : l) {
                  var x = foo.get();
                  // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                  x.hashCode();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void rawIterableElementIsNonNull() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            @NullMarked
            class Test {
              @SuppressWarnings("rawtypes")
              void raw(List list) {
                for (Object x : list) {
                  x.hashCode();
                }
              }
              void nullableElements(List<@Nullable Object> list) {
                for (Object x : list) {
                  // BUG: Diagnostic contains: dereferenced expression 'x' is @Nullable
                  x.hashCode();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void explicitlyTypedEnhancedForLoop() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            @NullMarked
            class Test {
              void test(
                  List<@Nullable String> nullableList,
                  List<String> nonNullList,
                  List<? extends @Nullable String> nullableWildcardList) {
                for (String value : nullableList) {
                  // BUG: Diagnostic contains: dereferenced expression 'value' is @Nullable
                  value.hashCode();
                }
                for (String value : nonNullList) {
                  value.hashCode();
                }
                for (String value : nullableWildcardList) {
                  // BUG: Diagnostic contains: dereferenced expression 'value' is @Nullable
                  value.hashCode();
                }
              }
              <T extends @Nullable Object> void testNullableTypeVariableUpperBound(
                  List<T> nullableTypeVariableList,
                  List<? extends T> nullableWildcardTypeVariableList) {
                for (T value : nullableTypeVariableList) {
                  // BUG: Diagnostic contains: dereferenced expression 'value' is @Nullable
                  value.hashCode();
                }
                for (T value : nullableWildcardTypeVariableList) {
                  // BUG: Diagnostic contains: dereferenced expression 'value' is @Nullable
                  value.hashCode();
                }
              }
              interface Sink<E extends @Nullable Object> {
                void accept(E e);
              }
              <T extends @Nullable Object> void typeVariableElementPassedAsTypeVariable(
                  List<T> list, List<? extends T> wildcardList, Sink<T> sink) {
                for (T value : list) {
                  sink.accept(value);
                }
                for (T value : wildcardList) {
                  sink.accept(value);
                }
                for (var value : list) {
                  sink.accept(value);
                }
              }
              static class Box<E extends @Nullable Object> {
                Box(E e) {}
                static <E extends @Nullable Object> Box<E> of(E e) {
                  return new Box<>(e);
                }
              }
              <T extends @Nullable Object> void typeVariableElementInfersTypeVariableTypeArgument(
                  List<T> list) {
                for (T value : list) {
                  Box<T> constructed = new Box<>(value);
                  Box<T> fromFactory = Box.of(value);
                }
              }
              abstract static class Seq<T extends @Nullable Object> implements Iterable<T> {
                abstract Seq<T> prepend(T t);
                Seq<T> reverse(Seq<T> empty) {
                  Seq<T> result = empty;
                  for (T value : this) {
                    result = result.prepend(value);
                  }
                  return result;
                }
              }
              <T extends @Nullable Object> void typeVariableElementStoredInTypeVariableArray(
                  List<T> list, T[] array) {
                for (T value : list) {
                  array[0] = value;
                }
              }
              <T extends @Nullable Object> void nullableTypeVariableElementPassedAsTypeVariable(
                  List<@Nullable T> list, Sink<T> sink) {
                for (T value : list) {
                  // BUG: Diagnostic contains: passing @Nullable parameter 'value'
                  sink.accept(value);
                }
              }
              <T> void testNonNullTypeVariableUpperBound(
                  List<T> nonNullTypeVariableList,
                  List<? extends T> nonNullWildcardTypeVariableList) {
                for (T value : nonNullTypeVariableList) {
                  value.hashCode();
                }
                for (T value : nonNullWildcardTypeVariableList) {
                  value.hashCode();
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void unboxingEnhancedForLoopOverNullableIterableElements() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.List;
            @NullMarked
            class Test {
              <T extends @Nullable Integer> void test(
                  Iterable<@Nullable Integer> nullableIterable,
                  List<@Nullable Integer> nullableList,
                  List<? extends @Nullable Integer> nullableWildcardList,
                  List<T> nullableTypeVariableList) {
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int x : nullableIterable) {}
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int x : nullableList) {}
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int x : nullableWildcardList) {}
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int x : nullableTypeVariableList) {}
              }
            }
            """)
        .doTest();
  }

  /**
   * With {@code HandleWildcardGenerics} off, as without {@code JSpecifyExperimental}, an
   * enhanced-for element of type {@code T} is non-null, as in 0.14.0: dereferencing or unboxing it,
   * whether through the loop variable or in the loop header, or passing, returning, or storing it
   * where {@code Object} is expected, is not reported.
   */
  @Test
  public void typeVariableEnhancedForLoopWithoutJSpecifyExperimental() {
    makeTestHelperWithArgs(
            Arrays.asList(
                JSpecifyJavacConfig.JSPECIFY_MODE_FLAG,
                JSpecifyJavacConfig.ADD_TYPE_ANNOTATIONS_FLAG,
                "-XepOpt:NullAway:AnnotatedPackages=com.uber",
                "-XepOpt:NullAway:HandleWildcardGenerics=false"))
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Sink<E extends @Nullable Object> {
                void accept(E e);
              }
              static class Box<E extends @Nullable Object> {
                Box(E e) {}
                static <E extends @Nullable Object> Box<E> of(E e) {
                  return new Box<>(e);
                }
              }
              <T extends @Nullable Object> void dereference(List<T> list) {
                for (T value : list) {
                  value.hashCode();
                }
              }
              <T extends @Nullable Object> void passAsTypeVariable(List<T> list, Sink<T> sink) {
                for (T value : list) {
                  sink.accept(value);
                }
              }
              <T extends @Nullable Object> void inferTypeVariableTypeArgument(List<T> list) {
                for (T value : list) {
                  Box<T> constructed = new Box<>(value);
                  Box<T> fromFactory = Box.of(value);
                }
              }
              <T extends @Nullable Object> void storeInTypeVariableArray(List<T> list, T[] array) {
                for (T value : list) {
                  array[0] = value;
                }
              }
              static void consumeObject(Object value) {}
              <T extends @Nullable Object> void passAsObject(List<T> list) {
                for (T value : list) {
                  consumeObject(value);
                }
              }
              <T extends @Nullable Object> Object returnAsObject(List<T> list) {
                for (T value : list) {
                  return value;
                }
                return new Object();
              }
              <T extends @Nullable Object> void storeInObjectArray(List<T> list, Object[] array) {
                for (T value : list) {
                  array[0] = value;
                }
              }
              <T extends @Nullable Integer> int unboxLoopVariable(List<T> list) {
                int sum = 0;
                for (T value : list) {
                  sum += value;
                }
                return sum;
              }
              <T extends @Nullable Object> void passNullableElement(
                  List<@Nullable T> list, Sink<T> sink) {
                for (T value : list) {
                  // BUG: Diagnostic contains: passing @Nullable parameter 'value'
                  sink.accept(value);
                }
              }
              <T extends @Nullable Integer> void unboxInLoopHeader(List<T> list) {
                for (int x : list) {}
              }
              <T extends @Nullable Integer> void unboxNullableElementInLoopHeader(
                  List<@Nullable T> list) {
                // BUG: Diagnostic contains: unboxing of a @Nullable value
                for (int x : list) {}
              }
            }
            """)
        .doTest();
  }

  @Test
  public void unboxingEnhancedForLoopOverNonNullIterableElements() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import java.util.List;
            @NullMarked
            class Test {
              <T extends Integer> void test(
                  Iterable<Integer> nonNullIterable,
                  List<Integer> nonNullList,
                  List<? extends Integer> nonNullWildcardList,
                  List<T> nonNullTypeVariableList) {
                for (int x : nonNullIterable) {}
                for (int x : nonNullList) {}
                for (int x : nonNullWildcardList) {}
                for (int x : nonNullTypeVariableList) {}
              }
            }
            """)
        .doTest();
  }

  @Test
  public void enhancedForLoopMapEntryPreservesValueTypeNullness() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            import java.util.LinkedHashMap;
            import java.util.concurrent.CompletableFuture;
            @NullMarked
            class Test {
              static <K, V> void put(
                  LinkedHashMap<K, @Nullable V> map, K key, @Nullable V value) {
                map.put(key, value);
              }
              static <K, V> void setValue(
                  LinkedHashMap<K, @Nullable V> map, @Nullable V value) {
                for (var entry : map.entrySet()) {
                  entry.setValue(value);
                }
              }
              static <K, V> void setNestedValue(
                  LinkedHashMap<K, CompletableFuture<@Nullable V>> map) {
                for (var entry : map.entrySet()) {
                  entry.getValue().obtrudeValue(null);
                }
              }
              static <K, V> void rejectNullableValue(
                  LinkedHashMap<K, V> map, @Nullable V value) {
                for (var entry : map.entrySet()) {
                  // BUG: Diagnostic contains: passing @Nullable parameter 'value' where @NonNull is required
                  entry.setValue(value);
                }
              }
              static <K, V> void rejectNestedNullableValue(
                  LinkedHashMap<K, CompletableFuture<V>> map) {
                for (var entry : map.entrySet()) {
                  // BUG: Diagnostic contains: passing @Nullable parameter 'null' where @NonNull is required
                  entry.getValue().obtrudeValue(null);
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void enhancedForLoopOverArrayPreservesElementTypeNullness() {
    makeHelper()
        .addSourceLines(
            "Test.java",
            """
            package com.uber;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface Foo<T extends @Nullable Object> {
                T get();
              }
              void test(Foo<@Nullable String>[] nullableArray, Foo<String>[] nonNullArray) {
                for (var foo : nullableArray) {
                  // BUG: Diagnostic contains: dereferenced expression 'foo.get()' is @Nullable
                  foo.get().hashCode();
                }
                for (var foo : nonNullArray) {
                  foo.get().hashCode();
                }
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
