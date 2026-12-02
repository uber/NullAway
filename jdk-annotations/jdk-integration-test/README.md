<!--
Licensed to the Apache Software Foundation (ASF) under one or more
contributor license agreements.  See the NOTICE file distributed with
this work for additional information regarding copyright ownership.
The ASF licenses this file to You under the Apache License, Version 2.0
(the "License"); you may not use this file except in compliance with
the License.  You may obtain a copy of the License at

     https://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
-->

These integration tests for the javac plugin work as follows.  We have two versions of code used as a "library" for
input, in the sibling `test-annotated` and `test-unannotated` modules.  For the `test-annotated` code, we generate an
astubx using the javac plugin (to generate JSON) and the astubx generator (to generate astubx from the JSON).  Then,
when building the jar for the `test-unannotated` code, we include the generated astubx in the jar file.  This module
depends only on the `test-unannotated` module, so the tests are run against the unannotated code, but with the astubx
available on the classpath.  This allows us to test that the javac plugin is correctly generating the astubx and that
the astubx is correctly being loaded and used by NullAway.
