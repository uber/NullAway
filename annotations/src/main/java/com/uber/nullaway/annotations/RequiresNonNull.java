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

package com.uber.nullaway.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * An annotation describing a nullability pre-condition for an instance method. Each parameter to
 * the annotation should be a field of the enclosing class. Each call site of the method must ensure
 * that the fields listed in the annotation are non-null before the call. NullAway verifies that
 * this property holds, and uses the property when checking the body of the method. Here is an
 * example:
 *
 * <pre>
 * class Foo {
 *     {@literal @}Nullable Object theField;
 *     {@literal @}RequiresNonNull("theField") // @RequiresNonNull("this.theField") is also valid
 *     void foo() {
 *         // No error, NullAway knows theField is non-null after foo()
 *         theField.toString();
 *     }
 *     void bar() {
 *         // Error, theField may be null before the call to foo()
 *         foo();
 *         this.theField = new Object();
 *         // No error
 *         foo();
 *     }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface RequiresNonNull {
  String[] value();
}
