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

"""Check built JAR legal resources without changing files or running Gradle.

Inspect explicit JAR paths or build/libs/*.jar beside tracked build.gradle files,
excluding buildSrc and gradle tooling. Check Shadow dependency resources against
build/dependency-licenses and jmh/*-jmh.jar against build/jmh-dependency-licenses
in their respective modules. Build the artifacts first.
"""

import argparse
from collections import Counter
from pathlib import Path
import subprocess
import sys
import zipfile


ROOT = Path(__file__).resolve().parents[1]
LEGAL_FILES = ("LICENSE.txt", "NOTICE", "THIRD_PARTY.md")
DEFAULT_SHADOW_MODULES = (
    "jar-infer/jar-infer-cli",
    "jdk-annotations/astubx-generator-cli",
)


def discover_jars(root):
    """Inspect only immediate build/libs outputs of Git-tracked Gradle modules."""
    try:
        tracked = subprocess.check_output(
            ["git", "ls-files", "-z", "--", "build.gradle", "*/build.gradle"],
            cwd=root,
            stderr=subprocess.PIPE,
        )
    except subprocess.CalledProcessError as error:
        detail = error.stderr.decode("utf-8", errors="replace").strip()
        raise ValueError(f"Cannot discover tracked Gradle modules: {detail}") from error
    jars = set()
    for name in tracked.split(b"\0"):
        if not name:
            continue
        build = Path(name.decode("utf-8"))
        if build.name != "build.gradle" or any(
                part in {"buildSrc", "gradle"} for part in build.parts):
            continue
        if build.anchor or ".." in build.parts:
            raise ValueError(f"Unsafe tracked Gradle path: {build}")
        jars.update(path for path in (root / build.parent / "build/libs").glob("*.jar")
                    if path.is_file())
    return sorted(jars)


def tree_resources(directory, prefix):
    """Read every file in a scoped legal-text directory, retaining nested paths."""
    if not directory.is_dir():
        raise ValueError(f"Missing legal-resource directory {directory}; build the legal resources first")
    return {f"{prefix}/{path.relative_to(directory).as_posix()}": path.read_bytes()
            for path in sorted(directory.rglob("*")) if path.is_file()}


def project_resources(root):
    """Load the current repository's canonical legal bytes, not canned headers."""
    resources = {f"META-INF/{name}": (root / name).read_bytes() for name in LEGAL_FILES}
    resources.update(tree_resources(root / "licenses", "META-INF/licenses"))
    return resources


def shadow_module(root, jar):
    """Identify known Shadow outputs by module location and archive classifier."""
    directory = jar.resolve().parent
    for module in DEFAULT_SHADOW_MODULES:
        if directory == (root / module / "build/libs").resolve():
            if jar.suffix == ".jar" and not jar.stem.endswith(("-nonshadow", "-sources", "-javadoc")):
                return root / module
            return None
    module = root / "jdk-javac-plugin"
    if directory == (module / "build/libs").resolve() and jar.name.endswith("-all.jar"):
        return module
    return None


def dependency_resources(module, benchmark=False):
    """Require a nonempty inventory and all files from the Shadow or JMH task output."""
    directory = module / "build" / ("jmh-dependency-licenses" if benchmark else "dependency-licenses")
    task = "collectJmhDependencyLicenses" if benchmark else "collectDependencyLicenses"
    archive = "JMH JAR" if benchmark else "Shadow JAR"
    index = directory / "DEPENDENCIES.txt"
    if not index.is_file():
        raise ValueError(f"Missing dependency index {index}; rebuild {task} and the {archive}")
    data = index.read_bytes()
    # The task writes a heading even for an empty dependency inventory.
    if not any(b" -> " in line and all(part.strip() for part in line.split(b" -> ", 1))
               for line in data.splitlines()):
        raise ValueError(f"Empty dependency index {index}; rebuild {task} and the {archive}")
    return tree_resources(directory, "META-INF/dependency-licenses")


def check_jar(root, jar, expected=None):
    """Return missing, duplicate, or mismatched legal entries without extracting ZIPs."""
    required = dict(project_resources(root) if expected is None else expected)
    module = shadow_module(root, jar)
    if module is not None:
        required.update(dependency_resources(module))
    elif jar.resolve().parent == (root / "jmh/build/libs").resolve() and jar.name.endswith("-jmh.jar"):
        required.update(dependency_resources(root / "jmh", benchmark=True))
    errors = []
    with zipfile.ZipFile(jar) as archive:
        counts = Counter(entry.filename for entry in archive.infolist())
        for name, data in required.items():
            count = counts[name]
            if not count:
                errors.append(f"missing {name}; rebuild the JAR with legal resources")
            elif count != 1:
                errors.append(f"duplicate {name} ({count} entries); package exactly one copy")
            elif archive.read(name) != data:
                errors.append(f"{name}: bytes differ from current repository/task output; rebuild the JAR")
    return errors


def main(argv=None):
    """Check explicit archives or discovered outputs, reporting actionable failures."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jars", nargs="*", type=Path, help="JAR paths (default: tracked modules' build/libs/*.jar)")
    args = parser.parse_args(argv)
    try:
        jars = args.jars if args.jars else discover_jars(ROOT)
        if not jars:
            raise ValueError("No JARs found; build the intended artifacts or pass explicit JAR paths")
        expected = project_resources(ROOT)
    except (OSError, ValueError) as error:
        print(f"JAR license check failed: {error}", file=sys.stderr)
        return 1
    failed = False
    for jar in jars:
        try:
            errors = check_jar(ROOT, jar, expected)
        except (OSError, ValueError, zipfile.BadZipFile, RuntimeError) as error:
            errors = [f"cannot verify archive: {error}"]
        for error in errors:
            print(f"{jar}: {error}", file=sys.stderr)
            failed = True
    if failed:
        return 1
    print(f"JAR license check passed: {len(jars)} JAR(s)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
