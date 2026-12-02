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

package com.uber.lib.unannotated;

import java.util.List;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/** Library hierarchy with inherited PolyNull models and fixed models on overrides. */
/* @NullMarked */
public final class PolyNullOverrides {
  private PolyNullOverrides() {}

  public static class Base {
    /** Returns the first argument, with nullness linked to the supplier result and return. */
    public Object top(
        Object linked,
        Object allowed,
        @Nullable Object required,
        Supplier<? extends Object> nested) {
      return linked;
    }

    /**
     * Returns the linked argument from a generic method, with nullness linked to a supplier result.
     */
    public <T> Object generic(Supplier<? extends T> nested, Object linked) {
      return linked;
    }

    /** Links list contents while leaving the top-level return nullness independently modeled. */
    public List<Object> nested(List<Object> linked, List<Object> unrelated) {
      return linked;
    }

    /** Models only the list contents, leaving return nullness independently modeled. */
    public Object inputOnly(List<Object> linked) {
      return linked;
    }

    /** Models an input separately from a conditional return contract. */
    public Object conditional(Supplier<? extends Object> linked, Object condition) {
      return condition;
    }
  }

  public static class NullableOverride extends Base {
    /** {@inheritDoc} */
    @Override
    public Object top(
        Object linked,
        Object allowed,
        @Nullable Object required,
        Supplier<? extends Object> nested) {
      return super.top(linked, allowed, required, nested);
    }

    /** {@inheritDoc} */
    @Override
    public <T> Object generic(Supplier<? extends T> nested, Object linked) {
      return super.generic(nested, linked);
    }

    /** {@inheritDoc} */
    @Override
    public List<Object> nested(List<Object> linked, List<Object> unrelated) {
      return super.nested(linked, unrelated);
    }

    /** {@inheritDoc} */
    @Override
    public Object inputOnly(List<Object> linked) {
      return super.inputOnly(linked);
    }

    /** {@inheritDoc} */
    @Override
    public Object conditional(Supplier<? extends Object> linked, Object condition) {
      return super.conditional(linked, condition);
    }
  }

  public static class NonNullOverride extends Base {
    /** {@inheritDoc} */
    @Override
    public Object top(
        Object linked,
        Object allowed,
        @Nullable Object required,
        Supplier<? extends Object> nested) {
      return super.top(linked, allowed, required, nested);
    }

    /** {@inheritDoc} */
    @Override
    public <T> Object generic(Supplier<? extends T> nested, Object linked) {
      return super.generic(nested, linked);
    }

    /** {@inheritDoc} */
    @Override
    public @Nullable List<Object> nested(List<Object> linked, List<Object> unrelated) {
      return super.nested(linked, unrelated);
    }

    /** {@inheritDoc} */
    @Override
    public @Nullable Object inputOnly(List<Object> linked) {
      return super.inputOnly(linked);
    }

    /** {@inheritDoc} */
    @Override
    public Object conditional(Supplier<? extends Object> linked, Object condition) {
      return super.conditional(linked, condition);
    }
  }
}
