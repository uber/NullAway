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

"""Run: python -B -m unittest discover -s scripts -p test_check_jar_licenses.py."""

import contextlib
import importlib.util
import io
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest import mock
import warnings
import zipfile


SPEC = importlib.util.spec_from_file_location(
    "check_jar_licenses", Path(__file__).with_name("check_jar_licenses.py")
)
assert SPEC is not None and SPEC.loader is not None
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)


class JarTestCase(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="test-jar-licenses-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name)
        # Independent fixtures: do not generate expected bytes using the checker.
        self.resources = {
            "META-INF/LICENSE.txt": b"Project license\r\n",
            "META-INF/NOTICE": b"Project notice\n",
            "META-INF/THIRD_PARTY.md": b"# Third-party inventory\n",
            "META-INF/licenses/Upstream.txt": b"Original upstream license\n",
            "META-INF/licenses/nested/.notice": b"Original bytes\x00\xff\r\n",
        }
        for name, data in self.resources.items():
            self.write(name.removeprefix("META-INF/"), data)

    def write(self, name, data):
        """Write a fixture beneath the temporary root, never the real repository."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def make_jar(self, name: str | Path = "module/build/libs/library.jar", entries=None):
        """Build a small ZIP, optionally retaining deliberately duplicate entries."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        if entries is None:
            entries = self.resources.items()
        with warnings.catch_warnings():
            warnings.filterwarnings("ignore", message="Duplicate name:", category=UserWarning)
            with zipfile.ZipFile(path, "w") as archive:
                for resource, data in entries:
                    archive.writestr(resource, data)
        return path

    def run_main(self, *arguments):
        """Run the CLI entry point with fixture legal texts and captured messages."""
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(checker, "ROOT", self.root):
            with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
                status = checker.main(list(arguments))
        return status, stdout.getvalue(), stderr.getvalue()

    def shadow_fixture(self, module="jar-infer/jar-infer-cli", archive="cli-1.jar", resources=True,
                       output_directory="dependency-licenses"):
        """Create a one-dependency task output and its independently packaged ZIP."""
        output = {
            "DEPENDENCIES.txt": (
                b"Resolved dependencies included by Shadow; review their component licenses.\n"
                b"example:upstream:1 -> example/upstream-1.jar\n"
            ),
        }
        if resources:
            output.update({
                "example/upstream-1.jar/META-INF/LICENSE": b"Dependency license\r\n",
                "example/upstream-1.jar/NOTICE": b"Dependency notice\n",
                "example/upstream-1.jar/nested/COPYING.weird": b"Verbatim\x00\xff",
            })
        for name, data in output.items():
            self.write(f"{module}/build/{output_directory}/{name}", data)
        entries = dict(self.resources)
        entries.update({f"META-INF/dependency-licenses/{name}": data
                        for name, data in output.items()})
        jar = self.make_jar(f"{module}/build/libs/{archive}", entries.items())
        return jar, entries


class ProjectResourceTests(JarTestCase):
    def test_matching_project_and_nested_license_bytes_pass_read_only(self):
        jar = self.make_jar()
        before = jar.read_bytes(), jar.stat().st_mtime_ns
        self.assertEqual([], checker.check_jar(self.root, jar))
        self.assertEqual(before, (jar.read_bytes(), jar.stat().st_mtime_ns))

    def test_every_missing_legal_resource_is_reported(self):
        for missing in self.resources:
            with self.subTest(resource=missing):
                entries = [(name, data) for name, data in self.resources.items() if name != missing]
                errors = checker.check_jar(self.root, self.make_jar(entries=entries))
                self.assertEqual(1, len(errors))
                self.assertIn(f"missing {missing}", errors[0])

    def test_every_wrong_legal_resource_is_reported(self):
        for wrong in self.resources:
            with self.subTest(resource=wrong):
                entries = dict(self.resources)
                entries[wrong] += b"changed"
                errors = checker.check_jar(self.root, self.make_jar(entries=entries.items()))
                self.assertEqual(1, len(errors))
                self.assertIn(wrong, errors[0])
                self.assertIn("bytes differ", errors[0])

    def test_identical_and_conflicting_duplicate_legal_entries_are_rejected(self):
        for name, data in self.resources.items():
            for duplicate in (data, b"dependency collision"):
                with self.subTest(resource=name, duplicate=duplicate):
                    entries = list(self.resources.items()) + [(name, duplicate)]
                    errors = checker.check_jar(self.root, self.make_jar(entries=entries))
                    self.assertEqual(1, len(errors))
                    self.assertIn(f"duplicate {name}", errors[0])

    def test_current_repository_bytes_are_the_expected_texts(self):
        jar = self.make_jar()
        for name in ("LICENSE.txt", "NOTICE", "THIRD_PARTY.md", "licenses/Upstream.txt"):
            with self.subTest(source=name):
                path = self.root / name
                original = path.read_bytes()
                path.write_bytes(b"new canonical text\n")
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(f"META-INF/{name}", errors[0])
                path.write_bytes(original)

    def test_new_root_license_file_is_required(self):
        jar = self.make_jar()
        self.write("licenses/new-component/LICENSE", b"new terms")
        errors = checker.check_jar(self.root, jar)
        self.assertEqual(1, len(errors))
        self.assertIn("missing META-INF/licenses/new-component/LICENSE", errors[0])

    def test_similar_names_do_not_substitute_for_exact_resources(self):
        entries = [(name.lower(), data) for name, data in self.resources.items()]
        entries += [("LICENSE.txt", self.resources["META-INF/LICENSE.txt"])]
        errors = checker.check_jar(self.root, self.make_jar(entries=entries))
        self.assertEqual(len(self.resources), len(errors))
        self.assertTrue(all("missing" in error for error in errors))

    def test_unrelated_zip_entries_are_allowed(self):
        entries = list(self.resources.items()) + [("example/Main.class", b"class bytes")]
        self.assertEqual([], checker.check_jar(self.root, self.make_jar(entries=entries)))


class ShadowResourceTests(JarTestCase):
    def test_all_known_shadow_outputs_accept_one_dependency(self):
        for module, name in (
            ("jar-infer/jar-infer-cli", "jar-infer-cli-1.jar"),
            ("jdk-annotations/astubx-generator-cli", "astubx-generator-cli-1.jar"),
            ("jdk-javac-plugin", "jdk-javac-plugin-1-all.jar"),
        ):
            with self.subTest(module=module):
                jar, _ = self.shadow_fixture(module, name)
                self.assertEqual([], checker.check_jar(self.root, jar))

    def test_no_minimum_number_of_dependency_legal_resources(self):
        jar, _ = self.shadow_fixture(resources=False)
        self.assertEqual([], checker.check_jar(self.root, jar))

    def test_nonshadow_source_javadoc_and_plain_plugin_jars_need_no_dependency_output(self):
        for module in ("jar-infer/jar-infer-cli", "jdk-annotations/astubx-generator-cli"):
            for classifier in ("nonshadow", "sources", "javadoc"):
                with self.subTest(module=module, classifier=classifier):
                    jar = self.make_jar(f"{module}/build/libs/tool-1-{classifier}.jar")
                    self.assertEqual([], checker.check_jar(self.root, jar))
        jar = self.make_jar("jdk-javac-plugin/build/libs/jdk-javac-plugin-1.jar")
        self.assertEqual([], checker.check_jar(self.root, jar))

    def test_module_location_not_basename_identifies_shadow_jars(self):
        for name in ("jar-infer-cli-1.jar", "astubx-generator-cli-1.jar", "tool-all.jar"):
            with self.subTest(name=name):
                jar = self.make_jar(f"ordinary-module/build/libs/{name}")
                self.assertEqual([], checker.check_jar(self.root, jar))

    def test_missing_dependency_task_output_fails_with_rebuild_advice(self):
        jar = self.make_jar("jar-infer/jar-infer-cli/build/libs/cli.jar")
        status, _, stderr = self.run_main(str(jar))
        self.assertEqual(1, status)
        self.assertIn("Missing dependency index", stderr)
        self.assertIn("collectDependencyLicenses", stderr)

    def test_empty_whitespace_and_heading_only_dependency_indexes_fail(self):
        jar, _ = self.shadow_fixture()
        index = "jar-infer/jar-infer-cli/build/dependency-licenses/DEPENDENCIES.txt"
        for data in (b"", b" \r\n\t", b"Resolved dependencies included by Shadow; review their component licenses.\n"):
            with self.subTest(data=data):
                self.write(index, data)
                with self.assertRaisesRegex(ValueError, "Empty dependency index"):
                    checker.check_jar(self.root, jar)

    def test_each_missing_shadow_index_or_resource_fails(self):
        jar, entries = self.shadow_fixture()
        for missing in entries:
            if not missing.startswith("META-INF/dependency-licenses/"):
                continue
            with self.subTest(resource=missing):
                self.make_jar(jar.relative_to(self.root),
                              [(name, data) for name, data in entries.items() if name != missing])
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(f"missing {missing}", errors[0])

    def test_each_wrong_shadow_index_or_resource_fails(self):
        jar, entries = self.shadow_fixture()
        for wrong in entries:
            if not wrong.startswith("META-INF/dependency-licenses/"):
                continue
            with self.subTest(resource=wrong):
                changed = dict(entries)
                changed[wrong] += b"different"
                self.make_jar(jar.relative_to(self.root), changed.items())
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(wrong, errors[0])
                self.assertIn("bytes differ", errors[0])

    def test_duplicate_shadow_index_or_resource_fails(self):
        jar, entries = self.shadow_fixture()
        for name, data in entries.items():
            if not name.startswith("META-INF/dependency-licenses/"):
                continue
            with self.subTest(resource=name):
                self.make_jar(jar.relative_to(self.root), list(entries.items()) + [(name, data)])
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(f"duplicate {name}", errors[0])


class JmhResourceTests(JarTestCase):
    def test_versioned_benchmark_uses_jmh_dependency_output(self):
        jar, _ = self.shadow_fixture("jmh", "jmh-1.2.3-SNAPSHOT-jmh.jar",
                                     output_directory="jmh-dependency-licenses")
        self.assertEqual([], checker.check_jar(self.root, jar))

    def test_plain_jmh_jars_and_other_modules_do_not_require_benchmark_output(self):
        for name in ("jmh/build/libs/jmh-1.2.3.jar",
                     "jmh/build/libs/jmh-1.2.3-sources.jar",
                     "jmh/build/libs/jmh-1.2.3-javadoc.jar",
                     "other-module/build/libs/jmh-1.2.3-jmh.jar"):
            with self.subTest(name=name):
                jar = self.make_jar(name)
                self.assertEqual([], checker.check_jar(self.root, jar))

    def test_shadow_output_cannot_replace_missing_jmh_output(self):
        jar, _ = self.shadow_fixture("jmh", "jmh-1.2.3-jmh.jar")
        status, _, stderr = self.run_main(str(jar))
        self.assertEqual(1, status)
        self.assertIn("Missing dependency index", stderr)
        self.assertIn(str(self.root / "jmh/build/jmh-dependency-licenses/DEPENDENCIES.txt"), stderr)
        self.assertIn("collectJmhDependencyLicenses", stderr)

    def test_each_missing_benchmark_index_or_resource_fails(self):
        jar, entries = self.shadow_fixture("jmh", "jmh-1.2.3-jmh.jar",
                                           output_directory="jmh-dependency-licenses")
        for missing in entries:
            if not missing.startswith("META-INF/dependency-licenses/"):
                continue
            with self.subTest(resource=missing):
                self.make_jar(jar.relative_to(self.root),
                              [(name, data) for name, data in entries.items() if name != missing])
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(f"missing {missing}", errors[0])

    def test_each_mismatched_benchmark_index_or_resource_fails(self):
        jar, entries = self.shadow_fixture("jmh", "jmh-1.2.3-jmh.jar",
                                           output_directory="jmh-dependency-licenses")
        for wrong in entries:
            if not wrong.startswith("META-INF/dependency-licenses/"):
                continue
            with self.subTest(resource=wrong):
                changed = dict(entries)
                changed[wrong] += b"different"
                self.make_jar(jar.relative_to(self.root), changed.items())
                errors = checker.check_jar(self.root, jar)
                self.assertEqual(1, len(errors))
                self.assertIn(wrong, errors[0])
                self.assertIn("bytes differ", errors[0])

    def test_empty_benchmark_index_fails_with_jmh_rebuild_advice(self):
        jar, _ = self.shadow_fixture("jmh", "jmh-1.2.3-jmh.jar",
                                     output_directory="jmh-dependency-licenses")
        self.write("jmh/build/jmh-dependency-licenses/DEPENDENCIES.txt", b"")
        status, _, stderr = self.run_main(str(jar))
        self.assertEqual(1, status)
        self.assertIn("Empty dependency index", stderr)
        self.assertIn("collectJmhDependencyLicenses", stderr)


class CommandLineTests(JarTestCase):
    def test_explicit_paths_bypass_git_discovery_and_report_success(self):
        jars = [self.make_jar(), self.make_jar("outside outputs/custom.jar")]
        with mock.patch.object(checker, "discover_jars", side_effect=AssertionError("Unexpected Git discovery")):
            status, stdout, stderr = self.run_main(*(str(jar) for jar in jars))
        self.assertEqual(0, status)
        self.assertIn("2 JAR(s)", stdout)
        self.assertEqual("", stderr)

    def test_failures_name_all_archives_and_resources(self):
        jars = [self.make_jar("module/build/libs/one.jar", []),
                self.make_jar("module/build/libs/two.jar", [])]
        status, stdout, stderr = self.run_main(*(str(jar) for jar in jars))
        self.assertEqual(1, status)
        self.assertEqual("", stdout)
        for jar in jars:
            self.assertIn(str(jar), stderr)
        for name in self.resources:
            self.assertIn(f"missing {name}", stderr)

    def test_missing_and_invalid_archives_fail_without_tracebacks(self):
        missing = self.root / "missing.jar"
        invalid = self.write("invalid.jar", b"not a ZIP")
        status, _, stderr = self.run_main(str(missing), str(invalid))
        self.assertEqual(1, status)
        self.assertIn(str(missing), stderr)
        self.assertIn(str(invalid), stderr)
        self.assertNotIn("Traceback", stderr)

    def test_missing_canonical_text_is_not_silently_skipped(self):
        jar = self.make_jar()
        (self.root / "NOTICE").unlink()
        status, _, stderr = self.run_main(str(jar))
        self.assertEqual(1, status)
        self.assertIn("NOTICE", stderr)

    def test_missing_root_licenses_directory_fails(self):
        jar = self.make_jar()
        shutil.rmtree(self.root / "licenses")
        status, _, stderr = self.run_main(str(jar))
        self.assertEqual(1, status)
        self.assertIn("Missing legal-resource directory", stderr)


@unittest.skipUnless(shutil.which("git"), "Git is required for temporary repository tests")
class DiscoveryTests(JarTestCase):
    def setUp(self):
        super().setUp()
        environment = {key: value for key, value in os.environ.items()
                       if not key.upper().startswith("GIT_")}
        environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
        patcher = mock.patch.dict(os.environ, environment, clear=True)
        patcher.start()
        self.addCleanup(patcher.stop)
        self.git("init", "--quiet")

    def git(self, *arguments):
        """Run Git in a disposable repository with isolated global configuration."""
        return subprocess.check_output(["git", *arguments], cwd=self.root, stderr=subprocess.STDOUT)

    def track_build(self, module):
        """Track only a module descriptor; built JARs deliberately remain untracked."""
        relative = Path(module) / "build.gradle"
        self.write(relative, b"// fixture build descriptor\n")
        self.git("add", "--", relative.as_posix())

    def test_only_tracked_modules_immediate_outputs_are_discovered(self):
        included = []
        for module in (".", "module", "nested/module with spaces", ".hidden/module"):
            self.track_build(module)
            included.append(self.make_jar(str(Path(module) / "build/libs/artifact.jar")))
        included.append(self.make_jar("module/build/libs/artifact-sources.jar"))
        included.append(self.make_jar("module/build/libs/artifact-javadoc.jar"))
        for module in ("buildSrc", "buildSrc/nested", "gradle/tooling"):
            self.track_build(module)
            self.make_jar(f"{module}/build/libs/tooling.jar")
        self.write("untracked/build.gradle", b"// not in Git\n")
        self.make_jar("untracked/build/libs/not-a-module.jar")
        self.make_jar("arbitrary/deep/build/libs/untracked.jar")
        self.make_jar("module/build/libs/nested/not-immediate.jar")
        self.make_jar("module/other/libs/not-an-output.jar")
        (self.root / "module/build/libs/directory.jar").mkdir()
        with mock.patch.object(Path, "rglob", side_effect=AssertionError("Do not scan the repository")):
            self.assertEqual(sorted(included), checker.discover_jars(self.root))
        status, stdout, stderr = self.run_main()
        self.assertEqual(0, status)
        self.assertIn(f"{len(included)} JAR(s)", stdout)
        self.assertEqual("", stderr)

    def test_no_jars_fails_even_when_an_untracked_module_has_a_jar(self):
        self.track_build("module")
        self.write("untracked/build.gradle", b"// not tracked\n")
        self.make_jar("untracked/build/libs/ignored.jar")
        status, stdout, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertEqual("", stdout)
        self.assertIn("No JARs found", stderr)

    def test_git_discovery_error_is_actionable(self):
        with mock.patch.object(checker.subprocess, "check_output", side_effect=subprocess.CalledProcessError(
                128, ["git", "ls-files"], stderr=b"fatal: not a git repository")):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Cannot discover tracked Gradle modules", stderr)
        self.assertIn("not a git repository", stderr)


if __name__ == "__main__":
    unittest.main()
