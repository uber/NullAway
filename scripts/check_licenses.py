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

"""Run Apache RAT on tracked working-tree files, including hidden directories.

Requires Python 3, Git and Java 11+. Downloads a SHA-256-pinned RAT CLI from
Maven Central on first use. Reports are written to build/license-check/.
Untracked files are not checked until added to Git. This is a header audit,
not approval of third-party licensing or a binary-distribution compliance audit.
"""

import argparse
import fnmatch
import hashlib
from pathlib import Path
import shutil
import subprocess
import tempfile
import urllib.request
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RAT_VERSION = "0.16.1"
RAT_SHA256 = "7021c0da25bf92539428427eefbfa1194673b7e4eea7688a17813cb075731431"
RAT_URL = ("https://repo.maven.apache.org/maven2/org/apache/rat/apache-rat/"
           f"{RAT_VERSION}/apache-rat-{RAT_VERSION}.jar")


def tracked_paths(root):
    """Use Git's index only for discovery, but scan current working-tree bytes."""
    result = subprocess.check_output(["git", "ls-files", "-z"], cwd=root)
    return [Path(name.decode("utf-8")) for name in result.split(b"\0") if name]


def exclusions(root):
    """Read documented, repository-relative glob exclusions."""
    return [line.strip() for line in
            (root / "config/license-exclusions.txt").read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.lstrip().startswith("#")]


def snapshot(root, destination, paths, excluded):
    """Copy only reviewed paths, failing rather than following tracked symlinks."""
    count = 0
    for relative in paths:
        name = relative.as_posix()
        if relative.anchor or ".." in relative.parts:
            raise ValueError(f"Unsafe path: {name}")
        if any(fnmatch.fnmatchcase(name, pattern) for pattern in excluded):
            continue
        source = root / relative
        if any((root / Path(*relative.parts[:index])).is_symlink()
               for index in range(1, len(relative.parts) + 1)):
            raise ValueError(f"Review tracked symlink before scanning: {name}")
        target = destination / relative
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source, target)
        count += 1
    return count


def rat_jar(output):
    """Download the pinned CLI if needed; verify cached bytes on every run."""
    jar = output / f"apache-rat-{RAT_VERSION}.jar"
    if not jar.exists():
        with urllib.request.urlopen(RAT_URL, timeout=60) as response:
            data = response.read()
        if hashlib.sha256(data).hexdigest() != RAT_SHA256:
            raise ValueError("Downloaded Apache RAT checksum does not match the pinned SHA-256")
        jar.write_bytes(data)
    if hashlib.sha256(jar.read_bytes()).hexdigest() != RAT_SHA256:
        raise ValueError(f"Apache RAT checksum mismatch; remove {jar} and retry")
    return jar


def violations(report):
    """Fail closed for every scanned resource lacking RAT's license approval."""
    root = ET.parse(report).getroot()
    resources = root.findall("resource")
    if not resources:
        raise ValueError("RAT report contains no resources")
    return [resource.attrib["name"] for resource in resources
            if resource.find("license-approval[@name='true']") is None]


def main():
    """Run the same read-only license audit locally and in pull-request CI."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java", help="Java executable (default: java)")
    args = parser.parse_args()
    output = ROOT / "build/license-check"
    output.mkdir(parents=True, exist_ok=True)
    jar = rat_jar(output)
    report = output / "rat-report.xml"
    with tempfile.TemporaryDirectory(prefix="nullaway-rat-") as directory:
        count = snapshot(ROOT, Path(directory), tracked_paths(ROOT), exclusions(ROOT))
        subprocess.run([args.java, "-jar", str(jar), "--xml", "--scan-hidden-directories",
                        "--dir", directory, "--out", str(report)], check=True)
        failures = violations(report)
    if failures:
        print("Missing, unrecognized or unapproved license headers:")
        for path in failures:
            print(f"  {path}")
        print(f"Review {report}; exclusions require a reason and third-party inventory entry.")
        return 1
    print(f"Apache RAT passed: {count} tracked files scanned. Report: {report}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
