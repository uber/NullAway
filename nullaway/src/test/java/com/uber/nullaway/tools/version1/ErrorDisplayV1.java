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
package com.uber.nullaway.tools.version1;

import com.google.common.base.Preconditions;
import com.uber.nullaway.fixserialization.out.ErrorInfo;
import com.uber.nullaway.tools.Display;
import com.uber.nullaway.tools.DisplayFactory;
import com.uber.nullaway.tools.SerializationTestHelper;

/**
 * Helper class to test backward compatibility of different serialization versions and to represent
 * a {@link ErrorInfo} contents in a test case's (expected or actual) output <strong>specifically
 * for serialization version 1.</strong>
 */
public record ErrorDisplayV1(
    String type,
    String message,
    String encClass,
    String encMember,
    String kind,
    String clazz,
    String method,
    String variable,
    String index,
    String path)
    implements Display {

  public ErrorDisplayV1(String type, String message, String encClass, String encMember) {
    this(type, message, encClass, encMember, "null", "null", "null", "null", "null", "null");
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof ErrorDisplayV1 that)) {
      return false;
    }
    return type.equals(that.type)
        // To increase readability, a shorter version of the actual message might be present in the
        // expected output of tests.
        && (message.contains(that.message) || that.message.contains(message))
        && encMember.equals(that.encMember)
        && clazz.equals(that.clazz)
        && encClass.equals(that.encClass)
        && kind.equals(that.kind)
        && method.equals(that.method)
        && variable.equals(that.variable)
        && index.equals(that.index)
        && SerializationTestHelper.pathsAreEqual(path, that.path);
  }

  @Override
  public String toString() {
    return "\n  ErrorDisplay{"
        + "\n\ttype='"
        + type
        + '\''
        + "\n\tmessage='"
        + message
        + '\''
        + "\n\tencMember='"
        + encMember
        + '\''
        + "\n\tencClass='"
        + encClass
        + '\''
        + "\n\tkind='"
        + kind
        + '\''
        + "\n\tclazz='"
        + clazz
        + '\''
        + "\n\tmethod='"
        + method
        + '\''
        + "\n\tvariable='"
        + variable
        + '\''
        + "\n\tindex='"
        + index
        + '\''
        + "\n\turi='"
        + path
        + '\''
        + '}';
  }

  /**
   * Returns the corresponding {@link DisplayFactory} for creating {@link ErrorDisplayV1} objects
   * from an array of strings.
   *
   * @return a {@link DisplayFactory} for {@link ErrorDisplayV1} objects.
   */
  public static DisplayFactory<ErrorDisplayV1> getFactory() {
    return values -> {
      Preconditions.checkArgument(
          values.length == 10,
          "Needs exactly 10 values to create ErrorDisplay for version 1 object but found: %s",
          values.length);
      return new ErrorDisplayV1(
          values[0],
          values[1],
          values[2],
          values[3],
          values[4],
          values[5],
          values[6],
          values[7],
          values[8],
          SerializationTestHelper.getRelativePathFromUnitTestTempDirectory(values[9]));
    };
  }
}
