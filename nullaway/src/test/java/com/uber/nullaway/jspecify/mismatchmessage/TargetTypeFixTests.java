package com.uber.nullaway.jspecify.mismatchmessage;

import com.google.errorprone.CompilationTestHelper;
import com.uber.nullaway.generics.JSpecifyJavacConfig;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * A {@code possible fix:} line that names the variable a declaration declares offers the target
 * type with the nullness of the source. It appears where the diagnostic points at the declaration
 * that writes the target type, a variable declaration with an initializer, and not at a call, an
 * assignment, or a return, whose target type is written somewhere else. It is also withheld where
 * printing it would drop a type-use annotation. The fix carries no Error Prone edit, which {@link
 * FixTests} checks.
 */
public class TargetTypeFixTests extends MismatchMessageTestBase {

  private static final String MAP_VALUES_MESSAGE =
      """
      incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
          source: Map<? extends String, @Nullable String>
                                        ^^^^^^^^^^^^^^^^
          target: Map<? extends Object, String>
                                        ^^^^^^
      """;

  @Test
  public void theFixIsOfferedOnlyWhereTheDiagnosticPointsAtTheTargetTypeDeclaration() {
    assertMessages(
        Map.of(
            "DECLARATION",
            MAP_VALUES_MESSAGE
                + "    possible fix: declare declared as Map<? extends Object, @Nullable String>\n",
            "CALL",
            MAP_VALUES_MESSAGE,
            "ASSIGNMENT",
            MAP_VALUES_MESSAGE,
            "RETURN",
            MAP_VALUES_MESSAGE),
        """
        static void take(Map<? extends Object, String> m) {}
        void fixedTypeIsAccepted(Map<? extends String, @Nullable String> m) {
          Map<? extends Object, @Nullable String> fixed = m;
        }
        void declaration(Map<? extends String, @Nullable String> m) {
          // BUG: Diagnostic matches: DECLARATION
          Map<? extends Object, String> declared = m;
          declared.hashCode();
        }
        void call(Map<? extends String, @Nullable String> m) {
          // BUG: Diagnostic matches: CALL
          take(m);
        }
        void assignment(Map<? extends String, @Nullable String> m, Map<? extends Object, String> existing) {
          // BUG: Diagnostic matches: ASSIGNMENT
          existing = m;
          existing.hashCode();
        }
        Map<? extends Object, String> returned(Map<? extends String, @Nullable String> m) {
          // BUG: Diagnostic matches: RETURN
          return m;
        }
        """);
  }

