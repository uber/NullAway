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
3. Generate the source legal tree and archive:
   `./gradlew sourceLicenseDir sourceDistribution`. `renderLicenseForSource`
   prepares `build/licenses/source` using the source inclusion manifest.
   The root task uses a Python tracked-tar helper. Inspect the resulting
   `sourceDistribution` tar.gz: it contains tracked files, including
   `THIRD_PARTY.md` and the source notes/texts, with generated distribution
   `LICENSE.txt`/`NOTICE` at its root. Its generated root `LICENSE-project.txt`
   preserves the canonical project-only Apache-2.0 license; it is not a new Git
   copy. Renderers prefer root `LICENSE-project.txt` when present, falling back
   to root `LICENSE.txt` in a Git checkout, before adding scope-specific material.
   Verify a rebuild from extracted source uses this project-only base: an
   `annotations` binary must not inherit the source distribution's
   documentation-only CC-BY/MIT entries. Retain upstream source headers; do not
   substitute the binary dependency inventory for source provenance review.
   Confirm the archive contains no local caches/build outputs.
4. For each module being distributed, run its `projectLicenseDir` task; for
   distributed Shadow JARs, also run the module's `binaryLicenseDir` task. `gatherProjectLicenses` / `renderProjectLicense`
   generate `build/licenses/project`; `gatherBinaryLicenses` /
   `renderLicenseForBinary` generate `build/licenses/binary`. Review project
   output for that module's own code-source contributions, and binary output
   against the actual resolved packaged classpath and included project graph.
   Thin JAR runtime declarations alone do not establish bundled components.
5. Rebuild and inspect every distributed binary, source and Javadoc JAR. Its
   `META-INF/` legal files must match its applicable generated tree, with no
   repository-wide `THIRD_PARTY.md` or wholesale copy of `licenses/`. Distributed
   shaded archives need their own binary output and review, including upstream
   notices and source-availability obligations.
   After rebuilding, run `python scripts/check_jar_licenses.py`, as in Linux CI
   after `./gradlew sourceDistribution`, then run
   `python scripts/check_license_generation.py` for the actual-resolution and
   extracted-source rebuild regressions. Preserve generated inventories with the
   release evidence; do not rely on a past resolved dependency list. The
   development-only JMH fat benchmark is not a configured release binary and is
   excluded from release-license generation and packaging. The checker skips
   `jmh/*-jmh.jar` by default and rejects an explicit check as
   `not covered by release licensing`; this is not a compliance result. JMH's
   thin/source JARs still receive only their own-source Pig licensing. Before
   any future fat-benchmark distribution, wire it through binary gathering,
   supply missing legal resources, and complete redistribution review.
6. Revalidate [exact-version exceptions](licenses/exceptions/README.md) against
   upstream and remove those no longer needed. Confirm the POM's Apache license
   metadata describes the project without erasing incorporated third-party terms.
   Generation uses the same `GatherLicenseTask` / `Apache2LicenseRenderer`
   tooling as [JMeter](https://github.com/apache/jmeter/blob/master/src/licenses/build.gradle.kts)
   (`com.github.vlsi.gradle:stage-vote-release-plugin:3.0.2`); it is not a legal
   clearance mechanism.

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
