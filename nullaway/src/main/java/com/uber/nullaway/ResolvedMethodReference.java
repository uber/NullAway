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

import com.sun.tools.javac.code.Symbol;
import com.sun.tools.javac.code.Type;
import com.uber.nullaway.handlers.Handler.NullnessHint;
import org.jspecify.annotations.Nullable;

/**
 * Resolved method-reference types and return-nullness hint.
 *
 * @param methodType the referenced method's type, with receiver and available method type-argument
 *     substitutions and handler-provided models applied in JSpecify mode, or its declared type
 *     otherwise
 * @param qualifierType the instance receiver's type in JSpecify mode, instantiated from the
 *     functional interface's receiver parameter for an unbound reference; {@code null} for static
 *     references, outside JSpecify mode, or when unavailable
 * @param functionalInterfaceMethod the symbol of the target functional interface's abstract method
 * @param functionalInterfaceMethodType the functional interface method's type as a member of the
 *     ground target type in JSpecify mode, or its declared type otherwise
 * @param isUnbound whether the first functional interface parameter supplies the instance receiver,
 *     as in {@code String::length}
 * @param returnNullnessHint the return-nullness refinement from handlers or the core {@code
 *     Map.getOrDefault} rule, stored separately from {@code methodType}; {@link
 *     NullnessHint#UNKNOWN} when no refinement is available
 */
public record ResolvedMethodReference(
    Type.MethodType methodType,
    @Nullable Type qualifierType,
    Symbol.MethodSymbol functionalInterfaceMethod,
    Type.MethodType functionalInterfaceMethodType,
    boolean isUnbound,
    NullnessHint returnNullnessHint) {}
