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

package com.uber.nullaway.generics;

import com.sun.tools.javac.code.Type;
import com.sun.tools.javac.code.Type.ArrayType;
import com.sun.tools.javac.code.Type.CapturedType;
import com.sun.tools.javac.code.Type.ClassType;
import com.sun.tools.javac.code.Type.ForAll;
import com.sun.tools.javac.code.Type.MethodType;
import com.sun.tools.javac.code.Type.TypeVar;
import com.sun.tools.javac.code.Type.WildcardType;
import com.sun.tools.javac.code.Types;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import javax.lang.model.element.Element;
import org.jspecify.annotations.Nullable;

/**
 * Visitor that collects every TypeVar whose symbol matches a given Element or predicate.
 *
 * <p>Usage:
 *
 * <pre>{@code
 * TypeVarWithSymbolCollector v = new TypeVarWithSymbolCollector(elem);
 * rootType.accept(v, null);
 * Set<TypeVar> matches = v.getMatches();
 * }</pre>
 *
 * <p>Not safe to run multiple times; create a fresh visitor for each root type to scan.
 */
public final class TypeVarWithSymbolCollector
    extends Types.DefaultTypeVisitor<@Nullable Void, @Nullable Void> {

  private final Predicate<Element> symbolPredicate;
  private final Set<TypeVar> matches = new LinkedHashSet<>();

  public TypeVarWithSymbolCollector(Element symbol) {
    this(candidate -> Objects.equals(candidate, symbol));
  }

  /** Collects type variables whose symbols satisfy {@code symbolPredicate}. */
  TypeVarWithSymbolCollector(Predicate<Element> symbolPredicate) {
    this.symbolPredicate = symbolPredicate;
  }

  private final Set<Type> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());

  /** Walk a (possibly null) type. */
  private void scan(@Nullable Type t) {
    if (t != null && seen.add(t)) {
      t.accept(this, null);
    }
  }

  /** Results (unmodifiable). */
  public Set<TypeVar> getMatches() {
    return Collections.unmodifiableSet(matches);
  }

  // ---- Core matching logic ----
  @Override
  public @Nullable Void visitTypeVar(TypeVar t, @Nullable Void p) {
    if (symbolPredicate.test(t.tsym)) {
      matches.add(t);
    }
    scan(t.getUpperBound());
    scan(t.getLowerBound());
    return null;
  }

  // ---- Common container types ----
  @Override
  public @Nullable Void visitClassType(ClassType t, @Nullable Void p) {
    for (Type arg : t.getTypeArguments()) {
      scan(arg);
    }
    // For inner classes, the enclosing type may also carry args.
    scan(t.getEnclosingType());
    return null;
  }

  @Override
  public @Nullable Void visitArrayType(ArrayType t, @Nullable Void p) {
    scan(t.getComponentType());
    return null;
  }

  @Override
  public @Nullable Void visitWildcardType(WildcardType t, @Nullable Void p) {
    scan(t.getExtendsBound());
    scan(t.getSuperBound());
    return null;
  }

  @Override
  public @Nullable Void visitCapturedType(CapturedType t, @Nullable Void p) {
    scan(t.getUpperBound());
    scan(t.getLowerBound());
    scan(t.wildcard);
    return null;
  }

  // ---- Functional / executable types ----
  @Override
  public @Nullable Void visitMethodType(MethodType t, @Nullable Void p) {
    scan(t.getReturnType());
    for (Type pt : t.getParameterTypes()) {
      scan(pt);
    }
    for (Type thrown : t.getThrownTypes()) {
      scan(thrown);
    }
    return null;
  }

  @Override
  public @Nullable Void visitForAll(ForAll t, @Nullable Void p) {
    scan(t.qtype);
    for (Type type : t.getTypeArguments()) {
      scan(type);
    }
    return null;
  }

  // ---- Trivial / leaf types we don't need to descend into ----
  @Override
  public @Nullable Void visitType(Type t, @Nullable Void p) {
    // Fallback: best-effort traversal via type arguments, if any.
    for (Type arg : t.getTypeArguments()) {
      scan(arg);
    }
    return null;
  }
}
