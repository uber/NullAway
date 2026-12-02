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

// An init script to override a build configuration to use a snapshot version of NullAway
gradle.lifecycle.beforeProject {
  repositories {
    mavenCentral()
    mavenLocal()
    gradlePluginPortal()
  }

  configurations.configureEach {
    resolutionStrategy {
      eachDependency {
        if (requested.group == "com.uber.nullaway") {
          useVersion("+")
        }
      }
      cacheChangingModulesFor(0, "seconds")
      cacheDynamicVersionsFor(0, "seconds")
    }
  }

  // NullAway runs inside javac, so compiling every source set (main, test, and extras such as
  // multi-release or test-fixture sources) checks every source set the project runs NullAway on,
  // without running tests, Javadoc, or linters.
  tasks.register("compileAllJava") {
    dependsOn(tasks.withType<JavaCompile>())
  }
}
