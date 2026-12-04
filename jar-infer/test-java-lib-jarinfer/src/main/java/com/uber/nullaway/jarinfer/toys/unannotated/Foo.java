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

package com.uber.nullaway.jarinfer.toys.unannotated;

public class Foo {
  private String foo;

  public Foo(String str) {
    if (str == null) {
      str = "foo";
    }
    this.foo = str;
  }

  public boolean run(@ExpectNonnull String str) {
    if (str.length() > 0) {
      return str.equals(foo);
    }
    return false;
  }

  // This method is expected to have a 'Nullable' annotation
  // on the result.
  public static String expectNullable(int x, String str) {
    if (x < 10) {
      return null;
    }
    return str;
  }

  // This method is expected to have a 'Nonnull' annotation on
  // its parameter.
  public static int expectNonnull(String str) {
    return str.length();
  }
}
