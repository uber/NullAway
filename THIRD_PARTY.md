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

# Third-party inventory and release-review notes

## Scope and evidence

The source inventory examines tracked repository paths identified with
`git ls-files`, including existing local edits. Untracked working directories
and caches are not treated as repository source. The binary inventory below
also examines the three generated `build/dependency-licenses/DEPENDENCIES.txt`
files, their preserved legal resources, and matching inventories embedded in
the built Shadow JARs.

The resolved inventory corresponds to Apache master `e46233ed` with the
licensing migration. Artifact scope includes the main binary, sources, Javadoc,
annotations, and three tool JARs. The three tool inventories and preserved
external legal resources match their generated inputs. Regenerate inventories
and rebuild after dependency or legal-documentation changes. Mechanical
packaging checks do not resolve the legal release blockers below.

This migration relies on the confirmed Uber source and rights transfer and
authorization to replace or remove Uber-only license headers. The transfer does
not change the terms of material owned by others. Historical ASF/Uber
attribution is retained in `NOTICE`.

`LICENSE.txt` contains the unchanged canonical Apache-2.0 text followed by a
component appendix. `licenses/` supplies full non-Apache license texts and
upstream notice/reference documents. `NOTICE` contains attribution, not a
dependency catalog or legal analysis. Inclusion of a license or notice as
reference evidence does not claim that every component of the upstream project
is included here, or that an unresolved redistribution question is cleared.

## Copied or adapted source

### Google / Error Prone

