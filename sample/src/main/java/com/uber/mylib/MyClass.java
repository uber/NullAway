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

package com.uber.mylib;

import org.jspecify.annotations.Nullable;
import org.utilities.StringUtils;

/** A sample class. */
public class MyClass {

  static void log(@Nullable Object x) {
    if (x == null) {
      return;
    }
    System.out.println(x.toString());
  }

  static int checkModel(@Nullable String s) {
    if (!StringUtils.isEmptyOrNull(s)) {
      return s.hashCode();
    }
    return 0;
  }

  static int checkModelTrim(@Nullable String s) {
    if (!StringUtils.isEmptyOrNull(s, true)) {
      return s.hashCode();
    }
    return 0;
  }

  static void foo() {
    log(null);
  }
}