  @Test
  public void
      aMismatchFixableOnEitherSideListsTheSourceFixOnlyWhereEveryValueOfTheSourceAcceptsIt() {
    assertMessages(
        Map.of(
            "BOTH",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fixes:
                  if list never holds null: declare list as List<? extends Object>
                  if it may: declare c as Collection<? extends @Nullable Object>
              Did you mean 'List<? extends Object> list = new ArrayList<String>();'?
            """,
            "BOTH_FOR_A_CONDITIONAL",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fixes:
                  if list never holds null: declare list as List<? extends Object>
                  if it may: declare c as Collection<? extends @Nullable Object>
              Did you mean 'List<? extends Object> list = flag ? new ArrayList<String>() : new ArrayList<Integer>();'?
            """,
            "BOTH_WITHOUT_EDIT",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fixes:
                  if list never holds null: declare list as List<? extends Object>
                  if it may: declare c as Collection<? extends @Nullable Object>
            """,
            "TARGET_ONLY",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fix: declare c as Collection<? extends @Nullable Object>
            """,
            "TARGET_ONLY_FOR_A_LAMBDA",
            """
            incompatible nullability in type argument for T of Source -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: Source<?>
                               ^
                target: Source<? extends Object>
                                         ^^^^^^
                note: the unbounded wildcard ? in Source<?> has the upper bound of type parameter T of Source, which is @Nullable Object (JLS 5.1.10)
                possible fix: declare s as Source<? extends @Nullable Object>
            """),
        """
        interface Source<T extends @Nullable Object> {
          T get();
        }
        static List<?> make() {
          throw new RuntimeException();
        }
        void initializerAccepts() {
          List<?> list = new ArrayList<String>();
          // BUG: Diagnostic matches: BOTH
          Collection<? extends Object> c = list;
          c.hashCode();
        }
        void eachBranchOfAConditionalAccepts(boolean flag) {
          List<?> list = flag ? new ArrayList<String>() : new ArrayList<Integer>();
          // BUG: Diagnostic matches: BOTH_FOR_A_CONDITIONAL
          Collection<? extends Object> c = list;
          c.hashCode();
        }
        @SuppressWarnings("rawtypes")
        void rawInitializer(List raw) {
          List<?> fromRaw = raw;
          // BUG: Diagnostic contains: Did you mean 'List<? extends Object> fromRaw = raw;'?
          Collection<? extends Object> c = fromRaw;
          c.hashCode();
        }
        void loopVariable(List<List<?>> lists) {
          for (List<?> list : lists) {
            // BUG: Diagnostic matches: BOTH_WITHOUT_EDIT
            Collection<? extends Object> c = list;
            c.hashCode();
          }
        }
        void initializerRejects() {
          List<?> list = make();
          // BUG: Diagnostic matches: TARGET_ONLY
          Collection<? extends Object> c = list;
          c.hashCode();
        }
        void aBranchOfAConditionalRejects(boolean flag) {
          List<?> list = flag ? new ArrayList<String>() : make();
          // BUG: Diagnostic matches: TARGET_ONLY
          Collection<? extends Object> c = list;
          c.hashCode();
        }
        void loopVariableReassignedToAValueThatRejects(List<List<?>> lists) {
          for (List<?> list : lists) {
            list = make();
            // BUG: Diagnostic matches: TARGET_ONLY
            Collection<? extends Object> c = list;
            c.hashCode();
          }
        }
        void lambdaInitializer() {
          Source<?> source = () -> "a";
          // BUG: Diagnostic matches: TARGET_ONLY_FOR_A_LAMBDA
          Source<? extends Object> s = source;
          s.hashCode();
        }
        """);
  }

  @Test
  public void theFixIsTheDeclaredTypeNotAnInstantiatedSupertype() {
    assertMessage(
        """
        incompatible nullability in type argument for E of List: source has @Nullable String where target requires String
            source: Sub<@Nullable String>
                        ^^^^^^^^^^^^^^^^
            target: List<String>
                         ^^^^^^
            possible fix: declare l as List<@Nullable String>
        """,
        """
        static class Sub<T extends @Nullable Object> extends ArrayList<T> {}
        void test(Sub<@Nullable String> s) {
          // BUG: Diagnostic matches: MESSAGE
          List<String> l = s;
          l.hashCode();
        }
        """);
  }

