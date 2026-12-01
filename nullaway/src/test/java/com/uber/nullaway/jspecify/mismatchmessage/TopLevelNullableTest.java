package com.uber.nullaway.jspecify.mismatchmessage;

import static com.google.common.truth.Truth.assertWithMessage;

import java.util.Map;
import org.junit.Test;

public class TopLevelNullableTest {

  @Test
  public void aPrintedTypeIsNullableAtItsTopLevelOnlyWhereThePrinterPutsThatAnnotation() {
    Map<String, Boolean> expected =
        Map.ofEntries(
            Map.entry("@Nullable String", true),
            Map.entry("String", false),
            Map.entry("List<@Nullable String>", false),
            Map.entry("@Nullable List<String>", true),
            Map.entry("Outer.@Nullable Inner", true),
            Map.entry("Outer<String>.@Nullable Inner", true),
            Map.entry("Outer<String>.@Nullable Inner<List<String>>", true),
            Map.entry("Outer.@Nullable Middle.Inner", false),
            Map.entry("Outer<Map.@Nullable Entry>.Inner", false),
            Map.entry("String @Nullable []", true),
            Map.entry("String @Nullable [] []", false),
            Map.entry("@Nullable String []", false),
            Map.entry("Outer.@Nullable Inner []", false),
            Map.entry("@Nullable String @Nullable []", true));
    expected.forEach(
        (printed, nullable) ->
            assertWithMessage("top-level @Nullable of %s", printed)
                .that(MismatchMessageTestBase.isTopLevelNullable(printed))
                .isEqualTo(nullable));
  }
}
