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

package com.uber.nullaway;

/** Test data sources shared by multiple test suites. */
public final class NullAwayTestDataConstants {

  /** Source for {@code com.uber.nullaway.testdata.Util}, the default CastToNonNullMethod. */
  public static final String UTIL_SOURCE =
      """
      package com.uber.nullaway.testdata;

      import javax.annotation.Nullable;

      public class Util {

        public static <T> T castToNonNull(@Nullable T x) {
          if (x == null) {
            throw new RuntimeException();
          }
          return x;
        }

        public static <T> T castToNonNull(@Nullable T x, String msg) {
          if (x == null) {
            throw new RuntimeException(msg);
          }
          return x;
        }

        public static <T> T castToNonNull(String msg, @Nullable T x, int counter) {
          // counter is needed to distinguish this method from the previous one when T == String
          if (x == null) {
            throw new RuntimeException(msg);
          }
          return x;
        }

        public static <T> T id(T x) {
          return x;
        }
      }
      """;

  private NullAwayTestDataConstants() {}
}
