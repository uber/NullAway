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

import org.jspecify.annotations.Nullable;

/** Library methods with conditional return-nullness models supplied by the test provider. */
public final class ConditionalReturns {

  /** Creates a non-null object regardless of the argument's nullness. */
  public ConditionalReturns(@Nullable Object value) {}

  /** Returns the first argument when both arguments are non-null, or null otherwise. */
  public static Object both(Object first, Object second) {
    return first == null || second == null ? null : first;
  }

  /** Returns the varargs array, preserving its top-level nullness. */
  public static Object varargs(Object... values) {
    return values;
  }
}