  @Test
  public void theFixReplacesTheNodeAtEveryKindOfStep() {
    assertMessages(
        Map.of(
            "WILDCARD_UPPER_BOUND",
            """
            incompatible nullability in type argument for E of Collection -> upper bound of wildcard: source has @Nullable Object where target requires Object
                source: List<?>
                             ^
                target: Collection<? extends Object>
                                             ^^^^^^
                note: the unbounded wildcard ? in List<?> has the upper bound of type parameter E of List, which is @Nullable Object (JLS 5.1.10)
                possible fixes:
                  if list never holds null: declare list as List<? extends Object>
                  if it may: declare c as Collection<? extends @Nullable Object>
            """,
            "ARRAY_ELEMENT",
            """
            incompatible nullability in component type -> type argument for E of List: source has @Nullable String where target requires String
                source: List<@Nullable String> []
                             ^^^^^^^^^^^^^^^^
                target: List<String> []
                             ^^^^^^
                possible fix: declare d as List<@Nullable String>[]
            """,
            "ENCLOSING_TYPE",
            """
            incompatible nullability in enclosing type -> type argument for T of Outer: source has @Nullable String where target requires String
                source: Outer<@Nullable String>.Inner
                              ^^^^^^^^^^^^^^^^
                target: Outer<String>.Inner
                              ^^^^^^
                possible fix: declare d as Outer<@Nullable String>.Inner
            """,
            "WILDCARD_LOWER_BOUND",
            """
            incompatible nullability in type argument for E of List -> lower bound of wildcard -> type argument for E of List: source has @Nullable String where target requires String
                source: List<capture of ? super List<@Nullable String>>
                                                     ^^^^^^^^^^^^^^^^
                target: List<? super List<String>>
                                          ^^^^^^
                possible fix: declare l as List<? super List<@Nullable String>>
            """),
        """
        static class Outer<T extends @Nullable Object> {
          class Inner {}
        }
        static List<? super List<@Nullable String>> lower() {
          throw new RuntimeException();
        }
        void wildcardLowerBound() {
          // BUG: Diagnostic matches: WILDCARD_LOWER_BOUND
          List<? super List<String>> l = lower();
          l.hashCode();
        }
        void wildcardUpperBound(List<?> list) {
          // BUG: Diagnostic matches: WILDCARD_UPPER_BOUND
          Collection<? extends Object> c = list;
          c.hashCode();
        }
        void arrayElement(List<@Nullable String>[] src) {
          // BUG: Diagnostic matches: ARRAY_ELEMENT
          List<String>[] d = src;
          d.hashCode();
        }
        void enclosingType(Outer<@Nullable String>.Inner src) {
          // BUG: Diagnostic matches: ENCLOSING_TYPE
          Outer<String>.Inner d = src;
          d.hashCode();
        }
        """);
  }

