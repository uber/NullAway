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
 * A {@code possible fix:} line comes with an Error Prone fix that rewrites the type the named
 * declaration writes, where that declaration is a local variable of the compilation unit being
 * analyzed, other than a pattern or resource variable, writes its type out before the name, and
 * declares no other variable, and the run does not suggest suppressions.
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
              static List<?> make() {
                throw new RuntimeException();
              }
              void assignment() {
                List<String> l = get();
              }
              Collection<Object> argument() {
                List<?> list = make();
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
              static List<?> make() {
                throw new RuntimeException();
              }
              void assignment() {
                @SuppressWarnings("NullAway")
                List<String> l = get();
              }
              @SuppressWarnings("NullAway")
              Collection<Object> argument() {
                List<?> list = make();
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
                List<?> l = make();
                take(l);
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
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
                List<? extends Object> l = make();
                take(l);
              }
            }
            """)
        .doTest();
  }

  @Test
  public void theTargetTypeFixImportsTheNullableAnnotationItAdds() throws IOException {
    makeHelper()
        .addInputLines(
            "Lib.java",
            """
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Lib {
              static List<@Nullable String> get() {
                throw new RuntimeException();
              }
            }
            """)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              void test() {
                List<String> l = Lib.get();
                l.hashCode();
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              void test() {
                List<@Nullable String> l = Lib.get();
                l.hashCode();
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
              static @Nullable List<?> list() {
                throw new RuntimeException();
              }
              static @Nullable Map<?, @Nullable String> map() {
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
              static @Nullable List<?> list() {
                throw new RuntimeException();
              }
              static @Nullable Map<?, @Nullable String> map() {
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
  public void theTargetTypeFixWritesAnImplicitBoundAndAnInnerClassAsJava() throws IOException {
    makeHelper()
        .addInputLines(
            "Outer.java",
            """
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Outer<T extends @Nullable Object> {
              class Inner {}
            }
            """)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            @NullMarked
            class Test {
              static List<?> list() {
                throw new RuntimeException();
              }
              static Outer<@org.jspecify.annotations.Nullable String>.Inner inner() {
                throw new RuntimeException();
              }
              void implicitBound(List<?> list) {
                Collection<? extends Object> c = list;
                c.hashCode();
              }
              void innerClass() {
                Outer<String>.Inner d = inner();
                d.hashCode();
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.Collection;
            import java.util.List;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static List<?> list() {
                throw new RuntimeException();
              }
              static Outer<@org.jspecify.annotations.Nullable String>.Inner inner() {
                throw new RuntimeException();
              }
              void implicitBound(List<?> list) {
                Collection<? extends @Nullable Object> c = list;
                c.hashCode();
              }
              void innerClass() {
                Outer<@Nullable String>.Inner d = inner();
                d.hashCode();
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
            "Lib.java",
            """
            import java.util.List;
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Lib {
              static List<Map.@Nullable Entry<String, String>> entries() {
                throw new RuntimeException();
              }
              static java.util.List<java.util.@Nullable List<String>> lists() {
                throw new RuntimeException();
              }
            }
            """)
        .expectUnchanged()
        .addInputLines(
            "Test.java",
            """
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class List<T> {}
              void test() {
                java.util.List<Map.Entry<String, String>> nested = Lib.entries();
                java.util.List<java.util.List<String>> clashing = Lib.lists();
              }
            }
            """)
        .addOutputLines(
            "Test.java",
            """
            import java.util.Map;
            import org.jspecify.annotations.NullMarked;
            import org.jspecify.annotations.Nullable;
            @NullMarked
            class Test {
              static class List<T> {}
              void test() {
                java.util.List<Map.@Nullable Entry<String, String>> nested = Lib.entries();
                java.util.List<java.util.@Nullable List<String>> clashing = Lib.lists();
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
                List<?> first = new ArrayList<>(), second = new ArrayList<>();
                take(first);
                take(second);
              }
              void loop() {
                for (List<?> first = new ArrayList<>(), second = first; ; ) {
                  take(first);
                }
              }
              void oldStyleCase(int k) {
                switch (k) {
                  case 1:
                    List<?> first = new ArrayList<>(), second = new ArrayList<>();
                    take(first);
                    break;
                  default:
                }
              }
              void besideSeveral() {
                List<?> first = new ArrayList<>(), second = new ArrayList<>();
                List<?> alone = first;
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
                List<?> first = new ArrayList<>(), second = new ArrayList<>();
                take(first);
                take(second);
              }
              void loop() {
                for (List<?> first = new ArrayList<>(), second = first; ; ) {
                  take(first);
                }
              }
              void oldStyleCase(int k) {
                switch (k) {
                  case 1:
                    List<?> first = new ArrayList<>(), second = new ArrayList<>();
                    take(first);
                    break;
                  default:
                }
              }
              void besideSeveral() {
                List<?> first = new ArrayList<>(), second = new ArrayList<>();
                List<? extends Object> alone = first;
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
              static List<?>[] many() {
                throw new RuntimeException();
              }
              static List<?> one() {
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
