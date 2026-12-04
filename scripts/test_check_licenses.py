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

"""Standalone tests: python -B -m unittest discover -s scripts -p test_check_licenses.py."""

import hashlib
import importlib.util
import io
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest import mock
import xml.etree.ElementTree as ET


SPEC = importlib.util.spec_from_file_location(
    "check_licenses", Path(__file__).with_name("check_licenses.py")
)
assert SPEC is not None and SPEC.loader is not None
checker = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(checker)


class TemporaryFilesTestCase(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="test-check-licenses-")
        self.addCleanup(temporary.cleanup)
        self.directory = Path(temporary.name)
        self.root = self.directory / "repo"
        self.destination = self.directory / "snapshot"
        self.root.mkdir()
        self.destination.mkdir()
        # No test, including a failing one, may make a real network request.
        patcher = mock.patch.object(
            checker.urllib.request, "urlopen", side_effect=AssertionError("Unexpected network access")
        )
        self.urlopen = patcher.start()
        self.addCleanup(patcher.stop)

    def write(self, name, data=b"working-tree bytes\n"):
        """Create fixture bytes beneath the isolated repository root."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def symlink(self, link, target, directory=False):
        """Skip only when the platform cannot create the requested symlink."""
        try:
            link.symlink_to(target, target_is_directory=directory)
        except (OSError, NotImplementedError) as error:
            self.skipTest(f"Symlinks unavailable: {error}")


@unittest.skipUnless(shutil.which("git"), "Git is required for temporary index tests")
class TrackedSnapshotTests(TemporaryFilesTestCase):
    def setUp(self):
        super().setUp()
        # Do not inherit an enclosing worktree/index or user/system Git settings.
        environment = {key: value for key, value in os.environ.items()
                       if not key.upper().startswith("GIT_")}
        environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
        patcher = mock.patch.dict(os.environ, environment, clear=True)
        patcher.start()
        self.addCleanup(patcher.stop)
        self.git("init", "--quiet")

    def git(self, *arguments):
        """Run Git only against the temporary repository, without user config."""
        return subprocess.check_output(
            ["git", "-c", "core.autocrlf=false", "-c", "core.symlinks=true", *arguments],
            cwd=self.root,
            stderr=subprocess.STDOUT,
        )

    def test_snapshot_uses_tracked_working_tree_bytes_and_hidden_paths(self):
        names = ["source.txt", ".hidden", ".github/workflows/audit.yml", "space in name.txt"]
        for name in names:
            self.write(name, b"staged bytes\n")
        self.git("add", "--", *names)
        for name in names:
            self.write(name, b"edited after staging\x00\xff\r\n")
        self.write("untracked.txt")
        self.write(".github/untracked.yml")
        self.write(".untracked/secret.txt")

        paths = checker.tracked_paths(self.root)
        self.assertEqual({Path(name) for name in names}, set(paths))
        self.assertEqual(len(names), checker.snapshot(self.root, self.destination, paths, []))
        copied = {path.relative_to(self.destination) for path in self.destination.rglob("*")
                  if path.is_file()}
        self.assertEqual({Path(name) for name in names}, copied)
        for name in names:
            self.assertEqual(b"edited after staging\x00\xff\r\n",
                             (self.destination / name).read_bytes())

    def test_tracked_symlink_is_rejected(self):
        target = self.directory / "outside.txt"
        target.write_bytes(b"outside the repository")
        self.symlink(self.root / "link.txt", target)
        self.git("add", "--", "link.txt")
        paths = checker.tracked_paths(self.root)
        self.assertEqual([Path("link.txt")], paths)
        with self.assertRaisesRegex(ValueError, "symlink"):
            checker.snapshot(self.root, self.destination, paths, [])
        self.assertFalse((self.destination / "link.txt").exists())


class SnapshotSafetyTests(TemporaryFilesTestCase):
    def test_absolute_and_parent_traversal_paths_are_rejected_even_if_excluded(self):
        outside = self.directory / "outside.txt"
        outside.write_bytes(b"must not be copied")
        for path in [outside, Path("../outside.txt"), Path("nested/../../outside.txt"),
                     Path("nested/../source.txt")]:
            for excluded in ([], ["*"]):
                with self.subTest(path=path, excluded=excluded):
                    with self.assertRaisesRegex(ValueError, "Unsafe path"):
                        checker.snapshot(self.root, self.destination, [path], excluded)
        self.assertEqual([], list(self.destination.iterdir()))
        self.assertEqual(b"must not be copied", outside.read_bytes())

    @unittest.skipUnless(os.name == "nt", "Windows drive-rooted path semantics")
    def test_windows_drive_rooted_path_cannot_escape_repository(self):
        outside = self.directory / "outside.txt"
        outside.write_bytes(b"must not be copied")
        # A leading backslash without a drive is not absolute according to pathlib,
        # but joining it to a drive-qualified root discards that root's directory.
        rooted = Path(outside.root) / outside.relative_to(outside.anchor)
        with mock.patch.object(checker.shutil, "copyfile") as copy:
            with self.assertRaisesRegex(ValueError, "Unsafe path"):
                checker.snapshot(self.root, self.destination, [rooted], [])
            copy.assert_not_called()
        self.assertEqual(b"must not be copied", outside.read_bytes())

    def test_dangling_symlink_is_rejected(self):
        self.symlink(self.root / "dangling.txt", self.directory / "missing.txt")
        with self.assertRaisesRegex(ValueError, "symlink"):
            checker.snapshot(self.root, self.destination, [Path("dangling.txt")], [])

    def test_symlinked_parent_cannot_escape_repository(self):
        outside = self.directory / "outside"
        outside.mkdir()
        (outside / "secret.txt").write_bytes(b"must not be copied")
        self.symlink(self.root / "linked", outside, directory=True)
        with self.assertRaisesRegex(ValueError, "symlink|Unsafe path"):
            checker.snapshot(self.root, self.destination, [Path("linked/secret.txt")], [])
        self.assertFalse((self.destination / "linked/secret.txt").exists())


class ExclusionTests(TemporaryFilesTestCase):
    def test_exclusion_parser_strips_whitespace_comments_and_blank_lines(self):
        self.write("config/license-exclusions.txt",
                   b"# reason\n\n  # indented comment\n  NOTICE  \nlicenses/*\n\t\n")
        self.assertEqual(["NOTICE", "licenses/*"], checker.exclusions(self.root))

    def test_repository_exclusions_are_exact_reviewed_patterns(self):
        self.assertEqual([
            "LICENSE.txt",
            "NOTICE",
            "licenses/*",
            "AGENTS.md",
            "CLAUDE.md",
            "renovate.json",
            ".github/third-party/calcite/sql-select-operator-hints.patch",
            ".github/third-party/spring-framework/37528-content-caching-response-wrapper.patch",
            "gradle/wrapper/gradle-wrapper.jar",
            "nullaway/src/main/resources/jspecify-jdk.astubx",
            "jar-infer/android-jarinfer-models-sdk28/src/main/resources/jarinfer.astubx",
            "jar-infer/android-jarinfer-models-sdk29/src/main/resources/jarinfer.astubx",
            "jar-infer/android-jarinfer-models-sdk30/src/main/resources/jarinfer.astubx",
            "jar-infer/android-jarinfer-models-sdk31/src/main/resources/jarinfer.astubx",
            "jar-infer/jar-infer-lib/src/test/resources/testKeyStore.jks",
            "sample-app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
            "sample-app/src/main/res/mipmap-xxhdpi/ic_launcher_round.png",
        ], checker.exclusions(Path(__file__).resolve().parents[1]))

    def test_globs_exclude_only_reviewed_paths_not_extensions_or_unknown_files(self):
        excluded = checker.exclusions(Path(__file__).resolve().parents[1])
        omitted = [pattern for pattern in excluded if pattern != "licenses/*"]
        omitted += ["licenses/upstream.txt", "licenses/nested/NOTICE"]
        included = [
            "src/Main.java", ".github/workflows/check.yml", "new-module/NOTICE",
            "new-module/LICENSE.txt", "licenses-backup/upstream.txt", "Renovate.json",
            "new-module/settings.json", "new-module/dependency.jar", "new-module/model.astubx",
            "new-module/testKeyStore.jks", "new-module/image.png", "new-module/change.patch",
            ".github/third-party/calcite/new.patch", ".github/third-party/new-project/source.java",
            "gradle/wrapper/other.jar", "sample-app/src/main/res/mipmap-xxhdpi/new.png",
            "new-module/payload.unknown-extension",
        ]
        for name in omitted + included:
            self.write(name)
        count = checker.snapshot(self.root, self.destination,
                                 [Path(name) for name in omitted + included], excluded)
        self.assertEqual(len(included), count)
        copied = {path.relative_to(self.destination).as_posix()
                  for path in self.destination.rglob("*") if path.is_file()}
        self.assertEqual(set(included), copied)


class ViolationsTests(TemporaryFilesTestCase):
    def report(self, xml):
        """Write a RAT-shaped report without invoking Java or downloading RAT."""
        path = self.directory / "rat-report.xml"
        path.write_text(xml, encoding="utf-8")
        return path

    def test_unapproved_unknown_and_missing_approvals_are_violations(self):
        report = self.report('''<rat-report>
          <resource name="approved.java"><license-approval name="true"/></resource>
          <resource name="unapproved.java"><license-family name="GPL"/>
            <license-approval name="false"/></resource>
          <resource name="unknown.weird"><header-type name="?????"/>
            <license-approval name="false"/></resource>
          <resource name="missing.java"><license-family name="Apache"/></resource>
          <resource name="empty.java"><license-approval/></resource>
          <resource name="unknown-approval.java"><license-approval name="unknown"/></resource>
          <resource name="wrong-case.java"><license-approval name="True"/></resource>
          <resource name="empty-approval.java"><license-approval name=""/></resource>
        </rat-report>''')
        self.assertEqual([
            "unapproved.java", "unknown.weird", "missing.java", "empty.java",
            "unknown-approval.java", "wrong-case.java", "empty-approval.java",
        ], checker.violations(report))

    def test_all_approved_resources_pass_including_hidden_and_escaped_names(self):
        report = self.report('''<rat-report>
          <resource name=".github/workflows/audit.yml"><license-approval name="true"/></resource>
          <resource name="space &amp; unicode-\u00e9.java"><license-approval name="true"/></resource>
        </rat-report>''')
        self.assertEqual([], checker.violations(report))

    def test_empty_resource_report_is_rejected(self):
        for xml in ("<rat-report/>", "<rat-report><statistics/></rat-report>"):
            with self.subTest(xml=xml):
                with self.assertRaisesRegex(ValueError, "no resources"):
                    checker.violations(self.report(xml))

    def test_empty_or_malformed_xml_is_rejected(self):
        for xml in ("", "<rat-report>"):
            with self.subTest(xml=xml):
                with self.assertRaises(ET.ParseError):
                    checker.violations(self.report(xml))


class PinnedCacheTests(TemporaryFilesTestCase):
    def setUp(self):
        super().setUp()
        self.jar_bytes = b"fake RAT jar used only by isolated tests\x00\xff"
        patcher = mock.patch.object(checker, "RAT_SHA256",
                                    hashlib.sha256(self.jar_bytes).hexdigest())
        patcher.start()
        self.addCleanup(patcher.stop)
        self.jar = self.destination / f"apache-rat-{checker.RAT_VERSION}.jar"

    def download(self, data):
        """Provide a context-managed response while keeping all network access mocked."""
        self.urlopen.side_effect = None
        self.urlopen.return_value = io.BytesIO(data)

    def test_valid_cached_jar_is_reused_without_network(self):
        self.jar.write_bytes(self.jar_bytes)
        self.assertEqual(self.jar, checker.rat_jar(self.destination))
        self.assertEqual(self.jar_bytes, self.jar.read_bytes())
        self.urlopen.assert_not_called()

    def test_cache_checksum_is_revalidated_on_every_call(self):
        self.jar.write_bytes(self.jar_bytes)
        self.assertEqual(self.jar, checker.rat_jar(self.destination))
        for damaged in (b"tampered cache", b""):
            with self.subTest(damaged=damaged):
                self.jar.write_bytes(damaged)
                with self.assertRaisesRegex(ValueError, "checksum mismatch"):
                    checker.rat_jar(self.destination)
                self.assertEqual(damaged, self.jar.read_bytes())
        self.urlopen.assert_not_called()

    def test_valid_download_uses_pinned_url_timeout_and_is_cached(self):
        self.download(self.jar_bytes)
        self.assertEqual(self.jar, checker.rat_jar(self.destination))
        self.assertEqual(self.jar_bytes, self.jar.read_bytes())
        self.assertEqual(self.jar, checker.rat_jar(self.destination))
        self.urlopen.assert_called_once_with(checker.RAT_URL, timeout=60)
        self.assertTrue(self.urlopen.return_value.closed)

    def test_bad_download_is_rejected_without_poisoning_cache(self):
        for data in (b"wrong jar", b""):
            with self.subTest(data=data):
                self.download(data)
                with self.assertRaisesRegex(ValueError, "pinned SHA-256"):
                    checker.rat_jar(self.destination)
                self.assertFalse(self.jar.exists())
                self.assertTrue(self.urlopen.return_value.closed)
        self.download(self.jar_bytes)
        self.assertEqual(self.jar, checker.rat_jar(self.destination))

    def test_download_error_does_not_create_cache(self):
        self.urlopen.side_effect = OSError("simulated network failure")
        with self.assertRaisesRegex(OSError, "simulated network failure"):
            checker.rat_jar(self.destination)
        self.assertFalse(self.jar.exists())
        self.urlopen.assert_called_once_with(checker.RAT_URL, timeout=60)


if __name__ == "__main__":
    unittest.main()
