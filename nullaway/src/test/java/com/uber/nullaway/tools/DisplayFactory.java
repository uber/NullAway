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
package com.uber.nullaway.tools;

/**
 * Factory class to enable {@link SerializationTestHelper} to create a new instance from values
 * written in string at each line of output files.
 */
public interface DisplayFactory<T extends Display> {

  /**
   * Creates an instance of {@code T} from values in string.
   *
   * @param values values of instance {@code T} in string.
   * @return instance of T.
   */
  T fromValuesInString(String[] values);
}
