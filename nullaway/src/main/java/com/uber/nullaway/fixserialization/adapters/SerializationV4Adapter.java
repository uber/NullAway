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

package com.uber.nullaway.fixserialization.adapters;

/**
 * Adapter for serialization version 4.
 *
 * <p>Switches the error log from TSV ({@code errors.tsv}) to XML ({@code errors.xml}) to carry the
 * structured Annotator auto-fix metadata. The TSV-related methods inherited from {@link
 * SerializationV3Adapter} are not used at this version: {@code Serializer} routes V4+ writes
 * through {@code ErrorInfo#appendXml} instead.
 */
public class SerializationV4Adapter extends SerializationV3Adapter {

  @Override
  public int getSerializationVersion() {
    return 4;
  }
}
