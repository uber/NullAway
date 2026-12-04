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

import com.uber.nullaway.fixserialization.out.ErrorInfo;

/**
 * Helper class to represent a {@link ErrorInfo} contents in a test case's (expected or actual)
 * output.
 */
public record ErrorDisplay(
    String type,
    String message,
    String encClass,
    String encMember,
    int offset,
    String path,
    String kind,
    String clazz,
    String method,
    String variable,
    String index,
    String nonElementPath)
    implements Display {

  public ErrorDisplay(
      String type, String message, String encClass, String encMember, int offset, String path) {
    this(
        type, message, encClass, encMember, offset, path, "null", "null", "null", "null", "null",
        "null");
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (!(o instanceof ErrorDisplay that)) {
      return false;
    }
    return type.equals(that.type)
        // To increase readability, a shorter version of the actual message might be present in the
        // expected output of tests.
        && (message.contains(that.message) || that.message.contains(message))
        && encMember.equals(that.encMember)
        && clazz.equals(that.clazz)
        && encClass.equals(that.encClass)
        && offset == that.offset
        && SerializationTestHelper.pathsAreEqual(path, that.path)
        && kind.equals(that.kind)
        && method.equals(that.method)
        && variable.equals(that.variable)
        && index.equals(that.index)
        && SerializationTestHelper.pathsAreEqual(nonElementPath, that.nonElementPath);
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
        + "\n\toffset='"
        + offset
        + '\''
        + "\n\tpath='"
        + path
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
        + "\n\tnonElementPath='"
        + nonElementPath
        + '\''
        + '}';
  }
}
