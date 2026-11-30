package com.uber.nullaway.jspecify.mismatchmessage;

import com.google.common.collect.ImmutableList;
import com.google.errorprone.BugCheckerRefactoringTestHelper;
import com.uber.nullaway.NullAway;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * A {@code possible fix:} line that rewrites the source comes with an Error Prone fix that rewrites
 * the type the named declaration writes, where that declaration is a local variable of the
 * compilation unit being analyzed, other than a pattern, resource, or enhanced {@code for}
 * variable, writes its type out before the name, declares no other variable, and gets only values
 * the check accepts against the rewritten type, and the run does not suggest suppressions. A fix of
 * the target type gets no edit.
 */
public class FixTests {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  private BugCheckerRefactoringTestHelper makeHelper(String... extraArgs) {
    List<String> args = new ArrayList<>();
    args.add("-d");
    args.add(temporaryFolder.getRoot().getAbsolutePath());
    args.add("-XepOpt:NullAway:OnlyNullMarked=true");
    args.addAll(List.of(extraArgs));
    return BugCheckerRefactoringTestHelper.newInstance(NullAway.class, getClass())
        .setArgs(ImmutableList.copyOf(JSpecifyJavacConfig.withJSpecifyModeArgs(args)));
  }

  @Test
  public void withSuggestSuppressionsTheEditIsTheSuppression() throws IOException {
    makeHelper("-XepOpt:NullAway:SuggestSuppressions=true")
        .addInputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static List<@Nullable String> get() {
                throw new RuntimeException();
              }
              void assignment() {
                List<String> l = get();
              }
              Collection<Object> argument() {
                List<?> list = new ArrayList<String>();
                List<Object> result = new ArrayList<>();
                result.addAll(list);
                return result;
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static List<@Nullable String> get() {
                throw new RuntimeException();
              }
              void assignment() {
                @SuppressWarnings("NullAway")
                List<String> l = get();
              }
              @SuppressWarnings("NullAway")
              Collection<Object> argument() {
                List<?> list = new ArrayList<String>();
                List<Object> result = new ArrayList<>();
                result.addAll(list);
                return result;
              }
            }
            """)
        .doTest();
  }

  @Test
  public void theEditRewritesOnlyALocalVariable() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.HashMap;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface I {
                void overridden(List<?> l);
              }
              static void take(Collection<? extends Object> c) {}
              static void takeMap(Map<? extends Object, String> m) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              interface Resource<T extends @Nullable Object> extends AutoCloseable {
                @Override
                void close();
              }
              static void takeResource(Resource<? extends Object> r) {}
              static Resource<?> open() {
                throw new RuntimeException();
              }
              public Map<?, String> field = new HashMap<>();
              public void parameter(List<?> l) {
                take(l);
              }
              static class Impl implements I {
                @Override
                public void overridden(List<?> l) {
                  take(l);
                }
              }
              void fieldRead() {
                takeMap(field);
              }
              void pattern(Object o) {
                if (o instanceof List<?> l) {
                  take(l);
                }
              }
              void resource() {
                try (Resource<?> r = open()) {
                  takeResource(r);
                }
              }
              void local() {
                List<?> l = new ArrayList<String>();
                take(l);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.HashMap;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              interface I {
                void overridden(List<?> l);
              }
              static void take(Collection<? extends Object> c) {}
              static void takeMap(Map<? extends Object, String> m) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              interface Resource<T extends @Nullable Object> extends AutoCloseable {
                @Override
                void close();
              }
              static void takeResource(Resource<? extends Object> r) {}
              static Resource<?> open() {
                throw new RuntimeException();
              }
              public Map<?, String> field = new HashMap<>();
              public void parameter(List<?> l) {
                take(l);
              }
              static class Impl implements I {
                @Override
                public void overridden(List<?> l) {
                  take(l);
                }
              }
              void fieldRead() {
                takeMap(field);
              }
              void pattern(Object o) {
                if (o instanceof List<?> l) {
                  take(l);
                }
              }
              void resource() {
                try (Resource<?> r = open()) {
                  takeResource(r);
                }
              }
              void local() {
                List<? extends Object> l = new ArrayList<String>();
                take(l);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void theSourceFixEditIsAttachedOnlyWhereEveryValueAssignedToTheLocalAcceptsIt()
      throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static void takeSupplier(Supplier<? extends Object> s) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              static String name() {
                return "a";
              }
              void initializerRejects() {
                List<?> l = make();
                take(l);
              }
              void initializerAccepts() {
                List<?> l = new ArrayList<String>();
                take(l);
              }
              void reassignmentRejects() {
                List<?> l = new ArrayList<String>();
                take(l);
                l = make();
              }
              void reassignmentAccepts() {
                List<?> l = new ArrayList<String>();
                take(l);
                l = new ArrayList<Integer>();
              }
              void nullInitializer() {
                List<?> l = null;
                l = new ArrayList<String>();
                take(l);
              }
              void inferredCallBeforeTheReport() {
                List<?> l = List.of("a");
                take(l);
              }
              void inferredCallAfterTheReport() {
                List<?> l = new ArrayList<String>();
                take(l);
                l = List.of("a");
              }
              void conditional(boolean b, List<String> x, List<String> y) {
                List<?> l = b ? x : y;
                take(l);
              }
              void conditionalWithABranchThatRejects(boolean b, List<String> x) {
                List<?> l = (b ? x : (b ? x : make()));
                take(l);
              }
              void lambda() {
                Supplier<?> s = () -> "a";
                takeSupplier(s);
              }
              void methodReference() {
                Supplier<?> s = Test::name;
                takeSupplier(s);
              }
              void loopVariable(List<List<String>> lists) {
                for (List<?> l : lists) {
                  take(l);
                }
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import java.util.function.Supplier;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static void takeSupplier(Supplier<? extends Object> s) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              static String name() {
                return "a";
              }
              void initializerRejects() {
                List<?> l = make();
                take(l);
              }
              void initializerAccepts() {
                List<? extends Object> l = new ArrayList<String>();
                take(l);
              }
              void reassignmentRejects() {
                List<?> l = new ArrayList<String>();
                take(l);
                l = make();
              }
              void reassignmentAccepts() {
                List<? extends Object> l = new ArrayList<String>();
                take(l);
                l = new ArrayList<Integer>();
              }
              void nullInitializer() {
                List<? extends Object> l = null;
                l = new ArrayList<String>();
                take(l);
              }
              void inferredCallBeforeTheReport() {
                List<? extends Object> l = List.of("a");
                take(l);
              }
              void inferredCallAfterTheReport() {
                List<?> l = new ArrayList<String>();
                take(l);
                l = List.of("a");
              }
              void conditional(boolean b, List<String> x, List<String> y) {
                List<? extends Object> l = b ? x : y;
                take(l);
              }
              void conditionalWithABranchThatRejects(boolean b, List<String> x) {
                List<?> l = (b ? x : (b ? x : make()));
                take(l);
              }
              void lambda() {
                Supplier<?> s = () -> "a";
                takeSupplier(s);
              }
              void methodReference() {
                Supplier<?> s = Test::name;
                takeSupplier(s);
              }
              void loopVariable(List<List<String>> lists) {
                for (List<?> l : lists) {
                  take(l);
                }
              }
            }
            """)
        .doTest();
  }

  @Test
  public void theTargetTypeFixCarriesNoEdit() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static List<@Nullable String> get() {
                throw new RuntimeException();
              }
              Map<? extends Object, String> targetReadByAReturn(Map<? extends String, @Nullable String> m) {
                Map<? extends Object, String> declared = m;
                return declared;
              }
              void targetNotReadAsASource() {
                List<String> l = get();
                l.hashCode();
              }
              void sourceFix() {
                List<?> l = new ArrayList<String>();
                take(l);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static List<@Nullable String> get() {
                throw new RuntimeException();
              }
              Map<? extends Object, String> targetReadByAReturn(Map<? extends String, @Nullable String> m) {
                Map<? extends Object, String> declared = m;
                return declared;
              }
              void targetNotReadAsASource() {
                List<String> l = get();
                l.hashCode();
              }
              void sourceFix() {
                List<? extends Object> l = new ArrayList<String>();
                take(l);
              }
            }
            """)
        .doTest();
  }

  // javac attaches a type-use annotation among the modifiers to the leftmost type the type tree
  // names, which for an inner class is its enclosing type, such as Test in @Nullable Test.Inner<?>.
  @Test
  public void theSourceFixKeepsEveryNullableAnnotationTheDeclarationWrites() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              class Inner<T extends @Nullable Object> {}
              static class Outer<T extends @Nullable Object> {
                class Inner<U extends @Nullable Object> {}
              }
              static void take(Collection<? extends Object> c) {}
              static void takeMap(Map<? extends Object, @Nullable String> m) {}
              static void takeInner(Test.Inner<? extends Object> i) {}
              static void takeNullableInner(Test.@Nullable Inner<? extends Object> i) {}
              static void takeInners(Test.Inner<? extends Object>[] i) {}
              static void takeOuterInner(Outer<@Nullable String>.Inner<? extends Object> i) {}
              static void takeArray(@Nullable List<? extends Object> @Nullable [] a) {}
              static @Nullable List<String> list() {
                throw new RuntimeException();
              }
              static @Nullable Map<String, @Nullable String> map() {
                throw new RuntimeException();
              }
              void modifier() {
                @Nullable List<?> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void typeTree() {
                java.util.@Nullable List<?> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void modifierAndTypeArgument() {
                @Nullable Map<?, @Nullable String> m = map();
                if (m != null) {
                  takeMap(m);
                }
              }
              void modifierAfterAnotherAnnotation() {
                @SuppressWarnings("unchecked") @Nullable List<?> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void modifierOnAnInnerClass(Inner<String> init) {
                @Nullable Test.Inner<?> x = init;
                takeInner(x);
              }
              void modifierAndInnerClassAnnotation(Inner<String> init) {
                @Nullable Test.@Nullable Inner<?> x = init;
                takeNullableInner(x);
              }
              void modifierOnAnArrayOfAnInnerClass(Inner<String>[] init) {
                @Nullable Test.Inner<?>[] x = init;
                takeInners(x);
              }
              void modifierAndEnclosingTypeArgument(Outer<@Nullable String>.Inner<String> init) {
                @Nullable Outer<@Nullable String>.Inner<?> x = init;
                takeOuterInner(x);
              }
              void modifierAndAnnotatedDimension(List<String> @Nullable [] init) {
                @Nullable List<?> @Nullable [] x = init;
                takeArray(x);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              class Inner<T extends @Nullable Object> {}
              static class Outer<T extends @Nullable Object> {
                class Inner<U extends @Nullable Object> {}
              }
              static void take(Collection<? extends Object> c) {}
              static void takeMap(Map<? extends Object, @Nullable String> m) {}
              static void takeInner(Test.Inner<? extends Object> i) {}
              static void takeNullableInner(Test.@Nullable Inner<? extends Object> i) {}
              static void takeInners(Test.Inner<? extends Object>[] i) {}
              static void takeOuterInner(Outer<@Nullable String>.Inner<? extends Object> i) {}
              static void takeArray(@Nullable List<? extends Object> @Nullable [] a) {}
              static @Nullable List<String> list() {
                throw new RuntimeException();
              }
              static @Nullable Map<String, @Nullable String> map() {
                throw new RuntimeException();
              }
              void modifier() {
                @Nullable List<? extends Object> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void typeTree() {
                @Nullable List<? extends Object> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void modifierAndTypeArgument() {
                @Nullable Map<? extends Object, @Nullable String> m = map();
                if (m != null) {
                  takeMap(m);
                }
              }
              void modifierAfterAnotherAnnotation() {
                @SuppressWarnings("unchecked") @Nullable List<? extends Object> l = list();
                if (l != null) {
                  take(l);
                }
              }
              void modifierOnAnInnerClass(Inner<String> init) {
                @Nullable Test.Inner<? extends Object> x = init;
                takeInner(x);
              }
              void modifierAndInnerClassAnnotation(Inner<String> init) {
                @Nullable Test.@Nullable Inner<? extends Object> x = init;
                takeNullableInner(x);
              }
              void modifierOnAnArrayOfAnInnerClass(Inner<String>[] init) {
                @Nullable Test.Inner<? extends Object>[] x = init;
                takeInners(x);
              }
              void modifierAndEnclosingTypeArgument(Outer<@Nullable String>.Inner<String> init) {
                @Nullable Outer<@Nullable String>.Inner<? extends Object> x = init;
                takeOuterInner(x);
              }
              void modifierAndAnnotatedDimension(List<String> @Nullable [] init) {
                @Nullable List<? extends Object> @Nullable [] x = init;
                takeArray(x);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void noEditForADeclarationInAnotherCompilationUnit() throws IOException {
    makeHelper()
        .addInputLines(
            "Lib.java",
            """
            import java.util.ArrayList;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Lib {
              static List<?> field = new ArrayList<>();
            }
            """)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            import java.util.Collection;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              void test() {
                take(Lib.field);
              }
            }
            """)
        .expectUnchanged()
        .doTest();
  }

  @Test
  public void noEditForADeclarationWithAnInferredType() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              static List<?> make() {
                throw new RuntimeException();
              }
              void test() {
                var l = make();
                take(l);
              }
            }
            """)
        .expectUnchanged()
        .doTest();
  }

  @Test
  public void theFixPutsTheAnnotationBeforeTheLastSegmentOfAQualifiedName() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.HashMap;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class List<T> {}
              static void takeEntries(Map<? extends Object, Map.@Nullable Entry<String, String>> m) {}
              static void takeLists(Map<? extends Object, java.util.@Nullable List<String>> m) {}
              void test() {
                Map<?, Map.@Nullable Entry<String, String>> nested = new HashMap<String, Map.@Nullable Entry<String, String>>();
                takeEntries(nested);
                Map<?, java.util.@Nullable List<String>> clashing = new HashMap<String, java.util.@Nullable List<String>>();
                takeLists(clashing);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.HashMap;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class List<T> {}
              static void takeEntries(Map<? extends Object, Map.@Nullable Entry<String, String>> m) {}
              static void takeLists(Map<? extends Object, java.util.@Nullable List<String>> m) {}
              void test() {
                Map<? extends Object, Map.@Nullable Entry<String, String>> nested = new HashMap<String, Map.@Nullable Entry<String, String>>();
                takeEntries(nested);
                Map<? extends Object, java.util.@Nullable List<String>> clashing = new HashMap<String, java.util.@Nullable List<String>>();
                takeLists(clashing);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void noEditForADeclarationOfSeveralVariables() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              void several() {
                List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                take(first);
                take(second);
              }
              void loop() {
                for (List<?> first = new ArrayList<String>(), second = first; ; ) {
                  take(first);
                }
              }
              void oldStyleCase(int k) {
                switch (k) {
                  case 1:
                    List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                    take(first);
                    break;
                  default:
                }
              }
              void besideSeveral() {
                List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                List<?> alone = new ArrayList<String>();
                take(alone);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.ArrayList;
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(Collection<? extends Object> c) {}
              void several() {
                List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                take(first);
                take(second);
              }
              void loop() {
                for (List<?> first = new ArrayList<String>(), second = first; ; ) {
                  take(first);
                }
              }
              void oldStyleCase(int k) {
                switch (k) {
                  case 1:
                    List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                    take(first);
                    break;
                  default:
                }
              }
              void besideSeveral() {
                List<?> first = new ArrayList<String>(), second = new ArrayList<String>();
                List<? extends Object> alone = new ArrayList<String>();
                take(alone);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void noEditForADeclarationWithBracketsAfterTheName() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static void take(List<? extends Object>[] c) {}
              static void takeOne(Collection<? extends Object> c) {}
              static List<String>[] many() {
                throw new RuntimeException();
              }
              static List<String> one() {
                throw new RuntimeException();
              }
              void bracketsAfterTheName() {
                List<?> a[] = many();
                take(a);
              }
              void beforeADeclaratorWithBrackets() {
                List<?> a = one(), b[] = many();
                takeOne(a);
              }
              void afterADeclaratorWithBrackets() {
                List<?> a[] = many(), b = one();
                takeOne(b);
              }
              @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
              @interface Tainted {}
              void beforeADeclaratorWithAnnotatedBrackets() {
                List<?> a = one(), b @Tainted [] = many();
                takeOne(a);
              }
            }
            """)
        .expectUnchanged()
        .doTest();
  }

  @Test
  public void aLocalClassIsWrittenUnderItsSimpleName() throws IOException {
    makeHelper()
        .addInputLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              Test() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<?> l = new Local<String>();
                t = l;
              }
              {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<?> l = new Local<String>();
                t = l;
              }
              void instanceMethod() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<?> l = new Local<String>();
                t = l;
              }
              static void staticMethod() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<?> l = new Local<String>();
                t = l;
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              Test() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<? extends Object> l = new Local<String>();
                t = l;
              }
              {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<? extends Object> l = new Local<String>();
                t = l;
              }
              void instanceMethod() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<? extends Object> l = new Local<String>();
                t = l;
              }
              static void staticMethod() {
                class Local<T extends @Nullable Object> {}
                Local<? extends Object> t = new Local<String>();
                Local<? extends Object> l = new Local<String>();
                t = l;
              }
            }
            """)
        .doTest();
  }
}
