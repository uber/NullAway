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

package com.uber.nullaway.handlers;

import com.google.common.collect.ImmutableList;
import com.uber.nullaway.Config;
import com.uber.nullaway.handlers.contract.ContractCheckHandler;
import com.uber.nullaway.handlers.contract.ContractHandler;
import com.uber.nullaway.handlers.contract.fieldcontract.EnsuresNonNullHandler;
import com.uber.nullaway.handlers.contract.fieldcontract.EnsuresNonNullIfHandler;
import com.uber.nullaway.handlers.contract.fieldcontract.RequiresNonNullHandler;
import com.uber.nullaway.handlers.temporary.FluentFutureHandler;

/** Utility static methods for the handlers package. */
public class Handlers {

  private Handlers() {}

  /**
   * Builds the default handler for the checker.
   *
   * @param config NullAway config
   * @return A {@code CompositeHandler} including the standard handlers for the nullness checker.
   */
  public static Handler buildDefault(Config config) {
    ImmutableList.Builder<Handler> handlerListBuilder = ImmutableList.builder();
    MethodNameUtil methodNameUtil = new MethodNameUtil();

    RestrictiveAnnotationHandler restrictiveAnnotationHandler = null;
    if (config.acknowledgeRestrictiveAnnotations()) {
      // This runs before LibraryModelsHandler, so that library models can override third-party
      // bytecode annotations
      restrictiveAnnotationHandler = new RestrictiveAnnotationHandler(config);
      handlerListBuilder.add(restrictiveAnnotationHandler);
    }
    if (config.handleTestAssertionLibraries()) {
      handlerListBuilder.add(new AssertionHandler(methodNameUtil));
    }
    handlerListBuilder.add(new GuavaAssertionsHandler());
    LibraryModelsHandler libraryModelsHandler = new LibraryModelsHandler(config);
    handlerListBuilder.add(libraryModelsHandler);
    handlerListBuilder.add(StreamNullabilityPropagatorFactory.getRxStreamNullabilityPropagator());
    handlerListBuilder.add(
        StreamNullabilityPropagatorFactory.getReactorStreamNullabilityPropagator());
    StreamNullabilityPropagator javaStreamNullabilityPropagator =
        StreamNullabilityPropagatorFactory.getJavaStreamNullabilityPropagator();
    handlerListBuilder.add(javaStreamNullabilityPropagator);
    handlerListBuilder.add(
        StreamNullabilityPropagatorFactory.fromSpecs(
            libraryModelsHandler.getStreamNullabilitySpecs()));
    handlerListBuilder.add(new ContractHandler(config));
    handlerListBuilder.add(new ApacheThriftIsSetHandler());
    handlerListBuilder.add(new GrpcHandler());
    handlerListBuilder.add(new RequiresNonNullHandler());
    handlerListBuilder.add(new EnsuresNonNullHandler());
    handlerListBuilder.add(new EnsuresNonNullIfHandler());
    handlerListBuilder.add(new SynchronousCallbackHandler());
    if (config.serializationIsActive() && config.getSerializationConfig().fieldInitInfoEnabled) {
      handlerListBuilder.add(
          new FieldInitializationSerializationHandler(config.getSerializationConfig()));
    }
    if (config.checkOptionalEmptiness()) {
      handlerListBuilder.add(new OptionalEmptinessHandler(config, methodNameUtil));
    }
    handlerListBuilder.add(new ContractCheckHandler(config));
    handlerListBuilder.add(new LombokHandler(config));
    // JSpecify mode gets the lambda return nullability from generic method inference instead.
    if (!config.isJSpecifyMode()) {
      handlerListBuilder.add(new FluentFutureHandler(config));
    }
    handlerListBuilder.add(new JakartaPersistenceHandler());
    handlerListBuilder.add(new SpringHandler());
    CompositeHandler mainHandler = new CompositeHandler(handlerListBuilder.build());

    // Initialize the handlers that need to be aware of the main handler
    if (restrictiveAnnotationHandler != null) {
      restrictiveAnnotationHandler.initMainHandler(mainHandler);
    }
    libraryModelsHandler.initMainHandler(mainHandler);
    javaStreamNullabilityPropagator.initMainHandler(mainHandler);

    return mainHandler;
  }

  /**
   * Builds an empty handler chain (used for the NullAway dummy empty constructor).
   *
   * @return An empty {@code CompositeHandler}.
   */
  public static Handler buildEmpty() {
    return new CompositeHandler(ImmutableList.of());
  }
}
