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

import static com.uber.nullaway.ErrorProneCLIFlagsConfig.EP_FL_NAMESPACE;
import static com.uber.nullaway.ErrorProneCLIFlagsConfig.FL_ANNOTATED_PACKAGES;

import com.google.common.collect.ImmutableSet;
import com.sun.tools.javac.code.Symbol;
import com.uber.nullaway.fixserialization.FixSerializationConfig;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Dummy Config class required for the {@link NullAway} empty constructor.
 *
 * <p>Error Prone requires us to have an empty constructor for each Plugin, in addition to the
 * constructor taking an ErrorProneFlags object. The {@link NullAway} plugin should never be used
 * without at least the {@link ErrorProneCLIFlagsConfig#FL_ANNOTATED_PACKAGES} flag set, so this
 * config object will throw an exception if used when actually running the analysis.
 */
public class DummyOptionsConfig implements Config {

  public static final String ERROR_MESSAGE =
      "To run the "
          + EP_FL_NAMESPACE
          + " analysis plugin please specify analysis "
          + "options with -XepOpt:"
          + EP_FL_NAMESPACE
          + ":[...]. You should at least specify annotated packages, "
          + "using the -XepOpt:"
          + FL_ANNOTATED_PACKAGES
          + "=[...] flag.";

  public DummyOptionsConfig() {}

  @Override
  public boolean fromExplicitlyAnnotatedPackage(String className) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean fromExplicitlyUnannotatedPackage(String className) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean treatGeneratedAsUnannotated() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean serializationIsActive() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public FixSerializationConfig getSerializationConfig() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isExcludedClass(String className) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isUnannotatedClass(Symbol.ClassSymbol symbol) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public ImmutableSet<String> getExcludedClassAnnotations() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public ImmutableSet<String> getGeneratedCodeAnnotations() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean exhaustiveOverride() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isKnownInitializerMethod(Symbol.MethodSymbol methodSymbol) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isExternalInitClassAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isContractAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isExcludedFieldAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isInitializerMethodAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isCustomNullableAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isCustomNonnullAnnotation(String annotationName) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean suggestSuppressions() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean assertsEnabled() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean acknowledgeRestrictiveAnnotations() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean checkOptionalEmptiness() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean checkContracts() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean handleTestAssertionLibraries() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public Set<String> getOptionalClassPaths() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public @Nullable String getCastToNonNullMethod() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public Set<String> getSuppressionNameAliases() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public String getAutofixSuppressionComment() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isSkippedLibraryModel(String classDotMethod) {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public Set<String> getExtraFuturesClasses() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isJarInferEnabled() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isJSpecifyJDKModels() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public String getErrorURL() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean acknowledgeAndroidRecent() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isJSpecifyMode() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean isPolyNullLibraryModelsEnabled() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean handleWildcardGenerics() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }

  @Override
  public boolean warnOnGenericInferenceFailure() {
    throw new IllegalStateException(ERROR_MESSAGE);
  }
}
