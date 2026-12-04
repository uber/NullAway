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

package com.uber.lib.unannotated;

import javax.validation.constraints.NotNull;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.checkerframework.checker.nullness.qual.Nullable;

public class RestrictivelyAnnotatedClass {

  public final Object field;

  public RestrictivelyAnnotatedClass(Object field) {
    this.field = field;
  }

  public @Nullable Object getField() {
    return field;
  }

  public static @Nullable Object returnsNull() {
    return null;
  }

  public static void consumesObjectNonNull(@NonNull Object o) {}

  public static void consumesObjectNotNull(@NotNull Object o) {}

  public static void consumesObjectUnannotated(Object o) {}

  public void acceptsNonNull(@NonNull Object o) {}

  public void acceptsNonNull2(@NonNull Object o) {}

  public void acceptsNullable(@Nullable Object o) {}

  public void acceptsNullable2(@Nullable Object o) {}

  public @NonNull Object returnsNonNull() {
    return new Object();
  }

  public @NonNull Object returnsNonNull2() {
    return new Object();
  }

  public @Nullable Object returnsNullable() {
    return null;
  }

  public @Nullable Object returnsNullable2() {
    return null;
  }
}
