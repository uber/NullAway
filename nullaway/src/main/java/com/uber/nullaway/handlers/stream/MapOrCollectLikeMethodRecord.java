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

package com.uber.nullaway.handlers.stream;

import com.google.common.collect.ImmutableSet;

/** Common information needed for map-like and collect-like stream methods. */
public interface MapOrCollectLikeMethodRecord {

  /** Name of the method that gets passed the elements of the stream */
  String innerMethodName();

  /** Indices of the arguments to the inner method that are passed the elements of the stream */
  ImmutableSet<Integer> argsFromStream();
}
