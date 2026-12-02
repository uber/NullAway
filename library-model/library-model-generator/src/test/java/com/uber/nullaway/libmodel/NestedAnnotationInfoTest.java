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

package com.uber.nullaway.libmodel;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.google.common.collect.ImmutableList;
import com.uber.nullaway.libmodel.NestedAnnotationInfo.Annotation;
import com.uber.nullaway.libmodel.NestedAnnotationInfo.TypePathEntry;
import com.uber.nullaway.libmodel.NestedAnnotationInfo.TypePathEntry.Kind;
import org.junit.Test;

public class NestedAnnotationInfoTest {

  @Test
  public void rejectsEmptyTypePath() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new NestedAnnotationInfo(Annotation.NULLABLE, ImmutableList.of()));
  }

  @Test
  public void acceptsNonEmptyTypePath() {
    ImmutableList<TypePathEntry> typePath =
        ImmutableList.of(new TypePathEntry(Kind.TYPE_ARGUMENT, 0));

    NestedAnnotationInfo info = new NestedAnnotationInfo(Annotation.NULLABLE, typePath);

    assertEquals(typePath, info.typePath());
  }
}
