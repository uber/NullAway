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
 * Indicates that once the field becomes non-null, it never becomes null again. Inspired by the
 * identically-named annotation from the Checker Framework. A {@code @MonotonicNonNull} field can
 * only be assigned non-null values. The key reason to use this annotation with NullAway is to
 * enable reasoning about field non-nullness in nested lambdas / anonymous classes, e.g.:
 *
 * <pre>
 * class Foo {
 *   {@literal @}MonotonicNonNull Object theField;
 *   void foo() {
 *     theField = new Object();
 *     Runnable r = () -> {
 *       // No error, NullAway knows theField is non-null after assignment
 *       theField.toString();
 *     }
 *   }
 * }
 * </pre>
 */
@Retention(RetentionPolicy.CLASS)
@Target(ElementType.FIELD)
public @interface MonotonicNonNull {}
