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

set -euo pipefail

# This script is used to run commands on a Google Cloud instance via SSH

# Define the variables for Google Cloud project, zone, username, and instance
readonly PROJECT_ID="ucr-ursa-major-sridharan-lab"
readonly ZONE="us-central1-a"
readonly USER="root"
readonly INSTANCE="nullway-jmh"

readonly REMOTE_COMMAND="${1:?Remote command is required}"

gcloud compute ssh \
  --project="$PROJECT_ID" \
  --zone="$ZONE" \
  "$USER@$INSTANCE" \
  --command="$REMOTE_COMMAND"
