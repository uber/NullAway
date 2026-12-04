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
package com.uber.nullaway.tools;

import com.uber.nullaway.fixserialization.out.FieldInitializationInfo;
import java.util.Objects;

/**
 * Helper class to represent a {@link FieldInitializationInfo} contents in a test case's (expected
 * or actual) output.
 */
public record FieldInitDisplay(
    String field, String method, String param, String location, String className, String path)
    implements Display {

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof FieldInitDisplay that)) {
      return false;
    }
    return Objects.equals(method, that.method)
        && Objects.equals(param, that.param)
        && Objects.equals(location, that.location)
        && Objects.equals(className, that.className)
        && Objects.equals(field, that.field)
        && SerializationTestHelper.pathsAreEqual(path, that.path);
  }

  @Override
  public String toString() {
    return "\n  FieldInitDisplay{"
        + "\n\tfield='"
        + field
        + '\''
        + ", \n\tmethod='"
        + method
        + '\''
        + ", \n\tparam='"
        + param
        + '\''
        + ", \n\tlocation='"
        + location
        + '\''
        + ", \n\tclassName='"
        + className
        + '\''
        + ", \n\tpath='"
        + path
        + '\''
        + "\n  }\n";
  }
}
