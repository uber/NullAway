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

import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.Tree;

/**
 * Internal bookeeping record that keeps track of the model of a map-like method and the previous
 * filter method's inner method tree. See RxNullabilityPropagator documentation and diagram.
 */
public class MapOrCollectMethodToFilterInstanceRecord {

  private final MapOrCollectLikeMethodRecord methodRecord;

  public MapOrCollectLikeMethodRecord getMapOrCollectLikeMethodRecord() {
    return methodRecord;
  }

  private final Tree filter;

  public Tree getFilter() {
    return filter;
  }

  public MapOrCollectMethodToFilterInstanceRecord(
      MapOrCollectLikeMethodRecord methodRecord, Tree filter) {
    assert (filter instanceof MethodTree || filter instanceof LambdaExpressionTree);
    this.methodRecord = methodRecord;
    this.filter = filter;
  }
}
