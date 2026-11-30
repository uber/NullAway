package com.uber.nullaway.jspecify.mismatchmessage;

import static com.google.common.truth.Truth.assertWithMessage;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.assertThrows;

import com.google.errorprone.BaseErrorProneJavaCompiler;
import com.google.errorprone.scanner.ScannerSupplier;
import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import com.sun.tools.javac.api.JavacTool;
import com.uber.nullaway.NullAway;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.io.IOException;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import org.jspecify.annotations.Nullable;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Applying a fix that a generic nullability mismatch message offers yields code that compiles and
 * that NullAway accepts where the fix claims it does. A {@code declare <name> as <type>} line is
 * applied by writing {@code <type>} in place of the declared type of {@code <name>} and of the
 * nullable annotations among its modifiers, and the Error Prone edit as {@code -XepPatchChecks}
 * applies it. A fix of the source, as a line or as the edit, has to leave no generic mismatch, and
 * no override whose type arguments differ in nullness, on any line that names the rewritten
 * variable: its declaration, its initializer, every assignment to it, and the reported read. A fix
 * of the target, the variable declared on the reported line, has to leave none on that line; a
 * later read of the variable may still reject it, which is what {@code possible} says.
 */
public class FixRoundTripTests {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  /** The first words of every generic nullability mismatch message. */
  private static final String MISMATCH = "incompatible nullability in ";

  /** The end of the first line of a report of an override whose type arguments differ. */
  private static final String OVERRIDE_MISMATCH = "which has mismatched type parameter nullability";

  private static final Pattern FIX_LINE = Pattern.compile("declare (\\w+) as (.+)$");

