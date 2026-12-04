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

package com.uber.nullaway.dataflow;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;

public class NullnessStoreTest {

  @Test
  public void unreachableStoreLeastUpperBound() {
    NullnessStore empty = NullnessStore.empty();
    NullnessStore unreachable = NullnessStore.unreachable();

    assertThat(unreachable.leastUpperBound(unreachable)).isSameInstanceAs(unreachable);
    assertThat(unreachable.leastUpperBound(empty)).isSameInstanceAs(empty);
    assertThat(empty.leastUpperBound(unreachable)).isSameInstanceAs(empty);
  }

  @Test
  public void unreachableStoreIsDistinctFromEmptyStore() {
    NullnessStore empty = NullnessStore.empty();
    NullnessStore unreachable = NullnessStore.unreachable();

    assertThat(unreachable.isUnreachable()).isTrue();
    assertThat(empty.isUnreachable()).isFalse();
    assertThat(unreachable).isNotEqualTo(empty);
  }
}
