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

package com.uber.nullaway.dataflow;

import com.google.common.collect.ImmutableList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.lang.model.element.Element;
import org.jspecify.annotations.Nullable;

/**
 * Represents a (non-root) field or method call element of an AccessPath.
 *
 * <p>This is just a java Element (field or method call) in the access-path chain (e.g. f or g() in
 * x.f.g()). Plus, optionally, a list of constant arguments, allowing access path elements for
 * method calls with constant values (e.g. h(3) or k("STR_KEY") in x.h(3).g().k("STR_KEY")).
 */
public class FieldOrMethodCallElement implements AccessPathElement {
  private final Element javaElement;
  private final @Nullable ImmutableList<String> constantArguments;

  private final int cachedHashCode;

  public FieldOrMethodCallElement(Element javaElement, List<String> constantArguments) {
    this.javaElement = javaElement;
    this.constantArguments = ImmutableList.copyOf(constantArguments);
    this.cachedHashCode = computeHashCode();
  }

  public FieldOrMethodCallElement(Element javaElement) {
    this.javaElement = javaElement;
    this.constantArguments = null;
    this.cachedHashCode = computeHashCode();
  }

  @Override
  public Element getJavaElement() {
    return this.javaElement;
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    if (obj instanceof FieldOrMethodCallElement other) {
      return this.javaElement.equals(other.javaElement)
          && Objects.equals(this.constantArguments, other.constantArguments);
    }
    return false;
  }

  @Override
  public int hashCode() {
    return cachedHashCode;
  }

  private int computeHashCode() {
    int result = javaElement.hashCode();
    result = 31 * result + (constantArguments != null ? constantArguments.hashCode() : 0);
    return result;
  }

  @Override
  public String toString() {
    return "FieldOrMethodCallElement{"
        + "javaElement="
        + javaElement
        + ", constantArguments="
        + (constantArguments != null ? Arrays.toString(constantArguments.toArray()) : "null")
        + '}';
  }
}
