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

(For testing only) Publishing an unsigned LOCAL build
=====================================================
By default, we set `RELEASE_SIGNING_ENABLED=true` in `gradle.properties`, which means
published builds must be signed unless they are for a `SNAPSHOT` version.  To publish
a non-`SNAPSHOT` build locally without signing (e.g., a `LOCAL` version), use the
following command:

```bash
ORG_GRADLE_PROJECT_RELEASE_SIGNING_ENABLED=false ./gradlew publishToMavenLocal
```

(Recommended, but optional) Update JarInfer Android SDK Models
==============================================================

 1. Change the version in `gradle.properties` to a non-SNAPSHOT version and `./gradlew build`.
 2. Get a copy of the AOSP `framework_intermediates` for the corresponding Android version.
    2a. At Uber? http://t.uber.com/aosp_framework_intermediate
    2b. Elsewhere? You can still build the corresponding AOSP version and look for
        out/target/common/obj/JAVA_LIBRARIES/**
 3. (first time) `cp jar-infer/scripts/android-jar.conf.template jar-infer/scripts/android-jar.conf`
 4. Set the correct paths and versions in `android-jar.conf`
 5. `rm jar-infer/android-jarinfer-models-sdk28/src/main/resources/jarinfer.astubx` (for SDK 28)
 6. `python jar-infer/scripts/android-jar.py`
 7. Continue to release instructions below


Licensing review before release
===============================

Before preparing a release candidate:

1. Run the license/header checks documented in [CONTRIBUTING.md](CONTRIBUTING.md).
2. Resolve the outstanding provenance, generated-model licensing, and shaded
   dependency review items in [THIRD_PARTY.md](THIRD_PARTY.md) with the project's
   release/legal reviewers. A passing header check is not release approval.
3. Verify that the source distribution includes `LICENSE.txt`, `NOTICE`,
   `THIRD_PARTY.md`, and `licenses/`, and retains upstream source notices.
4. Inspect every published binary, source, and Javadoc JAR for the matching
   `META-INF/LICENSE.txt`, `META-INF/NOTICE`, `META-INF/THIRD_PARTY.md`, and
   `META-INF/licenses/` entries. For shaded artifacts also inspect
   `META-INF/dependency-licenses/DEPENDENCIES.txt`, verify every bundled
   dependency's applicable license/notice text is present, and meet any source
   availability obligations. Verify the generated POM's Apache license metadata.

Releasing
=========

 0. `git checkout master && git pull`
 1. Change the version in `gradle.properties` to a non-SNAPSHOT version.
 2. Update the `CHANGELOG.md` for the impending release.
 3. `git commit -am "Prepare for release X.Y.Z."` (where X.Y.Z is the new version)
 4. `git tag -a vX.Y.Z -m "Version X.Y.Z"` (where X.Y.Z is the new version)
 5. Update the `gradle.properties` to the next SNAPSHOT version.
 6. `git commit -am "Prepare next development version."`
 7. `git push && git push --tags`. Go to GitHub and check that the `master` branch and the new tag
    were pushed correctly. A tag of the form `vX.Y.Z` in `uber/NullAway` starts the
    [release upload workflow](.github/workflows/publish-release.yml), which checks that the tag
    matches `VERSION_NAME` on the tagged commit and uploads signed artifacts to Maven Central.
 8. Wait for the release upload workflow to succeed, then visit
    [Maven Central Repository](https://central.sonatype.com/publishing/deployments) and publish
    the deployment.
 9. Go to [this page](https://github.com/uber/NullAway/releases/new) to create a new release on GitHub, using the release notes from `CHANGELOG.md`.
