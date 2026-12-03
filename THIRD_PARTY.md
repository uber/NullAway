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

# Source provenance and release review

In Git, root `LICENSE.txt` is the canonical Apache-2.0 project license; root
`NOTICE` contains only ASF/Uber project attribution. In a source archive, root
`LICENSE.txt` covers the complete source distribution, while the generated
`LICENSE-project.txt` preserves the canonical project-only license. Renderers
prefer root `LICENSE-project.txt` when present, otherwise root `LICENSE.txt`,
then add only the material applicable to their scope. Thus binaries rebuilt
from extracted source do not inherit documentation-only CC-BY/MIT terms.
`LICENSE-project.txt` is an archive-generated file, not another checked-in copy.
Third-party material keeps its own terms; the ASF/Uber migration does not
transfer other owners' rights.

Licensing follows [JMeter's source/binary separation](https://github.com/apache/jmeter/blob/master/src/licenses/build.gradle.kts),
using `GatherLicenseTask` and `Apache2LicenseRenderer` from
`com.github.vlsi.gradle:stage-vote-release-plugin:3.0.2`:

- Root `renderLicenseForSource` / `sourceLicenseDir` generates `build/licenses/source`
  for the tracked source distribution, including the copied material below.
- Module `gatherProjectLicenses` / `renderProjectLicense` / `projectLicenseDir`
  generates `build/licenses/project` for that module's own code and incorporated
  source, without adding its external runtime dependencies.
- Module `gatherBinaryLicenses` / `renderLicenseForBinary` / `binaryLicenseDir`
  generates `build/licenses/binary` for the resolved packaged classpath and source
  contributions of the actual project component graph. Ordinary JARs do not
  become fat JARs merely by declaring runtime dependencies.

Release JARs package only their applicable generated legal tree under
`META-INF/`, not this document or the repository-wide `licenses/` tree. Generated
binary output is the dependency inventory; this document is not a frozen runtime
catalog. Build-only, test and compile-only dependencies are not automatically
redistributed. See [RELEASING.md](RELEASING.md) for artifact review.

## Source inclusion manifest

These synthetic IDs identify incorporated material, not published Maven
artifacts. Most use the neutral group `local.nullaway.source` to avoid empty-group
normalization without implying ASF ownership. Pig alone uses
`org.apache.pig.source`: the renderer infers ASF origin from `org.apache` groups,
which correctly reflects Pig's origin.
Paths in the last column are relative to `licenses/source/`. Apache-2.0 material
uses the canonical license; only applicable notices are copied. Project scope
is `nullaway` for Error Prone/Nima, `jmh` for Pig, and source-distribution-only
for the remaining entries. Binary source contributions follow included projects,
not every entry in this source manifest.

| Material ID | Incorporated material / terms | Local legal input |
| --- | --- | --- |
| `local.nullaway.source:error-prone-derived:2014` | Google/Error Prone adaptations; Apache-2.0 | `error-prone-derived/NOTICE` |
| `local.nullaway.source:nima-scanners:2025` | Nima Karimipour's scanners; MIT | `nima-scanners/LICENSE` |
| `org.apache.pig.source:pig-helper:59ec4a3` | Apache Pig helper; Apache-2.0 | `pig-helper/NOTICE` |
| `local.nullaway.source:jabref-examples:2026` | JabRef AI disclosure examples; MIT | `jabref-examples/LICENSE` |
| `local.nullaway.source:contributor-covenant:1.4` | Adapted Contributor Covenant; CC-BY-4.0 | `contributor-covenant/LICENSE` |
| `local.nullaway.source:gradle-wrapper:9.8.0` | Checked-in Gradle wrapper scripts/JAR; Apache-2.0 | No duplicate Apache license |
| `local.nullaway.source:gradle-sample:unversioned` | Gradle code-coverage sample adaptation; Apache-2.0 | No duplicate Apache license |

### Source evidence and remaining provenance questions

- **Error Prone:** `Nullness.java` and `dataflow/{AccessPathNullnessAnalysis,
  AccessPathNullnessPropagation,DataFlow,NullnessStore}.java` under
  `nullaway/src/main/java/com/uber/nullaway/` retain Google's 2014 copyright;
  the dataflow files retain Uber's 2017 modification credit. `ErrorBuilder.java`
  cites `SuggestedFixes`; `NullabilityUtil.java` cites `MethodOverrides` and
  [MoreAnnotations at `5f71110374e63f3c35b661f538295fa15b5c1db2`](https://github.com/google/error-prone/blob/5f71110374e63f3c35b661f538295fa15b5c1db2/check_api/src/main/java/com/google/errorprone/util/MoreAnnotations.java)
  (2012 Error Prone Authors). Preserve those comments and notices. Except for
  the linked snippet, exact import revisions remain unrecorded; `2014` is an
  attribution identifier, not a claimed upstream release.
  [Upstream license](https://github.com/google/error-prone/blob/master/COPYING).
- **Nima:** `ExpressionToSymbolScanner.java`, `OriginLocation.java`, and
  `OriginScanner.java` under `nullaway/src/main/java/com/uber/nullaway/fixserialization/scanners/`
  retain matching MIT headers, copyright 2025 Nima Karimipour. The local license
  reproduces those terms without Java comment delimiters. The headers identify
  no external origin URL; no upstream repository or rights transfer is assumed.
- **Pig:** `JavaSourceFromString` in `jmh/src/main/java/com/uber/nullaway/jmh/NullawayJavac.java`
  cites [the helper at `59ec4a326079c9f937a052194405415b1e3a2b06`](https://github.com/apache/pig/blob/59ec4a326079c9f937a052194405415b1e3a2b06/src/org/apache/pig/impl/util/JavaCompilerHelper.java#L42-L58).
  The local notice retains only the applicable name, copyright and ASF credit
  from [that revision's NOTICE](https://github.com/apache/pig/blob/59ec4a326079c9f937a052194405415b1e3a2b06/NOTICE.txt),
  not notices for Pig dependencies absent from this helper.
- **JabRef:** the two examples in `CONTRIBUTING.md` and
  `.github/PULL_REQUEST_TEMPLATE.md` cite the [AI usage policy](https://github.com/JabRef/jabref/blob/main/AI_USAGE_POLICY.md).
  The retained [MIT license at `d625ae6ba7e52bbaf3286baf8842bc99ad32aaee`](https://github.com/JabRef/jabref/blob/d625ae6ba7e52bbaf3286baf8842bc99ad32aaee/LICENSE)
  credits the 2003–2026 JabRef Authors. This pins the reviewed reference, not
  the unrecorded original copying revision.
- **Contributor Covenant:** `CODE_OF_CONDUCT.md` credits
  [version 1.4](https://www.contributor-covenant.org/version/1/4/), with adapted
  scope and enforcement/contact language. The retained
  [historical CC-BY-4.0 license](https://github.com/ContributorCovenant/contributor_covenant/blob/519ee05a2a6c888129d5318db60893a8238f5c96/LICENSE.md)
  applies to that text; do not infer its terms from the current site's software license.
- **Gradle:** `buildSrc/src/main/groovy/nullaway.java-test-conventions.gradle`
  cites an official coverage sample but no exact revision. The
  [Gradle 8.0.2 sample](https://github.com/gradle/gradle/blob/7d6581558e226a580d91d399f7dfb9e3095c2b1d/subprojects/docs/src/samples/incubating/java/jvm-multi-project-with-code-coverage-standalone/groovy/buildSrc/src/main/groovy/myproject.java-conventions.gradle)
  corroborates provenance, not the original import revision. Wrapper scripts
  retain their original-author notices. The checked-in wrapper JAR's SHA-256
  `238e777fcddd7e34f9708186085def2abd6e08e658505b38718d79d74c21abd5`
  matches the [published 9.8.0 checksum](https://services.gradle.org/distributions/gradle-9.8.0-wrapper.jar.sha256);
  the configured download version does not identify the checked-in JAR.
  The wrapper's Apache-2.0 terms do not incorporate the full downloaded Gradle
  distribution or its dependency notices into this source release.

## Generated model data: unresolved redistribution review

These remain **release blockers**, not license conclusions that can be resolved
by copying more license texts:

- `nullaway/src/main/resources/jspecify-jdk.astubx`: the regeneration script
  pins [jspecify/jdk `97c11a79c590cf8bc3713b19ff461f045dbc8309`](https://github.com/jspecify/jdk/tree/97c11a79c590cf8bc3713b19ff461f045dbc8309),
  but that pin does not establish the actual checked-in model's inputs. Review
  the pinned [LICENSE](https://github.com/jspecify/jdk/blob/97c11a79c590cf8bc3713b19ff461f045dbc8309/LICENSE),
  [ADDITIONAL_LICENSE_INFO](https://github.com/jspecify/jdk/blob/97c11a79c590cf8bc3713b19ff461f045dbc8309/ADDITIONAL_LICENSE_INFO),
  and per-file Oracle/OpenJDK/contributor notices. Determine how GPLv2,
  source availability and the designated Classpath exception apply, if at all,
  to the actual generated data. The exception is not a blanket relicense.
  `org.jspecify:jspecify`, the annotation library, is a different component.
- `jar-infer/android-jarinfer-models-sdk{28,29,30,31}/src/main/resources/jarinfer.astubx`:
  obtain exact AOSP/SDK revisions, input hashes, generation records and applicable
  per-component notices from the producers. `jar-infer/scripts/android-jar.py`
  documents a process, not the provenance of these four resources.
  [AOSP licensing guidance](https://source.android.com/docs/setup/about/licenses)
  is not proof that every input or generated model has the same terms.

The following SHA-256 values identify reviewed bytes, not permission or origin:

| Model | SHA-256 |
| --- | --- |
| JSpecify JDK | `5ad556b75fbb3b25fcb00396394a5bebfdb2ede69e9d70150d38184602ed0a55` |
| Android SDK 28 | `a2991e14e95060a31114fe47c64d87dbb2dcd1755bda83ad9bcb0a9b163da8f4` |
| Android SDK 29 | `b30633c260b81b76f00de46c1770982ac0ad8d9dc820317fbceb3fc096f92d10` |
| Android SDK 30 | `344c45367e14efce4a804d42fd5bfda18e1e5469cf8c6531f9c205d75d0651c4` |
| Android SDK 31 | `7d9da00133b597b470d641233e12ddcb618fa3b9982b6706c4d96592076153e0` |

Also establish the origin/permissions of `ic_launcher.png` and
`ic_launcher_round.png` in `sample-app/src/main/res/mipmap-xxhdpi/` before
redistribution; template origin has not been verified.

## Binary exceptions and release policy

[Versioned exceptions](licenses/exceptions/README.md) supply missing or incomplete
legal resources and correct detected metadata. The canonical project license
covers Apache-2.0 without redundant copies; plugin 3.0.2 cannot supply EPL-2.0 text, so WALA 1.9.0 has one shared upstream
license copy. JSON-java's `Public Domain` label is incorrectly normalized to CC0;
the exact-version override restores the original Public Domain declaration,
not a CC0 relicense. Dependency upgrades require fresh gathering and review;
a successful rendering is not legal approval.

For any binary incorporating WALA, review the selected release's
[EPL-2.0 license](https://github.com/wala/WALA/blob/v1.9.0/LICENSE),
[legacy EPL-1.0 source headers](https://github.com/wala/WALA/blob/v1.9.0/core/src/main/java/com/ibm/wala/classLoader/IClass.java),
and applicable source-access obligations. JSR-305's CC-BY-2.5 source attributions
also require release-policy review despite its Apache-2.0 POM label.

The development-only `jmh/*-jmh.jar` fat benchmark is not a configured Maven or
source-release binary. It is excluded from release-license generation and
packaging; the archive checker skips it by default and rejects an explicit check
as `not covered by release licensing`. No benchmark-only exception texts are
maintained. JMH's thin/source JARs still receive their own-source Pig licensing.
Before any future fat-benchmark distribution, wire its packaged dependency graph
through binary gathering, supply missing legal resources, and complete review,
including [JMH's GPLv2/Classpath terms](https://github.com/openjdk/jmh/blob/1.37/LICENSE).
Neither release checks nor the thin/source JARs' legal files establish compliance
for the fat benchmark.

Consult [ASF distribution licensing policy](https://www.apache.org/legal/release-policy.html#licensing)
and [source-header guidance](https://www.apache.org/legal/src-headers.html).
Preserve upstream notices, resolve the open provenance/model questions with
release/legal reviewers, and review the actual source and binary archives.
