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

/* @NullMarked */
@SuppressWarnings("DoNotCallSuggester")
public class NestedAnnots<T /* extends @Nullable Object */> {
  public NestedAnnots<T> self() {
    return this;
  }

  public static <T /* extends @Nullable Object */> NestedAnnots<T> genericMethod(
      Class</* @NonNull */ T> clazz) {
    return new NestedAnnots<>();
  }

  public static void deeplyNested(NestedAnnots<NestedAnnots</* @Nullable */ String>> t) {}

  public static NestedAnnots<NestedAnnots</* @Nullable */ String>[]> nestedArray1() {
    throw new RuntimeException();
  }

  public static NestedAnnots<String /* @Nullable */[]> nestedArray2() {
    throw new RuntimeException();
  }

  public static void wildcardUpper(NestedAnnots<? extends /* @NonNull */ String> t) {}

  public static void wildcardLower(NestedAnnots<? super /* @Nullable */ String> t) {}

  public NestedAnnots<? extends /* @Nullable */ T> wildcardUpperTypeVariable() {
    throw new RuntimeException();
  }

  public static void multipleArgs(
      NestedAnnots<String> t1, NestedAnnots</* @Nullable */ Integer> t2) {}
}
