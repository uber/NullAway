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

Contributing to NullAway
=======================

Apache NullAway welcomes contributions of all kinds and sizes. This includes everything from simple bug reports to large features.

Workflow
--------

We love GitHub issues!

For small feature requests, an issue first proposing it for discussion or demo implementation in a PR suffice.

For big features, please open an issue so that we can agree on the direction, and hopefully avoid investing a lot of time on a feature that might need reworking.

Small pull requests for things like typos, bug fixes, etc are always welcome.

Reporting bugs
--------------

Before filing, search [existing issues, including closed ones](https://github.com/uber/NullAway/issues?q=is%3Aissue). The web UI provides a [bug report form](https://github.com/uber/NullAway/issues/new?template=bug_report.yml). Issues created through `gh` or an API do not automatically inherit the form's required fields or labels, so include these sections in the issue body:


* `### Kind of problem`: false positive, false negative, crash, or other. Before reporting a false negative, confirm the affected code is in scope for your configuration (`AnnotatedPackages` or `OnlyNullMarked`/`@NullMarked`). Check [Deliberate unsoundness](https://github.com/uber/NullAway/wiki/Deliberate-Unsoundness) for errors intentionally not reported and [Error messages](https://github.com/uber/NullAway/wiki/Error-Messages) for diagnostic explanations.
* `### Minimal reproducer`: a small Java sample or test case with imports and nullness annotations, or a small reproducer repository with the command to run it. Compile the sample again after the last edit. Name any third-party library needed and its version. If you cannot reduce the code, include the method around the reported line and say so. If the problem does not depend on code, give the build command that shows it.
* `### Actual behavior`: diagnostics or a stack trace as text, not screenshots. For a false negative, write "no error reported"; for other problems, describe what happens.
* `### Expected behavior`: which diagnostics should or should not appear, and on which expressions, for example "no error on `x.foo()`". For a crash, write "no crash". Link the relevant JSpecify specification or NullAway documentation section when applicable.
* `### NullAway configuration`: compiler options, especially JSpecifyMode, AnnotatedPackages or OnlyNullMarked, custom nullness annotations, and library models if used. See [Configuration](https://github.com/uber/NullAway/wiki/Configuration) for the options. Remove secrets and unrelated build configuration; internal package names may be replaced.
* `### NullAway version`: the version of `com.uber.nullaway:nullaway`, or the commit if using an unreleased build.
* `### Error Prone version`: the version of `com.google.errorprone:error_prone_core` used by your build, not the Gradle or Maven plugin version.
* `### JDK version`: the JDK version used to compile the affected code, and the Java source or release level if different. See [Compatibility](https://github.com/uber/NullAway/wiki/Compatibility) for supported JDK and Error Prone versions.


Put Java samples in fenced `java` blocks, and configuration and compiler output in fenced `text` blocks. Unlike the web form's fields configured with `render: text`, CLI/API submissions need those fences supplied explicitly. Put inline code and annotations such as `@Nullable` in backticks to prevent markup loss and unintended mentions.

Optional sections match the remaining form fields:

* `### Build tool and plugin versions`: relevant plugin versions, such as the Gradle Error Prone or NullAway plugin, and whether this is an Android build.
* `### Reproduces with the latest NullAway release`: "Yes", "No, not tried yet", or "No, I cannot upgrade".
* `### Additional context`: anything the reproducer does not show, related issues, relevant dependencies, annotation processors, workarounds, or the last working NullAway version if this is a regression.

If you have permission, explicitly apply the `bug` label, for example with `gh issue create --label bug`.

Requesting features
-------------------

> [!NOTE]
> Before filing, search [existing issues, including closed ones](https://github.com/uber/NullAway/issues?q=is%3Aissue). Before requesting support for an annotation or a JSpecify feature, check [Supported annotations](https://github.com/uber/NullAway/wiki/Supported-Annotations) and [JSpecify support](https://github.com/uber/NullAway/wiki/JSpecify-Support).

The web UI provides a [feature request form](https://github.com/uber/NullAway/issues/new?template=feature_request.yml). For requests filed through `gh` or an API, include these required sections:

* `### Problem or use case`: what you are trying to do and what NullAway does today that prevents it. If an existing option did not help, say what happened.
* `### Example and expected behavior`: a small Java example with nullness annotations, what NullAway reports today, and what it should report instead. Use a fenced `java` block, and name the NullAway version and whether JSpecifyMode is on. For build integrations, include example configuration instead.

Optionally add `### Proposed solution` for implementation ideas, `### Current workarounds` for existing options, library models, suppressions, or other workarounds and why they are insufficient, and `### Additional context` for relevant links, specifications, dependencies, or related issues. Put inline code and annotations in backticks, and configuration in fenced `text` blocks. If you have permission, explicitly apply the `enhancement` label, for example with `gh issue create --label enhancement`.

DOs and DON'Ts
--------------

* DO format your code using Google Java Format.  An appropriate Git pre-commit hook is automatically installed the first time you run `./gradlew`.
* DO include tests when adding new features. When fixing bugs, start with adding a test that highlights how the current behavior is broken.
* DO keep the discussions focused. When a new or related topic comes up it's often better to create new issue than to side track the discussion.

* DON'T remove third-party copyright notices or relicense copied code. Discuss licensing changes with the project maintainers and update the inventory when adding third-party material.

Licensing and header checks
---------------------------

Use the standard ASF contributor header for new first-party files. Contributions
are governed by the [ASF contributor agreements](https://www.apache.org/licenses/contributor-agreements.html).
Do not replace existing third-party notices with an ASF header.

Run the same checks as the `Apache license headers` CI job:

```bash
python -B -m unittest discover -s scripts -p 'test_*license*.py'
python scripts/update_license_headers.py --check
python scripts/check_licenses.py
```

The unit-test pattern includes `scripts/test_source_distribution_licenses.py`.
Linux CI also runs `./gradlew sourceDistribution` followed by
`python scripts/check_jar_licenses.py` to check generated legal files in archives.
It then runs `python scripts/check_license_generation.py` to exercise real Gradle
resolution changes, missing metadata, guarded exceptions, and an extracted-source
rebuild; this integration check requires the built tools and source archive.
Rebuild applicable JARs before running the archive checker locally.

The RAT check needs Python 3, Git and Java 11 or newer. On first use it downloads
Apache RAT 0.16.1 from Maven Central and verifies its pinned SHA-256; subsequent
runs recheck the cached JAR. It scans current working-tree versions of **tracked**
files, including hidden directories, and writes `build/license-check/rat-report.xml`.
Add new files to Git before checking them. It never scans local build outputs or
untracked scratch directories. Missing or unapproved licenses fail the check.

`config/license-exclusions.txt` documents the narrow exclusions for legal texts,
binary resources, strict JSON and upstream patches. Do not exclude source-file
extensions or new modules to silence failures. When adding copied third-party content,
update the source inclusion manifest and provenance in [THIRD_PARTY.md](THIRD_PARTY.md)
and the build's matching material declarations. Preserve applicable original
texts under `licenses/source/`. In Git, keep root `LICENSE.txt` canonical
Apache-2.0 and root `NOTICE` limited to project ASF/Uber attribution; generated
distribution files carry the applicable third-party additions. The source archive
also generates a canonical project-only `LICENSE-project.txt`, not a checked-in
copy. Renderers prefer that root file when present, otherwise root `LICENSE.txt`,
so rebuilding extracted source does not add documentation-only CC-BY/MIT entries
to unrelated binaries.

The migration script's `--check` verifies supported first-party header styles;
Apache RAT also checks other file formats and recognizes retained third-party
licenses. Neither check certifies ownership, resolves the model-data licensing
questions, or audits the final dependency contents of a shaded release.

License generation follows [JMeter's approach](https://github.com/apache/jmeter/blob/master/src/licenses/build.gradle.kts),
using `GatherLicenseTask` and `Apache2LicenseRenderer` from
`com.github.vlsi.gradle:stage-vote-release-plugin:3.0.2`. The scopes are separate:

- Root `sourceLicenseDir` (with `renderLicenseForSource`) prepares
  `build/licenses/source` for the tracked source distribution.
- Module `projectLicenseDir` (with `gatherProjectLicenses` and
  `renderProjectLicense`) prepares `build/licenses/project` for that module's
  code, including only its incorporated source contributions.
- Shadow-module `binaryLicenseDir` (with `gatherBinaryLicenses` and
  `renderLicenseForBinary`) prepares `build/licenses/binary` for its packaged
  resolved dependencies and contributions from included project components.

Release JARs package only their applicable generated tree under `META-INF/`; do not add
root `THIRD_PARTY.md` or all checked-in legal texts to binaries. Generated binary
output is authoritative for dependency selection. Do not maintain a second
resolved dependency catalog in source documentation. Apache-2.0 is covered by the canonical project
license without extra copies; WALA's EPL-2.0 text needs an exception because plugin 3.0.2 cannot
supply it. For missing legal resources or incorrect detection use only
[documented, exact-version exceptions](licenses/exceptions/README.md), re-review
them on upgrades, and request upstream fixes. Build and inspect the applicable
outputs after changes, following [RELEASING.md](RELEASING.md); successful
gathering and rendering do not establish redistribution permission.

The development-only JMH fat benchmark is outside release-license generation
and packaging. The archive checker skips `jmh/*-jmh.jar` by default; explicitly
checking it fails as `not covered by release licensing`. JMH's thin/source JARs
retain their own-source Pig licensing. Before distributing a fat benchmark,
wire its actual dependency graph through binary gathering and complete legal
review; do not infer coverage from a passing release check. No benchmark-only
exception texts are maintained.

Code coverage and mutation testing
----------------------------------

The build applies [cribro](https://github.com/cribro-dev/cribro) in `settings.gradle`. `./gradlew -q cribro` prints how to use it in this build: the commands, the `-Pcribro.*` properties and their defaults, and how to read each report.

`./gradlew :<module>:test` prints which of the lines your branch changed the run did not execute, and which changed branches it took only one way. The report covers only the tests the run executed, so run the module's whole suite before you read an uncovered line as a missing test. For a stacked pull request, set `-Pcribro.diffBase` to the parent branch or commit so that only the current layer counts. To acknowledge a line you decided not to test, end it with `// diff-coverage: ignore -- <reason>`. `-Pcribro.diffCoverageEnabled=false` runs `test` without JaCoCo and skips the report.

`./gradlew :<module>:pitestDiff -Pcribro.pitestTargetTests=<test classes>` runs [PIT](https://pitest.org/) over the lines your branch changed in the module's main sources and prints each mutant no test detected. It is not part of `test` or `check`, and a surviving mutant never fails the build. PIT runs only the tests of the module whose code it mutates. The tests in `jdk-recent-unit-tests`, `guava-recent-unit-tests`, `jar-infer/nullaway-integration-test`, and `jdk-annotations/jdk-integration-test` exercise `nullaway/src/main`, and the tests of `jar-infer/jar-infer-lib` and `jdk-annotations/astubx-generator` exercise `StubxWriter` in `library-model/library-model-generator`; none of them runs under the `pitestDiff` of the module whose code they test. PIT mutates a line that calls `Verify` or `Preconditions` like any other, so a surviving mutant that removes such a call marks a check no test makes fail.

`-PenableJacoco=true` also instruments the `Test` tasks other than `test`, such as `testJdk*`, for `./gradlew codeCoverageReport`; the report gets data from `test` only while diff coverage is on. On CI, the Linux job sets it and the macOS and Windows jobs set `-Pcribro.diffCoverageEnabled=false`, so their tests run without JaCoCo.

Third-party projects in CI
--------------------------

CI builds caffeine, spring-framework, junit-framework, spring-boot, reactor-core, and spring-batch with your NullAway changes. If a new check reports a false positive in one of them, fix it upstream and add the fix as a patch, as described in [.github/third-party/README.md](.github/third-party/README.md).

Guiding Principles
------------------

* We allow anyone to participate in our projects. Tasks can be carried out by anyone that demonstrates the capability to complete them
* Always be respectful of one another. Assume the best in others and act with empathy at all times
* Collaborate closely with individuals maintaining the project or experienced users. Getting ideas out in the open and seeing a proposal before it's a pull request helps reduce redundancy and ensures we're all connected to the decision making process

AI usage
--------

We allow for AI-generated code in PRs, but, we require that contributors have manually reviewed and understood
all the changes.  Always end PR descriptions for AI-assisted changes, including drafts, with
`Assisted-by: <tool> (<model-id>)` (not `Co-Authored-By:`).  If you are a first-time contributor, and you used
AI tools as part of generating your PR, please also disclose in the PR description which AI tools were used and
how they were used, and attest that you have read and understood all the changes in your PR.  Here are two example
disclosures (taken from the [JabRef policy](https://github.com/JabRef/jabref/blob/main/AI_USAGE_POLICY.md)):

<!-- first example -->
> I used Claude to help debug a test failure. I reviewed the suggested fix, tested it locally, and verified it solves the issue without side effects.

<!-- second example -->
> I used ChatGPT to help me understand an error message and suggest debugging steps. I implemented the fix myself after verifying it.
