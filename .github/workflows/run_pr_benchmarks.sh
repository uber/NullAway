#!/bin/bash

# Licensed to the Apache Software Foundation (ASF) under one or more
# contributor license agreements.  See the NOTICE file distributed with
# this work for additional information regarding copyright ownership.
# The ASF licenses this file to You under the Apache License, Version 2.0
# (the "License"); you may not use this file except in compliance with
# the License.  You may obtain a copy of the License at
#
#      https://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

set -euxo pipefail

: "${BENCHMARK_DIR:?BENCHMARK_DIR is required}"
: "${PR_HEAD_SHA:?PR_HEAD_SHA is required}"
: "${REPO_NAME:?REPO_NAME is required}"

cd -- "$BENCHMARK_DIR"
mkdir -- pr
cd -- pr
git clone --no-checkout "https://github.com/$REPO_NAME.git" NullAway
git -C NullAway checkout --detach "$PR_HEAD_SHA"
cd -- NullAway

./gradlew jmh --no-daemon
