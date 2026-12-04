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

import com.google.common.collect.ImmutableList;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.stream.Collectors;

public class CaffeineCompiler extends AbstractBenchmarkCompiler {

  /**
   * we use a subset of the source files since many are auto-generated and annotated with
   * {@code @SuppressWarnings("NullAway")}
   */
  private static final ImmutableList<String> SOURCE_FILE_NAMES =
      ImmutableList.of(
          "com/github/benmanes/caffeine/cache/Async.java",
          "com/github/benmanes/caffeine/cache/LocalCache.java",
          "com/github/benmanes/caffeine/cache/Node.java",
          "com/github/benmanes/caffeine/cache/BoundedBuffer.java",
          "com/github/benmanes/caffeine/cache/BoundedLocalCache.java",
          "com/github/benmanes/caffeine/cache/WindowClimber.java",
          "com/github/benmanes/caffeine/cache/TimerWheel.java",
          "com/github/benmanes/caffeine/cache/UnboundedLocalCache.java",
          "com/github/benmanes/caffeine/cache/Pacer.java",
          "com/github/benmanes/caffeine/cache/CaffeineSpec.java",
          "com/github/benmanes/caffeine/cache/StripedBuffer.java",
          "com/github/benmanes/caffeine/cache/LocalManualCache.java",
          "com/github/benmanes/caffeine/cache/Scheduler.java",
          "com/github/benmanes/caffeine/cache/SnapshotEntry.java",
          "com/github/benmanes/caffeine/cache/AbstractLinkedDeque.java",
          "com/github/benmanes/caffeine/cache/Cache.java",
          "com/github/benmanes/caffeine/cache/Weigher.java",
          "com/github/benmanes/caffeine/cache/AsyncCache.java",
          "com/github/benmanes/caffeine/cache/Interner.java",
          "com/github/benmanes/caffeine/cache/Caffeine.java",
          "com/github/benmanes/caffeine/cache/LocalAsyncCache.java",
          "com/github/benmanes/caffeine/cache/LoadingCache.java",
          "com/github/benmanes/caffeine/cache/FrequencySketch.java",
          "com/github/benmanes/caffeine/cache/AsyncCacheLoader.java",
          "com/github/benmanes/caffeine/cache/CacheLoader.java",
          "com/github/benmanes/caffeine/cache/WriteThroughEntry.java",
          "com/github/benmanes/caffeine/cache/LocalCacheFactory.java",
          "com/github/benmanes/caffeine/cache/Expiry.java",
          "com/github/benmanes/caffeine/cache/WriteOrderDeque.java",
          "com/github/benmanes/caffeine/cache/AccessOrderDeque.java",
          "com/github/benmanes/caffeine/cache/AsyncLoadingCache.java",
          "com/github/benmanes/caffeine/cache/RemovalListener.java",
          "com/github/benmanes/caffeine/cache/Buffer.java",
          "com/github/benmanes/caffeine/cache/LocalLoadingCache.java",
          "com/github/benmanes/caffeine/cache/SerializationProxy.java",
          "com/github/benmanes/caffeine/cache/RemovalCause.java",
          "com/github/benmanes/caffeine/cache/NodeFactory.java",
          "com/github/benmanes/caffeine/cache/LinkedDeque.java",
          "com/github/benmanes/caffeine/cache/Ticker.java",
          "com/github/benmanes/caffeine/cache/References.java",
          "com/github/benmanes/caffeine/cache/MpscGrowableArrayQueue.java",
          "com/github/benmanes/caffeine/cache/Policy.java",
          "com/github/benmanes/caffeine/cache/stats/StatsCounter.java",
          "com/github/benmanes/caffeine/cache/stats/GuardedStatsCounter.java",
          "com/github/benmanes/caffeine/cache/stats/CacheStats.java",
          "com/github/benmanes/caffeine/cache/stats/DisabledStatsCounter.java",
          "com/github/benmanes/caffeine/cache/stats/ConcurrentStatsCounter.java",
          "com/github/benmanes/caffeine/cache/stats/package-info.java",
          "com/github/benmanes/caffeine/cache/package-info.java",
          "com/github/benmanes/caffeine/cache/LocalAsyncLoadingCache.java");

  public CaffeineCompiler() throws IOException {
    super();
  }

  @Override
  protected String getSourceDirectory() {
    return System.getProperty("nullaway.caffeine.sources");
  }

  @Override
  protected List<String> getSourceFileNames() throws IOException {
    String caffeineSourceDir = getSourceDirectory();
    List<String> realSourceFileNames =
        SOURCE_FILE_NAMES.stream()
            .map(s -> caffeineSourceDir + File.separator + s.replace("/", File.separator))
            .collect(Collectors.toList());
    return realSourceFileNames;
  }

  @Override
  protected String getAnnotatedPackages() {
    return "com.github.benmanes.caffeine,com.google.common,com.google.inject";
  }

  @Override
  protected String getClasspath() {
    return System.getProperty("nullaway.caffeine.classpath");
  }

  @Override
  protected List<String> getExtraErrorProneArgs() {
    return List.of(
        "-XepOpt:NullAway:JSpecifyMode=true",
        "-XepOpt:NullAway:JSpecifyExperimental=true",
        "-XepOpt:NullAway:CheckOptionalEmptiness=true",
        "-XepOpt:NullAway:SuggestSuppressions=true",
        "-XepOpt:NullAway:CheckContracts=true");
  }
}