Owner/attribution: Google Inc.; the Error Prone Authors where identified below;
Uber Technologies, Inc. for the retained modification notices.
License: **Apache-2.0**, reproduced at the start of `LICENSE.txt`.
Upstream: [google/error-prone](https://github.com/google/error-prone),
[Apache license](https://github.com/google/error-prone/blob/master/COPYING).

These five files preserve `Copyright 2014 Google Inc. All Rights Reserved.`;
the four dataflow files also preserve
`Modifications copyright (C) 2017 Uber Technologies, Inc.`:

- `nullaway/src/main/java/com/uber/nullaway/Nullness.java`
- `nullaway/src/main/java/com/uber/nullaway/dataflow/AccessPathNullnessAnalysis.java`
- `nullaway/src/main/java/com/uber/nullaway/dataflow/AccessPathNullnessPropagation.java`
- `nullaway/src/main/java/com/uber/nullaway/dataflow/DataFlow.java`
- `nullaway/src/main/java/com/uber/nullaway/dataflow/NullnessStore.java`

Their headers and comments identify Error Prone's nullness/dataflow
implementation as the origin; an exact import revision is not recorded in
those headers. They are adapted source, not merely an Error Prone dependency.

Two more files explicitly identify adapted Error Prone snippets:

| Concrete path | Evidence / upstream |
| --- | --- |
| `nullaway/src/main/java/com/uber/nullaway/ErrorBuilder.java` | `suppressibleNode` cites `com.google.errorprone.fixes.SuggestedFixes`; the comment does not pin an upstream revision. |
| `nullaway/src/main/java/com/uber/nullaway/NullabilityUtil.java` | Comments cite the `MethodOverrides` check and `MoreAnnotations`; the latter links to [revision `5f71110374e63f3c35b661f538295fa15b5c1db2`](https://github.com/google/error-prone/blob/5f71110374e63f3c35b661f538295fa15b5c1db2/check_api/src/main/java/com/google/errorprone/util/MoreAnnotations.java). That upstream file says `Copyright 2012 The Error Prone Authors.` and Apache-2.0. |

The appendix records that additional upstream copyright; the source retains
the provenance comments and existing third-party headers.

### Nima Karimipour scanners

Owner: **Nima Karimipour**, `Copyright (c) 2025 Nima Karimipour`.
License: **MIT**; full text in [licenses/MIT-Nima-Karimipour.txt](licenses/MIT-Nima-Karimipour.txt).
The authoritative evidence is each file's complete, matching MIT header:

- `nullaway/src/main/java/com/uber/nullaway/fixserialization/scanners/ExpressionToSymbolScanner.java`
- `nullaway/src/main/java/com/uber/nullaway/fixserialization/scanners/OriginLocation.java`
- `nullaway/src/main/java/com/uber/nullaway/fixserialization/scanners/OriginScanner.java`

The license copy reproduces the header text with Java comment delimiters
removed. No external origin URL is identified in these headers; no speculative
upstream project or transfer of these copyrights is asserted. Preserve the MIT
notice in source and in distributions containing substantial portions of it.

### Uber-only post-package header cleanup

The following Uber-owned files had redundant Uber-only MIT blocks immediately
after their Java package declarations. Under the user-confirmed transfer and
explicit cleanup instruction, those blocks were removed; each file retains its
single ASF header at the top. Google, mixed-ownership, and Nima Karimipour
notices were not removed.

| Concrete path under `nullaway/src/main/java/com/uber/nullaway/` | Former Uber-only notice |
| --- | --- |
| `handlers/MethodNameUtil.java` | Copyright (c) 2019 Uber Technologies, Inc. |
| `handlers/StreamNullabilityPropagator.java` | Copyright (c) 2019 Uber Technologies, Inc. |
| `handlers/StreamNullabilityPropagatorFactory.java` | Copyright (c) 2017 Uber Technologies, Inc. |
| `handlers/StubxCacheUtil.java` | Copyright (c) 2024 Uber Technologies, Inc. |
| `handlers/stream/MapLikeMethodRecord.java` | Copyright (c) 2017 Uber Technologies, Inc. |
| `handlers/stream/MapOrCollectMethodToFilterInstanceRecord.java` | Copyright (c) 2017 Uber Technologies, Inc. |
| `handlers/stream/StreamModelBuilder.java` | Copyright (c) 2017 Uber Technologies, Inc. |
| `handlers/stream/StreamTypeRecord.java` | Copyright (c) 2017 Uber Technologies, Inc. |

No separate Uber MIT license copy is needed for these removed blocks.
`scripts/update_license_headers.py` handles this placement when migrating Java
sources, including sources that already have an ASF header. It recognizes only
a complete Uber-owned MIT notice directly after the compilation unit's package
declaration, not license strings or unrelated body comments. The entire root
`licenses/` directory is excluded from migration even when tracked, preserving
upstream legal texts verbatim.

### Gradle sample code

- Path: `buildSrc/src/main/groovy/nullaway.java-test-conventions.gradle`.
- Origin: its comment says "Mostly taken from official Gradle sample" and links
  to `https://docs.gradle.org/current/samples/sample_jvm_multi_project_with_code_coverage.html`.
- Owner/reference: Gradle project authors; **Apache-2.0**. The original sample
  revision and a separate copyright notice are not given in the local comment.
- The original current-documentation URL returned 404 during this review. A
  versioned related sample is available in
  [Gradle 8.0.2](https://github.com/gradle/gradle/blob/7d6581558e226a580d91d399f7dfb9e3095c2b1d/subprojects/docs/src/samples/incubating/java/jvm-multi-project-with-code-coverage-standalone/groovy/buildSrc/src/main/groovy/myproject.java-conventions.gradle).
  It is corroborating provenance, **not proof of the exact copied revision**.
  The [Gradle release license](https://github.com/gradle/gradle/blob/7d6581558e226a580d91d399f7dfb9e3095c2b1d/LICENSE)
  includes Apache-2.0 and separate licenses for Gradle's bundled dependencies;
  those dependency licenses do not automatically apply to this sample snippet.

### Apache Pig helper

- Path: `jmh/src/main/java/com/uber/nullaway/jmh/NullawayJavac.java`, nested
  `JavaSourceFromString` class.
- Owner: The Apache Software Foundation; **Apache-2.0**.
- The local Javadoc links to
  [Apache Pig `JavaCompilerHelper.java`, revision `59ec4a326079c9f937a052194405415b1e3a2b06`, lines 42–58](https://github.com/apache/pig/blob/59ec4a326079c9f937a052194405415b1e3a2b06/src/org/apache/pig/impl/util/JavaCompilerHelper.java#L42-L58).
  The upstream file's ASF/Apache-2.0 header and the helper were checked.
- The full [upstream NOTICE.txt](https://github.com/apache/pig/blob/59ec4a326079c9f937a052194405415b1e3a2b06/NOTICE.txt)
  is preserved verbatim in [licenses/NOTICE-Apache-Pig.txt](licenses/NOTICE-Apache-Pig.txt).
  Root `NOTICE` carries the applicable Pig name/copyright/ASF attribution.
  Pig's notices for JavaCC, Jetty, Jline, and its other dependencies are not
  copied into root `NOTICE`: the helper does not incorporate those components.

## Adapted documentation

| Concrete paths | Owner / origin | License and evidence |
| --- | --- | --- |
| `CODE_OF_CONDUCT.md` | Contributor Covenant 1.4, Coraline Ada Ehmke and contributors | **CC-BY-4.0**. The document retains the adaptation credit and [version link](https://www.contributor-covenant.org/version/1/4/). NullAway changed the scope and enforcement/reporting language, including the project contact. The historical [upstream license at `519ee05a2a6c888129d5318db60893a8238f5c96`](https://github.com/ContributorCovenant/contributor_covenant/blob/519ee05a2a6c888129d5318db60893a8238f5c96/LICENSE.md) is preserved verbatim in [licenses/CC-BY-4.0.md](licenses/CC-BY-4.0.md). Do not infer the 1.4 text's license from the current site's software license. |
| `CONTRIBUTING.md`; `.github/PULL_REQUEST_TEMPLATE.md` | JabRef Authors; the two AI disclosure examples explicitly cite the [JabRef AI Usage Policy](https://github.com/JabRef/jabref/blob/main/AI_USAGE_POLICY.md) | **MIT**. The two examples match the upstream policy at review. [licenses/MIT-JabRef.txt](licenses/MIT-JabRef.txt) preserves the [upstream license at `d625ae6ba7e52bbaf3286baf8842bc99ad32aaee`](https://github.com/JabRef/jabref/blob/d625ae6ba7e52bbaf3286baf8842bc99ad32aaee/LICENSE), including `Copyright © 2003-2026 JabRef Authors`. This pins the verified reference, not the unrecorded original copying revision. Only the examples are inventoried as copied material, not the entire JabRef policy. |

The new ASF headers on these local documents do not erase the recorded upstream
terms on the incorporated text. Attribution and license details are supplied in
`LICENSE.txt` and this inventory without rewriting the documents.

## Checked-in binaries and generated models

### Gradle wrapper

| Concrete path | Owner / licensing evidence |
| --- | --- |
| `gradlew` | `Copyright © 2015 the original authors.`; Apache-2.0 header and SPDX identifier. The script references Gradle's Unix start-script template at revision `3d91ce3b8caaf77ad09f381f43615b715b53f72c`. |
| `gradlew.bat` | `Copyright 2015 the original author or authors.`; Apache-2.0 header and SPDX identifier. |
| `gradle/wrapper/gradle-wrapper.jar` | Manifest: `Implementation-Title: Gradle Wrapper`, vendor `Gradle, Inc.`, `SPDX-License-Identifier: Apache-2.0`. Embedded `META-INF/LICENSE` was inspected; no `NOTICE` entry was found. |
| `gradle/wrapper/gradle-wrapper.properties` | Configures `gradle-9.9.2-bin.zip` and a distribution SHA-256. This establishes the requested download version, **not the provenance of the checked-in wrapper JAR**. |

The checked-in JAR's SHA-256 is
`238e777fcddd7e34f9708186085def2abd6e08e658505b38718d79d74c21abd5`.
It matches the `wrapperChecksum` for **Gradle 9.8.0** in the
[Gradle release API](https://services.gradle.org/versions/all), the
[published 9.8.0 wrapper checksum](https://services.gradle.org/distributions/gradle-9.8.0-wrapper.jar.sha256),
and the independently downloaded
[upstream 9.8.0 wrapper JAR](https://github.com/gradle/gradle/blob/v9.8.0/gradle/wrapper/gradle-wrapper.jar).
The configured runtime is **Gradle 9.9.2**. Its distribution SHA-256,
`971fcd7150ca4ba04852c0b2ca0d2d0ab9468e14b03473eab19528809914c76b`,
matches the release API; that release's wrapper checksum is
`621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8`.
The checked-in wrapper matches known 9.8.0 bytes, not the 9.9.2 wrapper.
Wrapper and runtime versions can differ, and shared checksums do not identify
a unique original download event.

[licenses/NOTICE-Gradle.txt](licenses/NOTICE-Gradle.txt) is an unchanged copy of
[Gradle 9.9.2's distribution NOTICE](https://github.com/gradle/gradle/blob/53873705aa44e5f145f335eefd2a254f2adff009/packaging/distributions-full/src/toplevel/NOTICE).
It is reference evidence, not a claim that the checked-in JAR is version 9.9.2,
and not an inventory of that JAR's contents. The Gradle ZIP and its full runtime
are downloaded tools, not tracked files. If a release bundles them, review that
specific distribution's entire license/notice set separately.

### JSpecify JDK model

- Binary path: `nullaway/src/main/resources/jspecify-jdk.astubx`.
- Local provenance: `jdk-javac-plugin/README.md`,
  `jdk-javac-plugin/regenerate-jspecify-jdk.sh`, and the serializer/generator
  modules `jdk-javac-plugin/`, `jdk-annotations/astubx-generator/`, and
  `jdk-annotations/astubx-generator-cli/`.
- The regeneration script pins
  [jspecify/jdk revision `97c11a79c590cf8bc3713b19ff461f045dbc8309`](https://github.com/jspecify/jdk/tree/97c11a79c590cf8bc3713b19ff461f045dbc8309),
  builds the JDK with the serializer, and converts the resulting JSON to astubx.
  It was inspected, **not executed**; the pin alone does not prove this is the
  revision used to create the currently checked-in binary.
- Source owners: Oracle and/or its affiliates and other OpenJDK/JSpecify JDK
  contributors, as identified in individual source files. For example, the
  pinned [`java/lang/String.java`](https://github.com/jspecify/jdk/blob/97c11a79c590cf8bc3713b19ff461f045dbc8309/src/java.base/share/classes/java/lang/String.java)
  says `Copyright (c) 1994, 2026, Oracle and/or its affiliates. All rights reserved.`
  and GPLv2 only with the Classpath exception.
- Source license evidence: the pinned root `LICENSE` is **GPLv2 plus the
  Classpath exception for expressly designated files**, not Apache-2.0.
  It is preserved verbatim in
  [licenses/GPL-2.0-with-classpath-exception-JSpecify-JDK.txt](licenses/GPL-2.0-with-classpath-exception-JSpecify-JDK.txt).
  The pinned `ADDITIONAL_LICENSE_INFO` is preserved in
  [licenses/JSpecify-JDK-ADDITIONAL_LICENSE_INFO.txt](licenses/JSpecify-JDK-ADDITIONAL_LICENSE_INFO.txt).
  The exception is not a blanket relicense of source or generated data.
- **Open release review:** establish the binary's actual inputs, which source
  declarations/annotations are represented, and whether/how copyright, source
  availability, exception, attribution, and ASF release-policy obligations apply
  to the generated data. No legal conclusion that the model is Apache-2.0,
  unrestricted metadata, or cleared by the Classpath exception is made here.
  The separate Maven dependency `org.jspecify:jspecify` is not this JDK fork.

### Android JarInfer models

The four concrete binary paths are:

- `jar-infer/android-jarinfer-models-sdk28/src/main/resources/jarinfer.astubx`
- `jar-infer/android-jarinfer-models-sdk29/src/main/resources/jarinfer.astubx`
- `jar-infer/android-jarinfer-models-sdk30/src/main/resources/jarinfer.astubx`
- `jar-infer/android-jarinfer-models-sdk31/src/main/resources/jarinfer.astubx`

Local evidence: `RELEASING.md` describes obtaining AOSP framework intermediates;
`jar-infer/scripts/android-jar.py` selects framework class JARs using an Android
SDK stubs JAR and runs JarInfer; `jar-infer/scripts/android-jar.conf.template`
shows those input locations and the output resource path. These files describe
the process but do not pin all four binaries to exact AOSP revisions, input
hashes, or component-specific notices.

Upstream: [Android Open Source Project](https://source.android.com/), Google and
other AOSP component copyright holders. AOSP's
[licensing guidance](https://source.android.com/docs/setup/about/licenses)
describes Apache-2.0 as the preferred license with exceptions. That project-level
statement is **not proof that all analyzed input classes, or the generated
models, have a single license**. Review the actual per-file/component terms and
model contents before release; obtain missing inputs and provenance from the
model producers. No blanket copyright or licensing exemption is inferred merely
because a model was generated. The SDK 28–31 labels identify target API levels,
not complete build provenance. No AOSP source or SDK JAR is tracked here.

### Other binary assets

`sample-app/src/main/res/mipmap-xxhdpi/ic_launcher.png` and
`sample-app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png` are tracked sample
launcher images without adjacent provenance/license notices identified by this
review. They may be generated template assets, but that origin was not verified.
Record their creator/template source and applicable terms, or replace them with
verified project-owned assets, before including them in a release. No ownership
or license is invented from their filenames or the sample's source headers.

### Binary identification record

These SHA-256 values identify the reviewed model bytes; they are not proofs of
origin or grants of permission.

| Resource | SHA-256 |
| --- | --- |
| Android SDK 28 model, path above | `a2991e14e95060a31114fe47c64d87dbb2dcd1755bda83ad9bcb0a9b163da8f4` |
| Android SDK 29 model, path above | `b30633c260b81b76f00de46c1770982ac0ad8d9dc820317fbceb3fc096f92d10` |
| Android SDK 30 model, path above | `344c45367e14efce4a804d42fd5bfda18e1e5469cf8c6531f9c205d75d0651c4` |
| Android SDK 31 model, path above | `7d9da00133b597b470d641233e12ddcb618fa3b9982b6706c4d96592076153e0` |
| JSpecify JDK model, path above | `5ad556b75fbb3b25fcb00396394a5bebfdb2ede69e9d70150d38184602ed0a55` |

## Dependencies and shaded binary distribution scope

A declared Maven dependency is not automatically vendored source or a component
of a source distribution. Conversely, classes copied into a fat/shaded JAR are
redistributed components, even when there are no dependency sources in Git.
`compileOnly`, annotation processors, test dependencies, build plugins, downloaded
JDK/SDK/Gradle tools, and external CI checkouts must not all be listed as if they
were bundled into NullAway. Packaging, not just declaration, determines the
artifact-specific review scope.

### Verified resolved Shadow inventories

These generated files were read, and each byte-matches the inventory embedded
at `META-INF/dependency-licenses/DEPENDENCIES.txt` in the corresponding built
JAR. The external original legal resources listed below also byte-match their
preserved entries in those JARs:

| Resolved inventory | Built artifact |
| --- | --- |
| `jar-infer/jar-infer-cli/build/dependency-licenses/DEPENDENCIES.txt` | `jar-infer/jar-infer-cli/build/libs/jar-infer-cli.jar` |
| `jdk-annotations/astubx-generator-cli/build/dependency-licenses/DEPENDENCIES.txt` | `jdk-annotations/astubx-generator-cli/build/libs/astubx-generator-cli.jar` |
| `jdk-javac-plugin/build/dependency-licenses/DEPENDENCIES.txt` | `jdk-javac-plugin/build/libs/jdk-javac-plugin-all.jar` |

The following are **resolved selections**, not guesses from the version catalog.
"JDK tools" means both the astubx generator CLI and the javac plugin above;
"—" means absent from that resolved inventory.

| Maven component / owner | JarInfer CLI | JDK tools | License / collected text |
| --- | --- | --- | --- |
| `com.google.code.gson:gson` / Google and contributors | `2.14.0` | `2.15.0` | Apache-2.0; shared full text below. |
| `com.google.errorprone:error_prone_annotations` / Error Prone Authors | `2.50.0` | `2.50.0` | Apache-2.0; shared full text below. |
| `com.google.guava:guava` / Google and contributors | `33.7.2-jre` | `31.1-jre` | Apache-2.0; preserved in the newer JAR, shared fallback for the older JAR. |
| `com.google.guava:failureaccess` / Google and contributors | `1.0.3` | `1.0.1` | Apache-2.0; preserved in the newer JAR, shared fallback for the older JAR. |
| `com.google.guava:listenablefuture` / Google and contributors | `9999.0-empty-to-avoid-conflict-with-guava` | Same | Empty conflict-avoidance artifact; Apache-2.0 project terms, no implementation classes. |
| `com.google.j2objc:j2objc-annotations` / Google | `3.1` | `1.3` | Apache-2.0; shared full text below. |
| `com.ibm.wala:com.ibm.wala.core`, `com.ibm.wala:com.ibm.wala.shrike`, `com.ibm.wala:com.ibm.wala.util` / IBM and WALA contributors | `1.9.0` each | — | [EPL-2.0 release license](licenses/EPL-2.0-WALA.txt); legacy EPL-1.0 headers discussed below. |
| `commons-cli:commons-cli` / ASF | `1.11.0` | — | Apache-2.0; original `LICENSE.txt` and `NOTICE.txt` preserved. |
| `commons-io:commons-io` / ASF | `2.22.0` | — | Apache-2.0; original `LICENSE.txt` and `NOTICE.txt` preserved. |
| `org.jctools:jctools-core` / JCTools contributors | `4.0.7` | — | [Apache-2.0](licenses/Apache-2.0-JCTools.txt), copied from the selected upstream release. |
| `org.json:json` / JSON-java contributors | `20260814` | — | [Public Domain declaration](licenses/Public-Domain-JSON-java.txt), verified against the selected release's upstream `LICENSE`. |
| `org.jspecify:jspecify` / JSpecify Authors | `1.0.1` | `1.0.1` | Apache-2.0; shared full text below. This is the annotation library, not the JDK model source. |
| `org.ow2.asm:asm`, `org.ow2.asm:asm-tree` / INRIA, France Telecom and ASM contributors | `9.11.1` each | — | [BSD-3-Clause](licenses/BSD-3-Clause-ASM.txt). |
| `com.google.code.findbugs:jsr305` / JSR-305 contributors; Brian Goetz for concurrency annotations | — | `3.0.2` | Apache-2.0 POM declaration **plus CC-BY-2.5 source notices** for the four concurrency annotations; see below. |
| `org.checkerframework:checker-qual` / Checker Framework developers | — | `3.12.0` | [MIT](licenses/MIT-Checker-Qual.txt), copied verbatim from the preserved JAR resource. |

The inventories also include first-party project artifacts: JarInfer includes
`jar-infer-lib` and `library-model-generator`; the generator CLI includes
`astubx-generator`, `jdk-javac-plugin`, and `library-model-generator`; the javac
plugin includes `library-model-generator`. Their extracted project notices do
not represent additional third-party components. Ant, AssertJ, and JUnit are
not in these resolved Shadow inventories.

### Preserved resources and supplemental full texts

Under each module's `build/dependency-licenses/`, original resources are arranged
as `<group>/<artifact-version.jar>/<original-resource-path>` and packaged under
`META-INF/dependency-licenses/`. The external resources actually present are:

- JarInfer: `com.google.guava/guava-33.7.2-jre.jar/META-INF/LICENSE`,
  `com.google.guava/failureaccess-1.0.3.jar/META-INF/LICENSE`, and both
  `META-INF/LICENSE.txt` and `META-INF/NOTICE.txt` under
  `commons-cli/commons-cli-1.11.0.jar/` and
  `commons-io/commons-io-2.22.0.jar/`.
- Both JDK tools:
  `org.checkerframework/checker-qual-3.12.0.jar/META-INF/LICENSE.txt`.

The Commons license texts contain Apache-2.0, with no additional component
license appendix. Their exact notices are also copied to
[licenses/NOTICE-Commons-CLI.txt](licenses/NOTICE-Commons-CLI.txt) and
[licenses/NOTICE-Commons-IO.txt](licenses/NOTICE-Commons-IO.txt), retaining the
ASF copyrights `2002-2025` and `2002-2026`, respectively.

The other selected artifacts have no license/notice text in those extracted
resource directories. That absence is not a license exemption. The selected
Gson, Error Prone annotations, J2ObjC annotations, JSpecify, and JSR-305 POMs
identify Apache-2.0; Guava `31.1-jre` inherits Apache-2.0 from
`guava-parent:31.1-jre`. Failureaccess `1.0.1` and the empty listenablefuture
artifact inherit it from `guava-parent:26.0-android`. The latter JAR was also
checked to contain no implementation classes.
[licenses/Apache-2.0-bundled.txt](licenses/Apache-2.0-bundled.txt) supplies a shared
full text for these Apache-licensed components, copied verbatim from the built
JarInfer JAR's preserved Guava license. The same terms are at the start of root
`LICENSE.txt`. J2ObjC sources retain Google copyright, including `Copyright 2012
Google Inc. All Rights Reserved.`; JSpecify's `Nullable.java` retains `Copyright
2018-2020 The JSpecify Authors.` These annotations are not OpenJDK source.

JCTools `4.0.7`, selected through WALA, also has no extracted legal resource.
Its POM and [release LICENSE](https://github.com/JCTools/JCTools/blob/v4.0.7/LICENSE)
identify Apache-2.0; the full original text is preserved in
[licenses/Apache-2.0-JCTools.txt](licenses/Apache-2.0-JCTools.txt). The selected
source JAR's leading license headers identify Apache-2.0, and the upstream
release has no separate NOTICE file.

JSR-305 requires more than its POM label: the selected
[`jsr305-3.0.2-sources.jar`](https://repo.maven.apache.org/maven2/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2-sources.jar)
has matching `Copyright (c) 2005 Brian Goetz` / **CC-BY-2.5** notices in
`javax/annotation/concurrent/GuardedBy.java`, `Immutable.java`,
`NotThreadSafe.java`, and `ThreadSafe.java`. The complete original header is
preserved in [licenses/NOTICE-JSR305.txt](licenses/NOTICE-JSR305.txt), including
its `http://www.jcip.net` origin and license URL. The full legal code is in
[licenses/CC-BY-2.5.txt](licenses/CC-BY-2.5.txt), copied verbatim from the
[SPDX license text](https://github.com/spdx/license-list-data/blob/main/text/CC-BY-2.5.txt)
and checked against the [CC legal code](https://creativecommons.org/licenses/by/2.5/legalcode).
This records the upstream terms, not a relicense under Apache-2.0 or CC-BY-4.0.

ASM's manifest/POM identifies BSD-3-Clause and
[its full upstream text](https://asm.ow2.io/LICENSE.txt) is already included.
WALA's selected POMs and
[release root license](https://github.com/wala/WALA/blob/v1.9.0/LICENSE)
identify EPL-2.0, already included. Historical source headers such as
[`IClass.java`](https://github.com/wala/WALA/blob/v1.9.0/core/src/main/java/com/ibm/wala/classLoader/IClass.java)
still reference EPL-1.0 and IBM copyright. The referenced full
[EPL-1.0 text](licenses/EPL-1.0.txt) is also supplied, copied verbatim from
[SPDX](https://github.com/spdx/license-list-data/blob/main/text/EPL-1.0.txt).
WALA's licensing history, applicable source-access obligations, and release-policy
review remain legal questions, not unknown dependency selection or missing
license-text tasks.

For JSON-java, the selected POM and
[release `20260814` LICENSE](https://github.com/stleary/JSON-java/blob/20260814/LICENSE)
both identify Public Domain; the latter is reproduced verbatim. Do not substitute
the differently worded license of older JSON-java releases.

Selected POMs and source JARs were checked through
[Maven Central](https://repo.maven.apache.org/maven2/) using each coordinate's
`<group path>/<artifact>/<version>/<artifact>-<version>.pom` or `-sources.jar`.
`gradle/libs.versions.toml` declares WALA `1.9.0`, Guava `31.1-jre`,
`guava-latest` `33.7.2-jre`, Gson `2.15.0`, and Error Prone `2.53.0`.
The table records the selected tool runtimes, including their transitive Gson
and Error Prone annotation versions, rather than treating catalog declarations
as resolved inventories. WALA's EPL-2.0 license, JSON-java's public-domain text,
and Gradle's distribution notice match the stored copies after line-ending
normalization. Final archive verification and legal release approval are distinct.

The main `nullaway/build.gradle` does **not** apply Shadow. Its ordinary runtime
relationships include `org.checkerframework:dataflow-nullaway`, Guava, and the
JSpecify annotation API; Error Prone and several annotations are compile-only.
Do not claim those libraries are embedded in the main NullAway JAR based solely
on these dependency declarations. The main JAR's own compiled scanner code and
`jspecify-jdk.astubx` resource still require the notices/model review above.
Dependencies' own repackaging (for example, the `dataflow-nullaway` artifact), or
a downstream aggregate distribution that copies dependency JARs, needs its own
content and license review.

Common Gradle `Jar` packaging copies `LICENSE.txt`, `NOTICE`, `THIRD_PARTY.md`,
and `licenses/` under `META-INF`; Shadow also preserves original dependency
legal resources in artifact-specific directories. The matching embedded
inventories establish the resolved build inputs, not a certification that every
class/resource and legal obligation has been audited. `scripts/check_jar_licenses.py`
checks the project legal files and preserved dependency texts byte-for-byte,
including detection of duplicates and dependency/project notice collisions.
Rebuild the artifacts before running it after licensing-documentation changes.

## Build-only benchmark archive

`jmh/build/libs/*-jmh.jar` is a development benchmark fat JAR, not a configured
Maven publication. Its `jmhRuntimeClasspath` also includes the JMH harness,
benchmark/test tooling, Error Prone and their transitives. Do not infer its
contents or licensing from the three published/tool Shadow inventories above.

`collectJmhDependencyLicenses` records its actual resolved inputs in
`jmh/build/jmh-dependency-licenses/DEPENDENCIES.txt` and preserves their original
legal resources under `META-INF/dependency-licenses/` in the benchmark archive.
The archive checker verifies these copies too. In particular, JMH is
[GPLv2 with the Classpath exception](https://github.com/openjdk/jmh/blob/1.37/LICENSE),
not Apache-2.0. This benchmark archive needs its own full binary-release review
if it is ever distributed; it is not covered by approval of a NullAway Maven JAR.

## Policy and automation references

- [ASF source-header and copyright policy](https://www.apache.org/legal/src-headers.html)
- [ASF distribution licensing guidance](https://www.apache.org/legal/release-policy.html#licensing)
- [Apache RAT](https://creadur.apache.org/rat/)
- [Spark LICENSE layout](https://github.com/apache/spark/blob/master/LICENSE)
- [Spark RAT check](https://github.com/apache/spark/blob/master/dev/check-license)

NullAway's CI uses `scripts/check_licenses.py` and the documented exclusions in
`config/license-exclusions.txt`. Apache RAT checks license recognition and
approval, while the migration script checks supported first-party header styles.
The separate archive checker verifies legal resources in built JARs. These are
mechanical checks, not ownership verification or resolution of the release
questions below. See `CONTRIBUTING.md` for commands and `RELEASING.md` for the
artifact review checklist.

## Outstanding release review

Before describing a source or binary release as fully reviewed:

1. Establish the JSpecify JDK model's actual provenance and the applicable terms
   for the generated data; resolve the OpenJDK/GPL/Classpath and ASF-policy
   questions with the project's release/legal reviewers. Shipping license text
   alone does not discharge any other applicable obligations.
2. Obtain exact AOSP/SDK input revisions, notices, and generation records for all
   four Android models; determine the terms applicable to the included data.
3. Complete WALA EPL/source-access and JSR-305 CC-BY-2.5 attribution/release-policy
   review. Their selected versions, source references, and full license texts
   are recorded above; collection of those texts is not legal approval.
4. Verify the sample launcher images' origin and permissions. If necessary,
   recover the exact Gradle sample and copied Error Prone snippet revisions to
   close the unpinned provenance references noted above.
5. Run `python scripts/check_jar_licenses.py` after rebuilding with the latest
   legal documentation. Inspect project legal files under `META-INF`, supplemental
   texts under `META-INF/licenses/`, and original dependency notices/inventories
   under `META-INF/dependency-licenses/`. Keep the final resolved inventories with
   the release and compare them to the selections above if dependencies change.
6. Confirm the source archive includes `LICENSE.txt`, `NOTICE`, `licenses/`, and
   this inventory. Source-model provenance and redistribution questions remain
   **release blockers** even when the archives pass mechanical packaging checks.
