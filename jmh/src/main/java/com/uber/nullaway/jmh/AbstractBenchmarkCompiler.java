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
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** common logic for compiling a benchmark in JMH performance testing */
public abstract class AbstractBenchmarkCompiler {

  private final NullawayJavac nullawayJavac;

  public AbstractBenchmarkCompiler() throws IOException {
    nullawayJavac =
        NullawayJavac.create(
            getSourceFileNames(),
            getAnnotatedPackages(),
            getClasspath(),
            getExtraErrorProneArgs(),
            getExtraProcessorPath());
  }

  public final boolean compile() {
    return nullawayJavac.compile();
  }

  /** Get the names of source files to be compiled */
  protected List<String> getSourceFileNames() throws IOException {
    String sourceDir = getSourceDirectory();
    try (Stream<Path> stream =
        Files.find(
            Paths.get(sourceDir), 100, (p, bfa) -> p.getFileName().toString().endsWith(".java"))) {
      List<String> sourceFileNames =
          stream.map(p -> p.toFile().getAbsolutePath()).collect(Collectors.toList());
      return sourceFileNames;
    }
  }

  /** Get the root directory containing the benchmark source files */
  protected abstract String getSourceDirectory();

  /** Get the value to pass for {@code -XepOpt:NullAway:AnnotatedPackages} */
  protected abstract String getAnnotatedPackages();

  /** Get the classpath required to compile the benchmark */
  protected abstract String getClasspath();

  /** Get any extra arguments that should be passed to Error Prone */
  protected List<String> getExtraErrorProneArgs() {
    return Collections.emptyList();
  }

  /** Get a path of additional jars to be included in the processor path when compiling */
  protected String getExtraProcessorPath() {
    return "";
  }
}