  @Test
  public void sourceEditWhoseInitializerRejectsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void test() {
          List<?> l = make();
          take(l);
        }
        """);
  }

  @Test
  public void sourceEditWhoseInitializerHasANullableTypeArgument() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        void test() {
          List<?> l = new ArrayList<@Nullable String>();
          take(l);
        }
        """);
  }

  @Test
  public void sourceEditWhoseReassignmentRejectsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void test(List<String> init) {
          List<?> l = init;
          take(l);
          l = make();
        }
        """);
  }

  @Test
  public void targetEditOfALocalThatIsReturned() {
    assertRoundTrip(
        """
        Map<? extends Object, String> test(Map<? extends String, @Nullable String> m) {
          Map<? extends Object, String> declared = m;
          return declared;
        }
        """);
  }

  @Test
  public void sourceFixWithACustomNullableAnnotation() {
    assertKnownFailure(
        "fixed by W1-B (F70); enable after merge",
        """
        static void take(Map<? extends Object, @CanBeNull String> map) {}
        void test() {
          Map<?, @CanBeNull String> m = new HashMap<String, @CanBeNull String>();
          take(m);
        }
        """,
        CAN_BE_NULL);
  }

  @Test
  public void targetFixWithACustomNullableAnnotation() {
    assertKnownFailure(
        "fixed by W1-B (F70); enable after merge",
        """
        void test(Map<String, @CanBeNull String> m) {
          Map<String, String> d = m;
          d.hashCode();
        }
        """,
        CAN_BE_NULL);
  }

  @Test
  public void localClassInAnInstanceMethod() {
    assertKnownFailure(
        "fixed by W1-B (F71); enable after merge",
        """
        void test() {
          class Local<T extends @Nullable Object> {}
          Local<?> l = new Local<String>();
          Local<? extends Object> t = l;
          t.hashCode();
        }
        """);
  }

  @Test
  public void localClassInAConstructor() {
    assertKnownFailure(
        "fixed by W1-B (F71); enable after merge",
        """
        Test() {
          class Local<T extends @Nullable Object> {}
          Local<?> l = new Local<String>();
          Local<? extends Object> t = l;
          t.hashCode();
        }
        """);
  }

  @Test
  public void localClassInAnInitializer() {
    assertKnownFailure(
        "fixed by W1-B (F71); enable after merge",
        """
        {
          class Local<T extends @Nullable Object> {}
          Local<?> l = new Local<String>();
          Local<? extends Object> t = l;
          t.hashCode();
        }
        """);
  }

  @Test
  public void innerClassWithANullableModifier() {
    assertRoundTrip(
        """
        class Inner<T extends @Nullable Object> {}
        void test(Inner<@Nullable String> src) {
          @Nullable Test.Inner<String> x = src;
          if (x != null) {
            x.hashCode();
          }
        }
        """);
  }

  @Test
  public void innerClassSourceWithANullableModifier() {
    assertKnownFailure(
        "fixed by W1-B (F74); enable after merge",
        """
        class Inner<T extends @Nullable Object> {}
        static void take(@Nullable Inner<? extends Object> i) {}
        void test() {
          @Nullable Test.Inner<?> x = new Inner<String>();
          take(x);
        }
        """);
  }

  @Test
  public void innerClassArrayWithANullableModifier() {
    assertRoundTrip(
        """
        class Inner<T extends @Nullable Object> {}
        void test(Inner<@Nullable String>[] src) {
          @Nullable Test.Inner<String>[] x = src;
          x.hashCode();
        }
        """);
  }

  @Test
  public void sourceEditWhoseInitializerAcceptsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        void test() {
          List<?> l = new ArrayList<String>();
          take(l);
        }
        """);
  }

  @Test
  public void localClassInAStaticMethod() {
    assertRoundTrip(
        """
        static void test() {
          class Local<T extends @Nullable Object> {}
          Local<?> l = new Local<String>();
          Local<? extends Object> t = l;
          t.hashCode();
        }
        """);
  }

  @Test
  public void conditionalWithABranchThatRejectsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void test(boolean flag) {
          List<?> l = flag ? new ArrayList<String>() : make();
          take(l);
        }
        """);
  }

  @Test
  public void nestedConditionalWithABranchThatRejectsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void test(boolean flag, boolean other) {
          List<?> l = (flag ? new ArrayList<String>() : (other ? new ArrayList<Integer>() : make()));
          take(l);
        }
        """);
  }

  @Test
  public void conditionalWhoseBranchesAcceptTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        void test(boolean flag) {
          List<?> l = flag ? new ArrayList<String>() : new ArrayList<Integer>();
          take(l);
        }
        """);
  }

  @Test
  public void lambdaInitializer() {
    assertRoundTrip(
        """
        interface Source<T extends @Nullable Object> {
          T get();
        }
        static void take(Source<? extends Object> s) {}
        void test() {
          Source<?> s = () -> null;
          take(s);
        }
        """);
  }

  @Test
  public void resourceVariableWhoseInitializerRejectsTheRewrite() {
    assertRoundTrip(
        """
        static class Res<T extends @Nullable Object> implements AutoCloseable {
          @Override
          public void close() {}
        }
        static void take(Res<? extends Object> resource) {}
        static Res<?> open() {
          throw new RuntimeException();
        }
        void test() {
          try (Res<?> r = open()) {
            take(r);
          }
        }
        """);
  }

  @Test
  public void resourceVariableWhoseInitializerAcceptsTheRewrite() {
    assertRoundTrip(
        """
        static class Res<T extends @Nullable Object> implements AutoCloseable {
          @Override
          public void close() {}
        }
        static void take(Res<? extends Object> resource) {}
        void test() {
          try (Res<?> r = new Res<String>()) {
            take(r);
          }
        }
        """);
  }

  @Test
  public void loopVariable() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        void test(List<List<?>> lists) {
          for (List<?> l : lists) {
            take(l);
          }
        }
        """);
  }

  @Test
  public void loopVariableReassignedToAValueThatRejectsTheRewrite() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        static List<?> make() {
          throw new RuntimeException();
        }
        void test(List<List<?>> lists) {
          for (List<?> l : lists) {
            l = make();
            take(l);
          }
        }
        """);
  }

  @Test
  public void rawInitializer() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        @SuppressWarnings("rawtypes")
        void test(List raw) {
          List<?> l = raw;
          take(l);
        }
        """);
  }

  @Test
  public void sourceFixWithANullableAnnotationThatHasAValue() {
    assertRoundTrip(
        """
        static void take(Map<? extends Object, @Nullable String> m) {}
        void test() {
          Map<?, @p.Nullable("x") String> m = new HashMap<String, @p.Nullable("x") String>();
          take(m);
        }
        """,
        NULLABLE_WITH_A_VALUE);
  }

  @Test
  public void targetFixCopyingANullableAnnotationThatHasAValue() {
    assertRoundTrip(
        """
        void test(Map<String, @p.Nullable("x") String> m) {
          Map<String, String> d = m;
          d.hashCode();
        }
        """,
        NULLABLE_WITH_A_VALUE);
  }

  @Test
  public void sourceFixOfAParameter() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        void test(List<?> l) {
          take(l);
        }
        """);
  }

  @Test
  public void sourceFixOfAnExplicitlyTypedLambdaParameter() {
    assertRoundTrip(
        """
        interface Sink<T extends @Nullable Object> {
          void accept(T t);
        }
        static void take(Collection<? extends Object> c) {}
        Sink<List<?>> sink = (List<?> l) -> take(l);
        """);
  }

  @Test
  public void sourceFixOfAField() {
    assertRoundTrip(
        """
        static void take(Collection<? extends Object> c) {}
        List<?> field = new ArrayList<String>();
        void test() {
          take(field);
        }
        """);
  }

  /**
   * A type-use nullable annotation named {@code Nullable} with a required element, {@code
   * p.Nullable}, and the flag that names it.
   */
  private static final Extra NULLABLE_WITH_A_VALUE =
      new Extra(
          Map.of(
              "p/Nullable.java",
              """
              package p;
              import java.lang.annotation.ElementType;
              import java.lang.annotation.Target;
              @Target(ElementType.TYPE_USE)
              public @interface Nullable {
                String value();
              }
              """),
          "",
          List.of("-XepOpt:NullAway:CustomNullableAnnotations=p.Nullable"),
          Set.of("Nullable"));

  /** A custom type-use nullable annotation, {@code p.CanBeNull}, and the flag that names it. */
  private static final Extra CAN_BE_NULL =
      new Extra(
          Map.of(
              "p/CanBeNull.java",
              """
              package p;
              import java.lang.annotation.ElementType;
              import java.lang.annotation.Target;
              @Target(ElementType.TYPE_USE)
              public @interface CanBeNull {}
              """),
          "import p.CanBeNull;\n",
          List.of("-XepOpt:NullAway:CustomNullableAnnotations=p.CanBeNull"),
          Set.of("Nullable", "CanBeNull"));

  private static final Extra NONE = new Extra(Map.of(), "", List.of(), Set.of("Nullable"));

  /**
   * What a program needs beyond {@code class Test}: other source files by path, imports added to
   * {@code Test.java}, javac arguments, and the simple names of the nullable annotations a {@code
   * declare} line replaces among the modifiers.
   */
  private record Extra(
      Map<String, String> files,
      String imports,
      List<String> args,
      Set<String> nullableAnnotationNames) {}

  private void assertRoundTrip(String members) {
    assertRoundTrip(members, NONE);
  }

  /**
   * Expects {@link #assertRoundTrip} to fail on {@code members}, and fails once it passes, so the
   * mark is removed when the fix lands.
   */
  private void assertKnownFailure(String reason, String members, Extra... extra) {
    assertThrows(
        "the fixes now round-trip; remove the mark: " + reason,
        AssertionError.class,
        () -> assertRoundTrip(members, extra.length == 0 ? NONE : extra[0]));
  }

  /**
   * Compiles {@code members} as the body of {@code @NullMarked class Test}, expects at least one
   * generic nullability mismatch, and applies each fix of each such diagnostic in a copy of the
   * program: the Error Prone edits through {@code -XepPatchChecks}, and every {@code declare <name>
   * as <type>} line by rewriting the declaration of {@code <name>}.
   */
  private void assertRoundTrip(String members, Extra extra) {
    String test = extra.imports() + MismatchMessageTestBase.nullMarkedClass(members);
    List<Diagnostic<? extends JavaFileObject>> original =
        compile(write("original", test, extra), extra, false);
    assertWithMessage("javac errors in the program\n%s", test).that(errors(original)).isEmpty();
    List<Diagnostic<? extends JavaFileObject>> mismatches = mismatches(original);
    assertWithMessage("generic nullability mismatches of the program\n%s", test)
        .that(mismatches)
        .isNotEmpty();
    for (Diagnostic<? extends JavaFileObject> mismatch : mismatches) {
      String message = mismatch.getMessage(Locale.ROOT);
      for (String line : message.lines().toList()) {
        Matcher fix = FIX_LINE.matcher(line.trim());
        if (fix.find()) {
          String name = fix.group(1);
          Declaration declaration = declaration(test, name);
          String rewritten = declaration.withType(fix.group(2), extra.nullableAnnotationNames());
          List<Diagnostic<? extends JavaFileObject>> after =
              compile(write("text", rewritten, extra), extra, false);
          assertWithMessage(
                  "javac errors after applying `%s` of the diagnostic\n%s\nto get\n%s",
                  line.trim(), message, rewritten)
              .that(errors(after))
              .isEmpty();
          if (declaration.line() == mismatch.getLineNumber()) {
            assertWithMessage(
                    "generic mismatches on line %s, which the diagnostic reported, after applying"
                        + " `%s` of the diagnostic\n%s\nto get\n%s",
                    mismatch.getLineNumber(), line.trim(), message, rewritten)
                .that(
                    genericErrors(after).stream()
                        .filter(d -> d.getLineNumber() == mismatch.getLineNumber())
                        .map(d -> d.getMessage(Locale.ROOT))
                        .toList())
                .isEmpty();
          } else {
            assertWithMessage(
                    "generic mismatches on a line naming %s after applying `%s` of the"
                        + " diagnostic\n%s\nto get\n%s",
                    name, line.trim(), message, rewritten)
                .that(mismatchesNaming(after, rewritten, List.of(name)))
                .isEmpty();
          }
        }
      }
    }
    Path patched = write("patched", test, extra);
    compile(patched, extra, true);
    String edited = read(patched.resolve("Test.java"));
    if (edited.equals(test)) {
      return;
    }
    List<String> names =
        mismatches.stream()
            .flatMap(d -> d.getMessage(Locale.ROOT).lines())
            .map(line -> FIX_LINE.matcher(line.trim()))
            .filter(Matcher::find)
            .map(fix -> fix.group(1))
            .distinct()
            .toList();
    List<Diagnostic<? extends JavaFileObject>> after = compile(patched, extra, false);
    assertWithMessage("javac errors after applying the Error Prone edits to get\n%s", edited)
        .that(errors(after))
        .isEmpty();
    assertWithMessage(
            "generic mismatches on a line naming %s after applying the Error Prone edits to get\n%s",
            names, edited)
        .that(mismatchesNaming(after, edited, names))
        .isEmpty();
  }

  /**
   * Returns the generic mismatches among {@code diagnostics} on a line of {@code source} that names
   * one of {@code names}, each with its line number.
   */
  private static List<String> mismatchesNaming(
      List<Diagnostic<? extends JavaFileObject>> diagnostics, String source, List<String> names) {
    List<String> lines = source.lines().toList();
    return genericErrors(diagnostics).stream()
        .filter(
            d ->
                names.stream()
                    .anyMatch(
                        name ->
                            Pattern.compile("\\b" + name + "\\b")
                                .matcher(lines.get((int) d.getLineNumber() - 1))
                                .find()))
        .map(d -> "line " + d.getLineNumber() + ": " + d.getMessage(Locale.ROOT))
        .toList();
  }

  /** Writes {@code test} as {@code Test.java} and the files of {@code extra} into a new folder. */
  private Path write(String name, String test, Extra extra) {
    try {
      Path folder = temporaryFolder.newFolder().toPath().resolve(name);
      Files.createDirectories(folder);
      Files.writeString(folder.resolve("Test.java"), test, UTF_8);
      for (Map.Entry<String, String> file : extra.files().entrySet()) {
        Path path = folder.resolve(file.getKey());
        Files.createDirectories(path.getParent());
        Files.writeString(path, file.getValue(), UTF_8);
      }
      return folder;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String read(Path path) {
    try {
      return Files.readString(path, UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Compiles every Java file under {@code folder} with NullAway in JSpecify mode over
   * {@code @NullMarked} code, and with {@code patch}, applies the first fix of each NullAway
   * diagnostic to the files in place.
   */
  private List<Diagnostic<? extends JavaFileObject>> compile(
      Path folder, Extra extra, boolean patch) {
    List<String> args = new ArrayList<>();
    args.addAll(List.of("-d", folder.resolve("classes").toString(), "-proc:none"));
    args.add("-XepOpt:NullAway:OnlyNullMarked=true");
    args.addAll(extra.args());
    if (patch) {
      args.addAll(List.of("-XepPatchChecks:NullAway", "-XepPatchLocation:IN_PLACE"));
    }
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    BaseErrorProneJavaCompiler compiler =
        new BaseErrorProneJavaCompiler(ScannerSupplier.fromBugCheckerClasses(NullAway.class));
    try (StandardJavaFileManager fileManager =
            compiler.getStandardFileManager(diagnostics, Locale.ROOT, UTF_8);
        Stream<Path> files = Files.walk(folder)) {
      List<Path> sources = files.filter(path -> path.toString().endsWith(".java")).toList();
      compiler
          .getTask(
              new StringWriter(),
              fileManager,
              diagnostics,
              JSpecifyJavacConfig.withJSpecifyModeArgs(args),
              null,
              fileManager.getJavaFileObjectsFromPaths(sources))
          .call();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return diagnostics.getDiagnostics().stream()
        .filter(d -> d.getSource() != null && d.getSource().getName().endsWith("Test.java"))
        .collect(Collectors.toList());
  }

  private static List<Diagnostic<? extends JavaFileObject>> mismatches(
      List<Diagnostic<? extends JavaFileObject>> diagnostics) {
    return diagnostics.stream()
        .filter(d -> d.getMessage(Locale.ROOT).contains("[NullAway] " + MISMATCH))
        .toList();
  }

  /**
   * Returns the generic mismatches among {@code diagnostics} and the reports of a parameter or a
   * return type whose type arguments differ in nullness from those of the method it overrides, the
   * error a rewritten parameter type can move to.
   */
  private static List<Diagnostic<? extends JavaFileObject>> genericErrors(
      List<Diagnostic<? extends JavaFileObject>> diagnostics) {
    return diagnostics.stream()
        .filter(
            d ->
                d.getMessage(Locale.ROOT).contains("[NullAway] " + MISMATCH)
                    || d.getMessage(Locale.ROOT).contains(OVERRIDE_MISMATCH))
        .toList();
  }

  private static List<String> errors(List<Diagnostic<? extends JavaFileObject>> diagnostics) {
    return diagnostics.stream()
        .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
        .map(d -> "line " + d.getLineNumber() + ": " + d.getMessage(Locale.ROOT))
        .toList();
  }

  /**
   * The declaration of a variable in {@code source}: its line, 1-based, and the positions of its
   * type tree and of the nullable annotations among its modifiers.
   */
  private record Declaration(
      String source, long line, int typeStart, int typeEnd, Map<String, int[]> annotations) {

    /**
     * Returns {@link #source} with {@code type} written in place of the declared type and of the
     * annotations whose simple name is in {@code nullableNames}, as a reader applies {@code declare
     * <name> as <type>}.
     */
    String withType(String type, Set<String> nullableNames) {
      StringBuilder rewritten = new StringBuilder(source);
      rewritten.replace(typeStart, typeEnd, type);
      List<int[]> removed =
          annotations.entrySet().stream()
              .filter(annotation -> nullableNames.contains(annotation.getKey()))
              .map(Map.Entry::getValue)
              .sorted((a, b) -> Integer.compare(b[0], a[0]))
              .toList();
      for (int[] span : removed) {
        int end = span[1];
        while (end < rewritten.length() && rewritten.charAt(end) == ' ') {
          end++;
        }
        rewritten.delete(span[0], end);
      }
      return rewritten.toString();
    }
  }

  /** Returns the one declaration of a variable named {@code name} in {@code source}. */
  @SuppressWarnings("removal") // the replacements are missing from the JDKs the tests run on
  private static Declaration declaration(String source, String name) {
    JavaFileObject file =
        new javax.tools.SimpleJavaFileObject(
            java.net.URI.create("string:///Test.java"), JavaFileObject.Kind.SOURCE) {
          @Override
          public String getCharContent(boolean ignoreEncodingErrors) {
            return source;
          }
        };
    JavacTask task = JavacTool.create().getTask(null, null, null, List.of(), null, List.of(file));
    try {
      CompilationUnitTree unit = task.parse().iterator().next();
      SourcePositions positions = Trees.instance(task).getSourcePositions();
      VariableTree[] found = {null};
      new TreeScanner<@Nullable Void, @Nullable Void>() {
        @Override
        public @Nullable Void visitVariable(VariableTree variable, @Nullable Void unused) {
          if (variable.getName().contentEquals(name)) {
            assertWithMessage("declarations of %s in\n%s", name, source).that(found[0]).isNull();
            found[0] = variable;
          }
          return super.visitVariable(variable, null);
        }
      }.scan(unit, null);
      VariableTree variable = found[0];
      assertWithMessage("declaration of %s in\n%s", name, source).that(variable).isNotNull();
      Tree typeTree = variable.getType();
      Map<String, int[]> annotations = new java.util.HashMap<>();
      for (AnnotationTree annotation : variable.getModifiers().getAnnotations()) {
        Tree annotationType = annotation.getAnnotationType();
        String simpleName =
            annotationType instanceof MemberSelectTree select
                ? select.getIdentifier().toString()
                : ((IdentifierTree) annotationType).getName().toString();
        annotations.put(
            simpleName,
            new int[] {
              (int) positions.getStartPosition(unit, annotation),
              (int) positions.getEndPosition(unit, annotation)
            });
      }
      int typeStart = (int) positions.getStartPosition(unit, typeTree);
      return new Declaration(
          source,
          unit.getLineMap().getLineNumber(positions.getStartPosition(unit, variable)),
          typeStart,
          (int) positions.getEndPosition(unit, typeTree),
          annotations);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
