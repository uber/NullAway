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
package com.uber.nullaway.jmh;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

public class NullawayReleaseCompiler extends AbstractBenchmarkCompiler {

  public NullawayReleaseCompiler() throws IOException {
    super();
  }

  @Override
  protected String getSourceDirectory() {
    return System.getProperty("nullaway.nullawayRelease.sources");
  }

  @Override
  protected List<String> getExtraErrorProneArgs() {
    // Keep these checks and options in sync with :nullaway:buildWithNullAway.
    return Arrays.asList(
        "-Xep:JSpecifyUnrecognizedAnnotationLocation:ERROR",
        "-XepOpt:NullAway:CheckOptionalEmptiness=true",
        "-XepOpt:NullAway:CheckContracts=true",
        "-XepOpt:NullAway:JSpecifyMode=true",
        "-XepOpt:NullAway:JSpecifyExperimental=true",
        "-XepOpt:NullAway:CastToNonNullMethod=com.uber.nullaway.NullabilityUtil.castToNonNull");
  }

  @Override
  protected String getAnnotatedPackages() {
    return "com.uber,org.checkerframework.nullaway,com.google.common";
  }

  @Override
  protected String getClasspath() {
    return System.getProperty("nullaway.nullawayRelease.classpath");
  }
}
