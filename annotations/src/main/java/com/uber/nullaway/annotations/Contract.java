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

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Specifies method or constructor behavior depending on the arguments.
 *
 * <p>This annotation is inspired by {@code org.jetbrains.annotations.Contract} and follows the same
 * contract-string semantics. It is provided in the {@code com.uber.nullaway.annotations} package so
 * users can depend directly on NullAway's annotations artifact.
 *
 * <p>The contract string has the following grammar:
 *
 * <pre>{@code
 * contract ::= (clause ';')* clause
 * clause ::= args '->' effect
 * args ::= ((arg ',')* arg)?
 * arg ::= value-constraint
 * value-constraint ::= '_' | 'null' | '!null' | 'false' | 'true'
 * effect ::= value-constraint | 'fail' | 'this' | 'new' | 'param<N>'
 * }</pre>
 *
 * <p>For example, {@code "null -> fail"} describes a method that throws if the argument is {@code
 * null}, and {@code "!null -> !null"} describes a method that returns a non-null value when passed
 * a non-null value.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@Target({ElementType.METHOD, ElementType.CONSTRUCTOR})
public @interface Contract {

  /**
   * Contains the contract clauses describing relationships between call arguments and the returned
   * value or exceptional behavior.
   *
   * @return the contract string
   */
  String value();
}