  // The printer drops @Tainted and the custom nullable @CanBeNull from the printed types, so the
  // keys
  // whose types carry one get no fix line.
  @Test
  public void theFixIsWithheldWhereItsPrintedFormWouldDropAnAnnotation() {
    CompilationTestHelper helper =
        makeTestHelperWithArgs(
            JSpecifyJavacConfig.withJSpecifyModeArgs(
                List.of(
                    "-XepOpt:NullAway:OnlyNullMarked=true",
                    "-XepOpt:NullAway:CustomNullableAnnotations=Test.CanBeNull,p.Nullable")));
    Map.of(
            "NULLABLE_WITH_A_VALUE",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<String, @Nullable String>
                                    ^^^^^^^^^^^^^^^^
                target: Map<String, String>
                                    ^^^^^^
            """,
            "TAINTED_REPLACED_NODE",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<String, @Nullable String>
                                    ^^^^^^^^^^^^^^^^
                target: Map<String, String>
                                    ^^^^^^
            """,
            "TAINTED_ROOT",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<String, @Nullable String>
                                    ^^^^^^^^^^^^^^^^
                target: Map<String, String>
                                    ^^^^^^
            """,
            "ANNOTATED_WILDCARD",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<? extends String, @Nullable String>
                                              ^^^^^^^^^^^^^^^^
                target: Map<? extends String, String>
                                              ^^^^^^
            """)
        .forEach((key, expected) -> helper.expectErrorMessage(key, messageIs(expected)));
    Map.of(
            "PLAIN",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<String, @Nullable String>
                                    ^^^^^^^^^^^^^^^^
                target: Map<String, String>
                                    ^^^^^^
                possible fix: declare plain as Map<String, @Nullable String>
            """,
            "TAINTED",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<String, @Nullable String>
                                    ^^^^^^^^^^^^^^^^
                target: Map<String, String>
                                    ^^^^^^
            """,
            "TAINTED_BOUND",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<? extends String, @Nullable String>
                                              ^^^^^^^^^^^^^^^^
                target: Map<? extends String, String>
                                              ^^^^^^
            """,
            "TYPE_VARIABLE",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<T, @Nullable String>
                               ^^^^^^^^^^^^^^^^
                target: Map<T, String>
                               ^^^^^^
                possible fix: declare d as Map<T, @Nullable String>
            """,
            "TAINTED_TYPE_VARIABLE",
            """
            incompatible nullability in type argument for V of Map: source has @Nullable String where target requires String
                source: Map<T, @Nullable String>
                               ^^^^^^^^^^^^^^^^
                target: Map<T, String>
                               ^^^^^^
            """,
            "TAINTED_ENCLOSING_TYPE",
            """
            incompatible nullability in type argument for U of Inner: source has @Nullable String where target requires String
                source: Outer<String>.Inner<@Nullable String>
                                            ^^^^^^^^^^^^^^^^
                target: Outer<String>.Inner<String>
                                            ^^^^^^
            """,
            "CUSTOM_NULLABLE",
            """
            incompatible nullability in type argument for V of Map: source has String where target requires String
                source: Map<String, String>
                                    ^^^^^^
                target: Map<String, String>
                                    ^^^^^^
            """)
        .forEach((key, expected) -> helper.expectErrorMessage(key, messageIs(expected)));
    helper
        .addSourceLines(
            "Test.java",
            nullMarkedClass(
                """
        @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
        @interface Tainted {}
        @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
        @interface CanBeNull {}
        static class Outer<T extends @Nullable Object> {
          class Inner<U extends @Nullable Object> {}
        }
        void plain(Map<String, @Nullable String> m) {
          // BUG: Diagnostic matches: PLAIN
          Map<String, String> plain = m;
          plain.hashCode();
        }
        void tainted(Map<@Tainted String, @Nullable String> m) {
          // BUG: Diagnostic matches: TAINTED
          Map<@Tainted String, String> d = m;
          d.hashCode();
        }
        void taintedBound(Map<? extends @Tainted String, @Nullable String> m) {
          // BUG: Diagnostic matches: TAINTED_BOUND
          Map<? extends @Tainted String, String> d = m;
          d.hashCode();
        }
        static <T> void typeVariable(Map<T, @Nullable String> m) {
          // BUG: Diagnostic matches: TYPE_VARIABLE
          Map<T, String> d = m;
          d.hashCode();
        }
        static <T> void taintedTypeVariable(Map<@Tainted T, @Nullable String> m) {
          // BUG: Diagnostic matches: TAINTED_TYPE_VARIABLE
          Map<@Tainted T, String> d = m;
          d.hashCode();
        }
        void taintedEnclosingType(Outer<@Tainted String>.Inner<@Nullable String> src) {
          // BUG: Diagnostic matches: TAINTED_ENCLOSING_TYPE
          Outer<@Tainted String>.Inner<String> d = src;
          d.hashCode();
        }
        void customNullable(Map<String, @CanBeNull String> m) {
          // BUG: Diagnostic matches: CUSTOM_NULLABLE
          Map<String, String> d = m;
          d.hashCode();
        }
        void nullableWithAValue(Map<String, @p.Nullable("x") String> m) {
          // BUG: Diagnostic matches: NULLABLE_WITH_A_VALUE
          Map<String, String> d = m;
          d.hashCode();
        }
        void taintedReplacedNode(Map<String, @Nullable String> m) {
          // BUG: Diagnostic matches: TAINTED_REPLACED_NODE
          Map<String, @Tainted String> d = m;
          d.hashCode();
        }
        void taintedRoot(Map<String, @Nullable String> m) {
          // BUG: Diagnostic matches: TAINTED_ROOT
          @Tainted Map<String, String> d = m;
          d.hashCode();
        }
        void annotatedWildcard(Map<? extends String, @Nullable String> m) {
          // BUG: Diagnostic matches: ANNOTATED_WILDCARD
          Map<@Tainted ? extends String, String> d = m;
          d.hashCode();
        }
        """))
        .addSourceLines(
            "p/Nullable.java",
            """
            package p;
            @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
            public @interface Nullable {
              String value();
            }
            """)
        .doTest();
  }
}
