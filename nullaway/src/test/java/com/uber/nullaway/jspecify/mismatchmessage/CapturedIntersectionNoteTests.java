package com.uber.nullaway.jspecify.mismatchmessage;

import org.junit.Test;

/** Checks when a note can render the upper bound of a captured wildcard with an intersection. */
public class CapturedIntersectionNoteTests extends MismatchMessageTestBase {

  @Test
  public void aPrintableIntersectionBoundGetsANote() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Box: source has @Nullable String where target requires String
            source: capture of ?
                    ^^^^^^^^^^^^
            target: Box<String>
                        ^^^^^^
            note: capture of ? is a captured wildcard whose upper bound is Box<@Nullable String> & Marker (JLS 5.1.10)
        """,
        """
        interface Marker {}
        static class Box<E extends @Nullable Object> {}
        interface Holder<T extends @Nullable Box<@Nullable String> & @Nullable Marker> {
          @NonNull T value();
        }
        void test(Holder<?> holder) {
          // BUG: Diagnostic matches: MESSAGE
          Box<String> box = holder.value();
        }
        """);
  }

  @Test
  public void anIntersectionBoundWithAnUnresolvedCaptureGetsNoNote() {
    assertMessage(
        """
        incompatible nullability in type argument for E of Box -> upper bound of wildcard -> type argument for E of List -> upper bound of wildcard: source has @Nullable Object where target requires Object
            source: capture of ?
                    ^^^^^^^^^^^^
            target: Box<? extends List<? extends Object>>
                                                 ^^^^^^
        """,
        """
        interface Marker {}
        static class Box<E extends @Nullable Object> {}
        interface Holder<A extends @Nullable Object, T extends Box<List<? extends A>> & Marker> {
          @NonNull T value();
        }
        void test(Holder<?, ?> holder) {
          // BUG: Diagnostic matches: MESSAGE
          Box<? extends List<? extends Object>> box = holder.value();
        }
        """);
  }
}
