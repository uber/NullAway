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

package com.uber.lib.generics;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * A type parameter whose bound holds a {@code @Nullable} type argument, used to test that such an
 * annotation is not mistaken for an annotation on the bound itself when read from bytecode.
 */
public class NestedNullableInBound<T extends List<@Nullable String>> {}
