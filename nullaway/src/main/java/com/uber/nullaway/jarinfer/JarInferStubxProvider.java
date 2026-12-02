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

package com.uber.nullaway.jarinfer;

import java.util.List;

/** Interface to be implemented by providers of stubx files to be read by NullAway */
public interface JarInferStubxProvider {

  /**
   * Returns a list of paths to stubx files to be loaded. Paths can be relative to the location of
   * the implementing provider class (recommended), or absolute (starting with {@code /}).
   *
   * <p><b>NOTE:</b> NullAway does <em>not</em> have any special handling for cases where there are
   * multiple jars in its classpath containing a stubx file at the same path. So, providers are
   * strongly encouraged to use paths to stubx files that are unlikely to clash with those in other
   * jars.
   */
  List<String> pathsToStubxFiles();
}
