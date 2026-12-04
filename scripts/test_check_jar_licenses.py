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
    "check_jar_licenses", Path(__file__).with_name("check_jar_licenses.py"))
assert SPEC is not None and SPEC.loader is not None
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)


class JarTestCase(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="test-jar-licenses-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        # Deliberately independent of the checker's resource loader and repository.
        self.project = {"LICENSE.txt": b"Apache project license\r\n", "NOTICE": b"Project notice\n"}
        self.binary = {
            "LICENSE.txt": b"Apache binary license\nIncludes example:runtime:1 under MIT\n",
            "NOTICE": b"Binary notice\n",
            "licenses/example/runtime-1/LICENSE": b"Upstream MIT\r\n",
            "licenses/example/runtime-1/NOTICE": b"Upstream notice\x00\xff",
        }
        self.tree("module")

    def write(self, name, data):
        """Write fixtures only beneath the temporary root."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def tree(self, module, kind="project", resources=None):
        """Create an independent fake renderer output tree."""
        resources = self.project if resources is None else resources
        directory = self.root / module / "build/licenses" / kind
        directory.mkdir(parents=True, exist_ok=True)
        for name, data in resources.items():
            self.write(directory / name, data)
        return directory

    def jar(self, name="module/build/libs/library.jar", resources=None, extra=()):
        """Create fake ZIPs, including deliberate duplicate records when requested."""
        resources = self.project if resources is None else resources
        entries = [(f"META-INF/{name}", data) for name, data in resources.items()] + list(extra)
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        with warnings.catch_warnings():
            warnings.filterwarnings("ignore", message="Duplicate name:", category=UserWarning)
            with zipfile.ZipFile(path, "w") as archive:
                for entry, data in entries:
                    archive.writestr(entry, data)
        return path

    def run_main(self, *arguments):
        """Capture CLI diagnostics with a mocked repository root."""
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(checker, "ROOT", self.root):
            with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
                status = checker.main(list(arguments))
        return status, stdout.getvalue(), stderr.getvalue()


class LegalTreeTests(JarTestCase):
    def test_matching_generated_bytes_pass_without_changing_archive(self):
        self.tree("module", resources=self.binary)
        jar = self.jar(resources=self.binary)
        before = jar.read_bytes(), jar.stat().st_mtime_ns
        self.assertEqual([], checker.check_jar(self.root, jar))
        self.assertEqual(before, (jar.read_bytes(), jar.stat().st_mtime_ns))

    def test_every_missing_mismatched_or_duplicate_generated_file_fails(self):
        self.tree("module", resources=self.binary)
        for name, data in self.binary.items():
            for failure in ("missing", "bytes differ", "duplicate"):
                with self.subTest(name=name, failure=failure):
                    entries = dict(self.binary)
                    extra = []
                    if failure == "missing":
                        del entries[name]
                    elif failure == "bytes differ":
                        entries[name] += b"stale"
                    else:
                        extra = [(f"META-INF/{name}", data)]
                    errors = checker.check_jar(self.root, self.jar(resources=entries, extra=extra))
                    self.assertEqual(1, len(errors))
                    self.assertIn(failure, errors[0])
                    self.assertIn(f"META-INF/{name}", errors[0])
        errors = checker.check_jar(self.root, self.jar(resources={}))
        self.assertEqual(len(self.binary), len(errors))

    def test_conflicting_duplicate_is_also_rejected(self):
        errors = checker.check_jar(self.root, self.jar(extra=[("META-INF/LICENSE.txt", b"foreign")]))
        self.assertIn("duplicate META-INF/LICENSE.txt", errors[0])

    def test_stale_legal_namespaces_and_root_variants_are_rejected(self):
        names = ["META-INF/licenses/source/docs/LICENSE", "META-INF/licenses/removed/NOTICE",
                 "META-INF/dependency-licenses/DEPENDENCIES.txt", "META-INF/THIRD_PARTY.md",
                 "META-INF/LICENSE", "META-INF/LICENSE.md", "META-INF/NOTICE.txt",
                 "META-INF/license.TXT", "META-INF/License-old"]
        errors = checker.check_jar(self.root, self.jar(extra=[(name, b"stale") for name in names]))
        self.assertEqual(len(names), len(errors))
        for name in names:
            self.assertTrue(any(f"unexpected legal entry {name};" in error for error in errors))

    def test_arbitrary_classes_resources_and_directory_records_are_allowed(self):
        extra = [("pkg/Thing.class", b"class"), ("assets/image.png", b"image"),
                 ("META-INF/services/a.Service", b"implementation"), ("META-INF/", b""),
                 ("META-INF/licenses/", b""), ("README.md", b"readme")]
        self.assertEqual([], checker.check_jar(self.root, self.jar(extra=extra)))

    def test_missing_tree_or_required_document_and_empty_license_fail(self):
        jar = self.jar()
        directory = self.root / "module/build/licenses/project"
        for name in ("LICENSE.txt", "NOTICE"):
            (directory / name).unlink()
            with self.assertRaisesRegex(ValueError, f"Missing generated.*{name}"):
                checker.check_jar(self.root, jar)
            self.tree("module")
        for data in (b"", b" \r\n\t", b"\xef\xbb\xbf\n"):
            self.write(directory / "LICENSE.txt", data)
            with self.assertRaisesRegex(ValueError, "Empty generated LICENSE"):
                checker.check_jar(self.root, jar)
        shutil.rmtree(directory)
        with self.assertRaisesRegex(ValueError, "Missing generated legal tree.*rebuild"):
            checker.check_jar(self.root, jar)

    def test_no_static_root_legal_assets_are_consulted(self):
        self.write("LICENSE.txt", b"wrong root license")
        self.write("THIRD_PARTY.md", b"not part of JAR")
        self.write("licenses/source/documentation/LICENSE", b"not part of JAR")
        self.assertEqual([], checker.check_jar(self.root, self.jar()))

    def test_annotations_excludes_docs_and_binary_while_nullaway_source_mit_is_allowed(self):
        self.tree("annotations")
        annotation_jar = "annotations/build/libs/annotations-sources.jar"
        self.assertEqual([], checker.check_jar(self.root, self.jar(annotation_jar)))
        for name in ("licenses/docs/LICENSE", "licenses/example/runtime-1/LICENSE"):
            errors = checker.check_jar(self.root, self.jar(annotation_jar, extra=[(f"META-INF/{name}", b"MIT")]))
            self.assertIn("unexpected legal entry", errors[0])
        source = dict(self.project, **{"licenses/source/nima-scanners-2025/LICENSE": b"Source MIT"})
        self.tree("nullaway", resources=source)
        self.assertEqual([], checker.check_jar(self.root, self.jar("nullaway/build/libs/nullaway-sources.jar", source)))


class ArtifactSelectionTests(JarTestCase):
    def test_known_shadow_outputs_use_complete_runtime_tree(self):
        for module, filename, kind in (
                ("jar-infer/jar-infer-cli", "cli-1.jar", "binary"),
                ("jdk-annotations/astubx-generator-cli", "astubx-1.jar", "binary"),
                ("jdk-javac-plugin", "plugin-1-all.jar", "binary")):
            with self.subTest(module=module):
                self.tree(module)
                self.tree(module, kind, self.binary)
                jar = self.jar(f"{module}/build/libs/{filename}", self.binary)
                self.assertEqual([], checker.check_jar(self.root, jar))
                errors = checker.check_jar(self.root, self.jar(f"{module}/build/libs/{filename}"))
                self.assertEqual(4, len(errors))  # Both root documents plus two runtime texts.
                shutil.rmtree(self.root / module / "build/licenses" / kind)
                with self.assertRaisesRegex(ValueError, f"Missing generated legal tree.*{kind}"):
                    checker.check_jar(self.root, jar)

    def test_excluded_cli_classifiers_and_plain_plugin_use_project_tree(self):
        for module in ("jar-infer/jar-infer-cli", "jdk-annotations/astubx-generator-cli"):
            self.tree(module)
            for suffix in ("nonshadow", "sources", "javadoc"):
                jar = self.jar(f"{module}/build/libs/cli-1-{suffix}.jar")
                self.assertEqual([], checker.check_jar(self.root, jar))
        for module, filename in (("jdk-javac-plugin", "plugin-1.jar"),
                                 ("jdk-javac-plugin", "plugin-1-all-sources.jar"),
                                 ("module", "cli-1-all.jar"),
                                 ("module", "bench-1-jmh.jar")):
            self.tree(module)
            self.assertEqual([], checker.check_jar(self.root, self.jar(f"{module}/build/libs/{filename}")))

    def test_jmh_thin_source_and_javadoc_jars_use_project_tree(self):
        self.tree("jmh")
        for filename in ("bench-1.jar", "bench-1-sources.jar", "bench-1-javadoc.jar"):
            with self.subTest(filename=filename):
                jar = self.jar(f"jmh/build/libs/{filename}")
                self.assertEqual([], checker.check_jar(self.root, jar))
                errors = checker.check_jar(self.root, self.jar(f"jmh/build/libs/{filename}", {}))
                self.assertEqual(2, len(errors))
                self.assertTrue(all("missing META-INF/" in error for error in errors))

    def test_dependency_added_and_removed_is_detected_without_static_inventory(self):
        module = "jar-infer/jar-infer-cli"
        directory = self.tree(module, "binary", self.binary)
        jar = self.jar(f"{module}/build/libs/cli-1.jar", self.binary)
        added = "licenses/new.group/added-2/LICENSE"
        self.write(directory / added, b"New dependency terms")
        errors = checker.check_jar(self.root, jar)
        self.assertEqual(1, len(errors))
        self.assertIn(f"missing META-INF/{added}", errors[0])
        updated = dict(self.binary, **{added: b"New dependency terms"})
        jar = self.jar(f"{module}/build/libs/cli-1.jar", updated)
        self.assertEqual([], checker.check_jar(self.root, jar))
        (directory / added).unlink()
        errors = checker.check_jar(self.root, jar)
        self.assertEqual(1, len(errors))
        self.assertIn(f"unexpected legal entry META-INF/{added}", errors[0])

    def test_binary_tree_may_have_no_separate_dependency_text_files(self):
        module = "jdk-javac-plugin"
        self.tree(module, "binary")
        self.assertEqual([], checker.check_jar(self.root, self.jar(f"{module}/build/libs/plugin-all.jar")))


class CommandLineTests(JarTestCase):
    def test_explicit_jarinfer_test_model_is_rejected_as_a_non_release_artifact(self):
        module = "jar-infer/test-java-lib-jarinfer"
        jar = self.jar(f"{module}/build/libs/test-java-lib-jarinfer.astubx.jar")
        for project_tree in (False, True):
            with self.subTest(project_tree=project_tree):
                if project_tree:
                    self.tree(module)
                status, stdout, stderr = self.run_main(str(jar))
                self.assertEqual(1, status)
                self.assertEqual("", stdout)
                self.assertIn("JarInfer-generated test model is not covered by release licensing", stderr)
                self.assertIn("Gradle-built JARs instead", stderr)
                self.assertNotIn("Traceback", stderr)

    def test_explicit_jmh_fat_jar_is_rejected_even_with_matching_project_resources(self):
        jar = self.jar("jmh/build/libs/bench-1-jmh.jar")
        for project_tree in (False, True):
            with self.subTest(project_tree=project_tree):
                if project_tree:
                    self.tree("jmh")
                status, stdout, stderr = self.run_main(str(jar))
                self.assertEqual(1, status)
                self.assertEqual("", stdout)
                self.assertIn(str(jar), stderr)
                self.assertIn("benchmark is not covered by release licensing", stderr)
                self.assertIn("thin/source JARs instead", stderr)
                self.assertNotIn("Traceback", stderr)

    def test_explicit_paths_lookup_modules_without_git_discovery(self):
        self.tree("nested/module with spaces")
        jars = [self.jar(), self.jar("nested/module with spaces/build/libs/two.jar")]
        with mock.patch.object(checker, "discover_jars", side_effect=AssertionError("No discovery")):
            status, stdout, stderr = self.run_main(*(str(jar) for jar in jars))
        self.assertEqual((0, "JAR license check passed: 2 JAR(s)\n", ""), (status, stdout, stderr))

    def test_reports_all_archives_and_all_missing_resources(self):
        jars = [self.jar("module/build/libs/one.jar", {}), self.jar("module/build/libs/two.jar", {})]
        status, _, stderr = self.run_main(*(str(jar) for jar in jars))
        self.assertEqual(1, status)
        for jar in jars:
            for resource in self.project:
                self.assertIn(f"{jar}: missing META-INF/{resource}", stderr)

    def test_invalid_missing_and_unlocatable_archives_fail_without_tracebacks(self):
        paths = [self.root / "module/build/libs/missing.jar",
                 self.write("module/build/libs/invalid.jar", b"not a ZIP"), self.jar("outside.jar")]
        status, _, stderr = self.run_main(*(str(path) for path in paths))
        self.assertEqual(1, status)
        for path in paths:
            self.assertIn(str(path), stderr)
        self.assertIn("Cannot determine module", stderr)
        self.assertNotIn("Traceback", stderr)

    def test_explicit_module_outside_root_is_rejected(self):
        with self.assertRaisesRegex(ValueError, "outside repository"):
            checker.legal_directory(self.root, self.root.parent / "other/build/libs/artifact.jar")


@unittest.skipUnless(shutil.which("git"), "Git required for temporary repositories")
class DiscoveryTests(JarTestCase):
    def setUp(self):
        super().setUp()
        environment = {key: value for key, value in os.environ.items() if not key.upper().startswith("GIT_")}
        environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
        patcher = mock.patch.dict(os.environ, environment, clear=True)
        patcher.start()
        self.addCleanup(patcher.stop)
        self.git("init", "--quiet")

    def git(self, *arguments):
        """Run Git with isolated global configuration in the disposable root."""
        return subprocess.check_output(["git", *arguments], cwd=self.root, stderr=subprocess.STDOUT)

    def track_build(self, module):
        """Track a descriptor, not its output files."""
        relative = Path(module) / "build.gradle"
        self.write(relative, b"// fixture\n")
        self.git("add", "--", relative.as_posix())
        self.tree(module)

    def test_only_immediate_outputs_of_tracked_modules_are_discovered(self):
        included = []
        for module in (".", "module", "nested/module with spaces", ".hidden/module"):
            self.track_build(module)
            included.append(self.jar(f"{module}/build/libs/library.jar"))
        for suffix in ("sources", "javadoc"):
            included.append(self.jar(f"module/build/libs/library-{suffix}.jar"))
        for module in ("buildSrc", "buildSrc/nested", "gradle/tooling"):
            self.track_build(module)
            self.jar(f"{module}/build/libs/tool.jar")
        self.write("untracked/build.gradle", b"// not tracked")
        for path in ("untracked/build/libs/ignore.jar", "module/build/libs/nested/ignore.jar",
                     "arbitrary/deep/build/libs/ignore.jar", "module/other/libs/ignore.jar"):
            self.jar(path)
        (self.root / "module/build/libs/directory.jar").mkdir()
        with mock.patch.object(Path, "rglob", side_effect=AssertionError("No repository walk")):
            self.assertEqual(sorted(included), checker.discover_jars(self.root))
        status, stdout, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        self.assertIn(f"{len(included)} JAR(s)", stdout)

    def test_development_only_jmh_fat_jars_are_excluded_but_project_jars_are_checked(self):
        self.track_build("jmh")
        self.jar("jmh/build/libs/bench-1-jmh.jar", {})
        self.jar("jmh/build/libs/bench-2-jmh.jar", {})
        included = [self.jar(f"jmh/build/libs/{filename}") for filename in (
            "bench-1.jar", "bench-1-sources.jar", "bench-1-javadoc.jar")]
        self.track_build("module")
        included.append(self.jar("module/build/libs/other-1-jmh.jar"))
        self.assertEqual(sorted(included), checker.discover_jars(self.root))
        status, stdout, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        self.assertIn("4 JAR(s)", stdout)

    def test_jarinfer_test_output_is_excluded_without_hiding_other_model_or_project_jars(self):
        module = "jar-infer/test-java-lib-jarinfer"
        self.track_build(module)
        self.jar(f"{module}/build/libs/test-java-lib-jarinfer.astubx.jar", {})
        included = [self.jar(f"{module}/build/libs/{filename}") for filename in (
            "test-java-lib-jarinfer.jar", "test-java-lib-jarinfer-base.jar",
            "test-java-lib-jarinfer-sources.jar", "another.astubx.jar")]
        self.track_build("another-module")
        included.append(self.jar("another-module/build/libs/test-java-lib-jarinfer.astubx.jar"))
        self.assertEqual(sorted(included), checker.discover_jars(self.root))
        status, stdout, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        self.assertIn("5 JAR(s)", stdout)
        # A missing notice in an actual module JAR must still fail the audit.
        self.jar(f"{module}/build/libs/test-java-lib-jarinfer.jar", {})
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("test-java-lib-jarinfer.jar: missing META-INF/NOTICE", stderr)

    def test_only_jarinfer_test_output_does_not_pass_release_audit(self):
        module = "jar-infer/test-java-lib-jarinfer"
        self.track_build(module)
        self.jar(f"{module}/build/libs/test-java-lib-jarinfer.astubx.jar", {})
        self.assertEqual([], checker.discover_jars(self.root))
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("No JARs found", stderr)

    def test_only_development_benchmarks_does_not_pass_release_audit(self):
        self.track_build("jmh")
        self.jar("jmh/build/libs/bench-1-jmh.jar", {})
        self.assertEqual([], checker.discover_jars(self.root))
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("No JARs found", stderr)

    def test_no_jars_fails_despite_untracked_module(self):
        self.track_build("module")
        self.write("untracked/build.gradle", b"not tracked")
        self.jar("untracked/build/libs/ignore.jar")
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("No JARs found", stderr)

    def test_git_discovery_failure_is_actionable(self):
        error = subprocess.CalledProcessError(128, ["git"], stderr=b"fatal: not a git repository")
        with mock.patch.object(checker.subprocess, "check_output", side_effect=error):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Cannot discover tracked Gradle modules: fatal: not a git repository", stderr)


if __name__ == "__main__":
    unittest.main()
