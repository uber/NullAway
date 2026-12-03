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

# Versioned binary license exceptions

These are narrowly scoped inputs to `GatherLicenseTask`, not an inventory of
all dependencies and not files to copy wholesale into each archive. Use an
exception only when the exact component/version occurs in the packaged graph.
Apache-2.0 is covered by the canonical project license; resources already supplied
upstream are gathered rather than duplicated here. Plugin 3.0.2 cannot supply default EPL-2.0
text, so WALA has one shared, versioned exception.

| Exact dependency/version | Expected terms | Retained files / reason |
| --- | --- | --- |
| `org.ow2.asm:asm:9.11.1`, `org.ow2.asm:asm-tree:9.11.1` | BSD-3-Clause, with INRIA/France Telecom copyright | `asm-9.11.1/LICENSE`: the selected JARs omit the full license text; a generic BSD template would lose the actual copyright and disclaimer. |
| `org.json:json:20260814` | Detected `CC0-1.0`; effective Public Domain declaration | `json-20260814/LICENSE`: the selected JAR omits the upstream declaration. Correct the normalizer's CC0 mapping using this release's actual short text, not a CC0 license or older JSON-java terms. |
| `com.google.code.findbugs:jsr305:3.0.2` | Apache-2.0 POM declaration **and** CC-BY-2.5 attribution for four concurrency annotations | `jsr305-3.0.2/NOTICE` and `LICENSE-CC-BY-2.5`: the binary/POM does not supply the source-specific Brian Goetz attribution and full CC terms. Do not replace them with Apache-2.0 or CC-BY-4.0. |
| `com.ibm.wala:com.ibm.wala.core:1.9.0`, `com.ibm.wala:com.ibm.wala.shrike:1.9.0`, `com.ibm.wala:com.ibm.wala.util:1.9.0` | EPL-2.0 | `wala-1.9.0/LICENSE`: shared upstream release text; gathering fails with `Unable to find license text for EPL-2.0` because plugin 3.0.2 cannot provide its default text. |

## Verified sources

- **ASM:** [upstream LICENSE](https://asm.ow2.io/LICENSE.txt), matching the
  retained BSD text; selected release metadata is available in the
  [ASM POM](https://repo.maven.apache.org/maven2/org/ow2/asm/asm/9.11.1/asm-9.11.1.pom)
  and [ASM Tree POM](https://repo.maven.apache.org/maven2/org/ow2/asm/asm-tree/9.11.1/asm-tree-9.11.1.pom).
- **JSON-java:** [release `20260814` LICENSE](https://github.com/stleary/JSON-java/blob/20260814/LICENSE)
  contains the retained `Public Domain.` declaration;
  [selected POM](https://repo.maven.apache.org/maven2/org/json/json/20260814/json-20260814.pom).
  Plugin 3.0.2 normalizes the POM's `Public Domain` label to `CC0-1.0`.
  The override expects detected `SpdxLicense.CC0_1_0` and uses effective
  `SimpleLicense("Public Domain", https://github.com/stleary/JSON-java/blob/20260814/LICENSE)`
  with the original release text. This corrects detection; it does not relicense
  JSON-java as CC0 or substitute CC0 legal text.
- **WALA:** [release `v1.9.0` LICENSE](https://github.com/wala/WALA/blob/v1.9.0/LICENSE)
  was verified against the former `licenses/EPL-2.0-WALA.txt`; the exception
  preserves that original Git blob byte-for-byte. Use this one directory for
  all three exact coordinates above. This supplies missing gatherer text, not
  legal clearance of legacy headers or source-access obligations.
- **JSR-305:** [the exact 3.0.2 source JAR](https://repo.maven.apache.org/maven2/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2-sources.jar)
  has the retained header in `javax/annotation/concurrent/GuardedBy.java`,
  `Immutable.java`, `NotThreadSafe.java` and `ThreadSafe.java`, including
  `Copyright (c) 2005 Brian Goetz` and the `http://www.jcip.net` origin.
  The full legal text is the original copy from
  [SPDX CC-BY-2.5](https://github.com/spdx/license-list-data/blob/main/text/CC-BY-2.5.txt);
  [Creative Commons legal code](https://creativecommons.org/licenses/by/2.5/legalcode)
  is authoritative. The [POM](https://repo.maven.apache.org/maven2/com/google/code/findbugs/jsr305/3.0.2/jsr305-3.0.2.pom)
  alone is incomplete evidence of the included source terms.

## Maintenance policy

Keep overrides pinned to these exact versions and validate the expected license
metadata; do not tie exception versions to a moving dependency alias. On every
upgrade, inspect the selected POM, binary legal resources and relevant sources,
verify the upstream URLs/texts, then remove the exception when upstream resources
or updated tooling supply the required information correctly. Otherwise re-review
and add a narrowly versioned replacement; do not silently extend these exceptions
to later versions.

Request upstream fixes to include the missing license/notice resources and, for
JSR-305, accurate mixed-license metadata. Request tooling fixes for unavailable
EPL-2.0 defaults and incorrect Public Domain normalization. Record links when
requests are filed; this document does not claim any upstream issue has been filed.
Preserve original text bytes and record the reason and verified source for any further exception.
Collection is not legal clearance: JSR-305 attribution/release-policy review and
other unresolved matters remain in [THIRD_PARTY.md](../../THIRD_PARTY.md).
