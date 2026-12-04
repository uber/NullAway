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
import java.util.function.Function;
import java.util.stream.Collector;

/**
 * An immutable model describing a collect-like method from a stream-based API, such as {@link
 * java.util.stream.Stream#collect(Collector)}.
 *
 * <p>Collect-like methods are distinguished from map-like methods in that they accept a {@link
 * Collector} instance as an argument. This record captures the metadata necessary to identify such
 * methods, match specific collector factory methods, and track how stream elements flow into those
 * factories.
 *
 * @param collectorFactoryMethodClass fully qualified name of the class that contains the collector
 *     factory method (e.g. {@code java.util.stream.Collectors})
 * @param collectorFactoryMethodSignature signature of the factory method that creates the {@link
 *     Collector} instance passed to the collect method (e.g. {@link
 *     java.util.stream.Collectors#toMap(Function, Function)})
 * @param argsToCollectorFactoryMethod indices of arguments to the collector factory method that are
 *     lambdas or anonymous classes invoked with stream elements
 * @param innerMethodName name of the method that receives stream elements (e.g. {@code "apply"} for
 *     {@link Function}); assumed to be consistent across all such call sites
 * @param argsFromStream argument indices to which stream elements are directly passed; assumed
 *     consistent across all such methods
 */
public record CollectLikeMethodRecord(
    String collectorFactoryMethodClass,
    String collectorFactoryMethodSignature,
    ImmutableSet<Integer> argsToCollectorFactoryMethod,
    String innerMethodName,
    ImmutableSet<Integer> argsFromStream)
    implements MapOrCollectLikeMethodRecord {

  /**
   * Creates an immutable {@link CollectLikeMethodRecord} instance.
   *
   * <p>This factory method exists primarily for call-site clarity and symmetry with other model
   * types.
   */
  public static CollectLikeMethodRecord create(
      String collectorFactoryMethodClass,
      String collectorFactoryMethodSignature,
      ImmutableSet<Integer> argsToCollectorFactoryMethod,
      String innerMethodName,
      ImmutableSet<Integer> argsFromStream) {
    return new CollectLikeMethodRecord(
        collectorFactoryMethodClass,
        collectorFactoryMethodSignature,
        argsToCollectorFactoryMethod,
        innerMethodName,
        argsFromStream);
  }
}
