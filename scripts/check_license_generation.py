#!/usr/bin/env python3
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

"""Integration-test the real Gradle license pipeline with isolated Maven fixtures.

Run after building the tools. Fixtures and logs live under build/license-check;
no repository dependency declaration, source file or Maven cache is rewritten.
The final normal Gradle invocation restores the generated binary license tree.
"""

from pathlib import Path
import os
import subprocess
import shutil
import tarfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
TASK = ":jar-infer:jar-infer-cli:binaryLicenseDir"
GROUP = "local.nullaway.licensefixture"


def fixture(repository, group, artifact, version, license_text=None, license_name=None):
    """Create an isolated Maven artifact with independently controlled metadata."""
    directory = repository / group.replace(".", "/") / artifact / version
    directory.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(directory / f"{artifact}-{version}.jar", "w") as archive:
        entry = zipfile.ZipInfo("fixture.txt", date_time=(2020, 1, 1, 0, 0, 0))
        archive.writestr(entry, b"License-generation integration fixture\n")
        if license_text is not None:
            entry = zipfile.ZipInfo("META-INF/LICENSE", date_time=(2020, 1, 1, 0, 0, 0))
            archive.writestr(entry, license_text)
    license_xml = (f"<licenses><license><name>{license_name}</name>"
                   "<url>https://opensource.org/license/mit</url></license></licenses>"
                   if license_name else "")
    (directory / f"{artifact}-{version}.pom").write_text(
        '<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>'
        f"<groupId>{group}</groupId><artifactId>{artifact}</artifactId><version>{version}</version>"
        f"{license_xml}</project>", encoding="utf-8")


def init_script(path, repository, coordinate, *, guard=False, source_marker=False):
    """Inject fixtures only into this invocation's resolved tool configuration."""
    extra_filter = "includeModule('org.ow2.asm', 'asm')" if guard else ""
    # An existing project dependency receives a test-only source-contribution
    # marker. This verifies real project graph propagation without adding runtime
    # libraries whose own legal metadata could obscure the wiring regression.
    marker = ("gradle.rootProject.codeLicenseMaterials[':library-model:library-model-generator'] = ['nima']"
              if source_marker else "")
    path.write_text(f"""gradle.projectsEvaluated {{
    def target = gradle.rootProject.findProject(':jar-infer:jar-infer-cli')
    if (target != null) {{
        {marker}
        target.repositories {{
            exclusiveContent {{
                forRepository {{ maven {{ url = uri('{repository.as_uri()}') }} }}
                filter {{ includeGroup('{GROUP}'); {extra_filter} }}
            }}
        }}
        target.dependencies.add('runtimeOnly', '{coordinate}')
    }}
}}
""", encoding="utf-8")


def run_gradle(log, init=None, expected_error=None, *, root=ROOT, task=TASK):
    """Require the real task's expected result and retain full diagnostic logs."""
    command = (["cmd.exe", "/d", "/c", "gradlew.bat"] if os.name == "nt" else ["./gradlew"])
    command += [task, "--console=plain"]
    if init is not None:
        command += ["--init-script", str(init)]
    print(f"Checking Gradle licensing: {log.stem}", flush=True)
    result = subprocess.run(command, cwd=root, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                            text=True, encoding="utf-8", errors="replace", timeout=120)
    log.write_text(result.stdout, encoding="utf-8")
    if expected_error is not None:
        if result.returncode == 0 or expected_error not in result.stdout:
            raise AssertionError(f"Expected failure {expected_error!r}; inspect {log}\n{result.stdout[-5000:]}")
    elif result.returncode:
        raise AssertionError(f"Gradle license integration failed; inspect {log}\n{result.stdout[-5000:]}")


def main():
    """Check selection changes, unknown metadata, and exact-version override guards."""
    directory = ROOT / "build/license-check/generation-regression"
    repository = directory / "repository"
    repository.mkdir(parents=True, exist_ok=True)
    text = (ROOT / "licenses/source/nima-scanners/LICENSE").read_bytes().replace(
        b"Nima Karimipour", b"License integration fixture authors")
    fixture(repository, GROUP, "sample", "1", text, "MIT License")
    fixture(repository, GROUP, "sample", "2", text, "MIT License")
    fixture(repository, GROUP, "unlicensed", "1")
    fixture(repository, GROUP, "asm", "9.11.1")
    fixture(repository, "org.ow2.asm", "asm", "9.11.1", text, "MIT License")
    generated = ROOT / "jar-infer/jar-infer-cli/build/licenses/binary"
    try:
        for version in ("1", "2"):
            init = directory / f"version-{version}.gradle"
            init_script(init, repository, f"{GROUP}:sample:{version}", source_marker=True)
            run_gradle(directory / f"version-{version}.log", init)
            license_text = (generated / "LICENSE.txt").read_text(encoding="utf-8")
            if f"{GROUP}:sample:{version}" not in license_text:
                raise AssertionError(f"Current resolved fixture version {version} missing from generated LICENSE")
            marker = "local.nullaway.source:nima-scanners:2025"
            if marker not in license_text:
                raise AssertionError("Project source-contribution propagation is missing")
            other = "2" if version == "1" else "1"
            if f"{GROUP}:sample:{other}" in license_text:
                raise AssertionError("Generated LICENSE retained a stale dependency version")
        init = directory / "unlicensed.gradle"
        init_script(init, repository, f"{GROUP}:unlicensed:1")
        run_gradle(directory / "unlicensed.log", init, expected_error="Unable to identify license")
        init = directory / "wrong-exception-group.gradle"
        init_script(init, repository, f"{GROUP}:asm:9.11.1")
        run_gradle(directory / "wrong-exception-group.log", init, expected_error="Unable to identify license")
        init = directory / "changed-upstream-license.gradle"
        init_script(init, repository, "org.ow2.asm:asm:9.11.1", guard=True)
        run_gradle(directory / "changed-upstream-license.log", init,
                   expected_error="Expecting license BSD-3-Clause")
    finally:
        run_gradle(directory / "restore.log")
    final = (generated / "LICENSE.txt").read_text(encoding="utf-8")
    if (GROUP in final or "local.nullaway.source:nima-scanners:2025" in final
            or any(generated.rglob(f"{GROUP}/*"))):
        raise AssertionError("Generated release licensing retained fixture artifacts after dependency removal")
    # Rebuilding from the source release must not reuse its expanded source
    # LICENSE as the base for an unrelated thin binary such as annotations.
    archives = list((ROOT / "build/distributions").glob("*-src.tar.gz"))
    if not archives:
        raise AssertionError("Build sourceDistribution before running license integration checks")
    source = max(archives, key=lambda path: path.stat().st_mtime_ns)
    sandbox = directory / "source-rebuild"
    if sandbox.exists():
        shutil.rmtree(sandbox)
    sandbox.mkdir()
    with tarfile.open(source, "r:gz") as archive:
        archive.extractall(sandbox, members=[member for member in archive if member.isfile()], filter="data")
    run_gradle(directory / "source-rebuild.log", root=sandbox, task=":annotations:projectLicenseDir")
    rebuilt = (sandbox / "annotations/build/licenses/project/LICENSE.txt").read_text(encoding="utf-8")
    if rebuilt.strip() != (ROOT / "LICENSE.txt").read_text(encoding="utf-8").strip():
        raise AssertionError("Annotations rebuilt from source inherited unrelated distribution licenses")
    print("Gradle license integration checks passed: added/removed dependencies and source materials, "
          "identical-JAR version changes, missing metadata, exact exception coordinates/terms, and source-release rebuild")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
