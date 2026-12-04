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

"""Run: python -B -m unittest discover -s scripts -p test_source_distribution_licenses.py."""

import contextlib
import importlib.util
import io
import os
from pathlib import Path
import shutil
import subprocess
import tarfile
import tempfile
import unittest
from unittest import mock


SPEC = importlib.util.spec_from_file_location(
    "create_source_distribution", Path(__file__).with_name("create_source_distribution.py"))
assert SPEC is not None and SPEC.loader is not None
creator = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(creator)


def read_member(archive: tarfile.TarFile, name: str) -> bytes:
    """Read an expected file member, asserting that it has extractable contents."""
    member = archive.extractfile(name)
    assert member is not None
    with member:
        return member.read()


class SourceTestCase(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory(prefix="test-source-distribution-")
        self.addCleanup(temporary.cleanup)
        self.root = Path(temporary.name).resolve()
        self.licenses = self.root / "build/licenses/source"
        self.output = self.root / "build/distributions/source.tar.gz"
        self.project_license = b"Apache License\r\nVersion 2.0, January 2004\r\n"
        self.write("LICENSE.txt", self.project_license)
        self.generated = {
            "LICENSE.txt": b"Generated Apache license\r\nSource inclusions under MIT\n",
            "NOTICE": b"Generated source notice\n",
            "licenses/example/source-1/LICENSE": b"Original upstream MIT\r\n\x00\xff",
            "licenses/example/source-1/NOTICE": b"Original upstream notice\n",
        }
        for name, data in self.generated.items():
            self.write(self.licenses / name, data)

    def write(self, name, data):
        """Create a disposable fixture, including binary legal text."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def run_main(self, epoch=None):
        """Run the public CLI entry with a temporary root and deterministic environment."""
        environment = dict(os.environ)
        environment.pop("SOURCE_DATE_EPOCH", None)
        if epoch is not None:
            environment["SOURCE_DATE_EPOCH"] = epoch
        stdout, stderr = io.StringIO(), io.StringIO()
        with mock.patch.object(creator, "ROOT", self.root), mock.patch.dict(os.environ, environment, clear=True):
            with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
                status = creator.main(["--licenses", str(self.licenses), "--output", str(self.output)])
        return status, stdout.getvalue(), stderr.getvalue()

    def mock_index(self, records):
        """Supply raw staged Git entries without needing unsafe files on the host OS."""
        raw = b"".join(mode + b" " + b"0" * 40 + b" " + stage + b"\t" + name + b"\0"
                       for mode, stage, name in records)
        return mock.patch.object(creator.subprocess, "check_output", return_value=raw)


class ValidationTests(SourceTestCase):
    def test_index_parser_preserves_tabs_newlines_and_spaces(self):
        name = b"name with spaces\tand\nnewline.txt"
        with self.mock_index([(b"100644", b"0", name)]):
            self.assertEqual({os.fsdecode(name): "100644"}, creator.tracked_files(self.root))

    def test_rejects_unsafe_git_member_paths(self):
        for name in (b"../escape", b"a/../escape", b"/absolute", b"C:/absolute", b"a\\b",
                     b"a//b", b"./file", b"a/./b", b"file/", b"", b"a:stream"):
            with self.subTest(name=name), self.mock_index([(b"100644", b"0", name)]):
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Unsafe archive path", stderr)
                self.assertFalse(self.output.exists())

    def test_rejects_nonzero_stages_even_for_replaced_root_license(self):
        for stage in (b"1", b"2", b"3"):
            with self.subTest(stage=stage), self.mock_index([(b"100644", stage, b"LICENSE.txt")]):
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Unmerged tracked file LICENSE.txt", stderr)

    def test_rejects_submodules_and_unsupported_git_modes(self):
        for mode in (b"160000", b"040000", b"100600"):
            with self.subTest(mode=mode), self.mock_index([(mode, b"0", b"component")]):
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Unsupported Git mode", stderr)

    def test_rejects_malformed_and_duplicate_git_records(self):
        with mock.patch.object(creator.subprocess, "check_output", return_value=b"not a staged record\0"):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Invalid git ls-files", stderr)
        with self.mock_index([(b"100644", b"0", b"file")] * 2):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Duplicate tracked path", stderr)

    def test_missing_tree_and_each_root_document_fail(self):
        with self.mock_index([]):
            for name, data in self.generated.items():
                if name not in {"LICENSE.txt", "NOTICE"}:
                    continue
                path = self.licenses / name
                path.unlink()
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn(f"Missing generated {path}", stderr)
                path.write_bytes(data)
            shutil.rmtree(self.licenses)
            status, _, stderr = self.run_main()
            self.assertEqual(1, status)
            self.assertIn("Missing or symlinked generated legal tree", stderr)
        self.assertFalse(self.output.exists())

    def test_empty_or_whitespace_license_fails(self):
        with self.mock_index([]):
            for data in (b"", b" \r\n\t", b"\xef\xbb\xbf\n"):
                self.write(self.licenses / "LICENSE.txt", data)
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Empty generated LICENSE.txt", stderr)

    def test_missing_canonical_project_license_fails(self):
        (self.root / "LICENSE.txt").unlink()
        with self.mock_index([]):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Missing or non-regular project-only license", stderr)
        self.assertIn("LICENSE.txt", stderr)
        self.assertFalse(self.output.exists())

    def test_empty_canonical_project_license_fails_without_falling_back(self):
        for name in ("LICENSE.txt", "LICENSE-project.txt"):
            for data in (b"", b" \r\n\t", b"\xef\xbb\xbf\n"):
                with self.subTest(name=name, data=data), self.mock_index([]):
                    self.write("LICENSE.txt", self.project_license)
                    self.write(name, data)
                    status, _, stderr = self.run_main()
                    self.assertEqual(1, status)
                    self.assertIn("Empty project-only license", stderr)
                    self.assertIn(name, stderr)
                    self.assertFalse(self.output.exists())

    def test_non_regular_preserved_license_fails_without_falling_back(self):
        (self.root / "LICENSE-project.txt").mkdir()
        with self.mock_index([]):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Missing or non-regular project-only license", stderr)
        self.assertIn("LICENSE-project.txt", stderr)
        self.assertFalse(self.output.exists())

    def test_generated_preserved_license_is_rejected(self):
        self.write(self.licenses / "LICENSE-project.txt", b"Rendered text must not override canonical base")
        with self.mock_index([]):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Generated legal tree must not contain", stderr)
        self.assertIn("LICENSE-project.txt", stderr)
        self.assertFalse(self.output.exists())

    def test_exact_generated_tracked_collision_fails(self):
        name = "licenses/example/source-1/LICENSE"
        self.write(name, b"Tracked license must not be overwritten")
        with self.mock_index([(b"100644", b"0", name.encode())]):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn(f"collide with tracked source paths: {name}", stderr)
        self.assertFalse(self.output.exists())

    def test_file_directory_collisions_in_either_direction_fail(self):
        for name in ("licenses", "LICENSE.txt/child", "LICENSE-project.txt/child",
                     "licenses/example/source-1/LICENSE/child"):
            with self.subTest(name=name), self.mock_index([(b"100644", b"0", name.encode())]):
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Archive path collision", stderr)
                self.assertFalse(self.output.exists())

    def test_unsafe_symlink_placeholder_targets_fail(self):
        for target in (b"../escape", b"/absolute", b"C:/windows", b"a\\b", b"", b"bad\x00target"):
            self.write("link", target)
            with self.subTest(target=target), self.mock_index([(b"120000", b"0", b"link")]):
                status, _, stderr = self.run_main()
                self.assertEqual(1, status)
                self.assertIn("Unsafe symlink target", stderr)
                self.assertFalse(self.output.exists())

    def test_actual_symlink_reads_readlink_without_os_symlink_permission(self):
        link = self.write("link", b"placeholder content should not be used")
        original = Path.is_symlink
        with self.mock_index([(b"120000", b"0", b"link")]), mock.patch.object(
                Path, "is_symlink", lambda path: path == link or original(path)), mock.patch.object(
                creator.os, "readlink", return_value="LICENSE.txt") as readlink:
            status, _, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        readlink.assert_called_once_with(link)
        with tarfile.open(self.output, "r:gz") as archive:
            self.assertTrue(archive.getmember("link").issym())
            self.assertEqual("LICENSE.txt", archive.getmember("link").linkname)

    def test_generated_symlink_is_rejected_without_os_symlink_permission(self):
        link = self.licenses / "NOTICE"
        original = Path.is_symlink
        with self.mock_index([]), mock.patch.object(
                Path, "is_symlink", lambda path: path == link or original(path)):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Symlink in generated legal tree", stderr)

    def test_missing_tracked_file_is_not_silently_omitted(self):
        with self.mock_index([(b"100644", b"0", b"missing")]):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Expected regular working-tree file", stderr)

    def test_regular_index_mode_does_not_follow_working_tree_symlink(self):
        path = self.write("source", b"placeholder")
        original = Path.is_symlink
        with self.mock_index([(b"100644", b"0", b"source")]), mock.patch.object(
                Path, "is_symlink", lambda candidate: candidate == path or original(candidate)):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Expected regular working-tree file", stderr)

    def test_invalid_source_date_epoch_is_actionable(self):
        for epoch in ("not-a-number", "-1", "4294967296"):
            with self.subTest(epoch=epoch), self.mock_index([]):
                status, _, stderr = self.run_main(epoch)
                self.assertEqual(1, status)
                self.assertIn("Source distribution failed", stderr)
                self.assertNotIn("Traceback", stderr)

    def test_git_failure_is_actionable(self):
        error = subprocess.CalledProcessError(128, ["git"], stderr=b"fatal: not a git repository")
        with mock.patch.object(creator.subprocess, "check_output", side_effect=error):
            status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Cannot list tracked source files: fatal: not a git repository", stderr)


@unittest.skipUnless(shutil.which("git"), "Git required for temporary repositories")
class GitArchiveTests(SourceTestCase):
    def setUp(self):
        super().setUp()
        environment = {key: value for key, value in os.environ.items() if not key.upper().startswith("GIT_")}
        environment.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull)
        patcher = mock.patch.dict(os.environ, environment, clear=True)
        patcher.start()
        self.addCleanup(patcher.stop)
        self.git("init", "--quiet")
        self.git("config", "core.autocrlf", "false")
        self.git("config", "core.symlinks", "false")
        self.git("config", "core.filemode", "false")

    def git(self, *arguments, data=None):
        """Use an isolated real index without commits, identity, hooks, or OS links."""
        return subprocess.check_output(["git", *arguments], cwd=self.root, input=data, stderr=subprocess.STDOUT)

    def track(self, name, data, mode="100644"):
        """Create a regular placeholder and set its Git mode independently of the OS."""
        self.write(name, data)
        if mode == "120000":
            oid = self.git("hash-object", "-w", "--stdin", data=data).decode().strip()
            self.git("update-index", "--add", "--cacheinfo", mode, oid, name)
        else:
            self.git("add", "--", name)
            self.git("update-index", "--chmod=+x" if mode == "100755" else "--chmod=-x", "--", name)

    def test_archive_uses_index_membership_modes_and_working_bytes(self):
        self.track("LICENSE.txt", self.project_license)
        self.track("NOTICE", b"Tracked root notice replaced")
        self.track("zeta.txt", b"Staged bytes")
        self.write("zeta.txt", b"Current unstaged bytes\r\n\x00\xff")
        self.track("scripts/run", b"#!/bin/sh\necho fixture\n", "100755")
        self.track("dir/link", b"../LICENSE.txt", "120000")
        self.write("dir/link", b"../NOTICE")  # Current placeholder, not the staged target.
        self.track("licenses/source/docs/LICENSE", b"Tracked source material")
        self.track("licenses/exceptions/component/LICENSE", b"Tracked exception")
        self.track("name with spaces.txt", b"NUL-delimited membership")
        self.write("untracked.txt", b"must not ship")
        self.write(".gradle/cache.bin", b"must not ship")
        self.write("build/distributions/old.tar.gz", b"must not ship")
        self.write("licenses/untracked/LICENSE", b"must not ship")
        original = Path.rglob

        def scoped_walk(path, pattern):
            """Forbid a source walk while allowing the generated legal tree walk."""
            self.assertEqual(self.licenses, path)
            return original(path, pattern)

        with mock.patch.object(Path, "rglob", scoped_walk):
            status, stdout, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        expected = set(self.generated) | {"LICENSE-project.txt", "zeta.txt", "scripts/run", "dir/link",
                                        "licenses/source/docs/LICENSE",
                                        "licenses/exceptions/component/LICENSE", "name with spaces.txt"}
        self.assertIn(f"({len(expected)} files)", stdout)
        with tarfile.open(self.output, "r:gz") as archive:
            self.assertEqual(sorted(expected), archive.getnames())
            for name, data in self.generated.items():
                self.assertEqual(data, read_member(archive, name))
            self.assertEqual(self.project_license, read_member(archive, "LICENSE-project.txt"))
            self.assertEqual(b"Current unstaged bytes\r\n\x00\xff", read_member(archive, "zeta.txt"))
            self.assertEqual(0o755, archive.getmember("scripts/run").mode)
            self.assertEqual(0o644, archive.getmember("zeta.txt").mode)
            link = archive.getmember("dir/link")
            self.assertTrue(link.issym())
            self.assertEqual("../NOTICE", link.linkname)
            self.assertEqual(0, link.size)
            for member in archive.getmembers():
                self.assertEqual((0, 0, "", "", 0),
                                 (member.uid, member.gid, member.uname, member.gname, member.mtime))

    def test_preserved_project_license_prevents_documentation_terms_leaking_on_rearchive(self):
        self.track("LICENSE.txt", self.project_license)
        rendered = self.project_license + b"Documentation component: docs:theme:1 under MIT\n"
        self.write(self.licenses / "LICENSE.txt", rendered)
        status, _, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        first = self.output.read_bytes()
        self.assertFalse((self.root / "LICENSE-project.txt").exists())
        self.assertEqual(self.project_license, (self.root / "LICENSE.txt").read_bytes())
        with tarfile.open(self.output, "r:gz") as archive:
            self.assertEqual(rendered, read_member(archive, "LICENSE.txt"))
            canonical = read_member(archive, "LICENSE-project.txt")
            self.assertEqual(self.project_license, canonical)
            self.assertNotIn(b"Documentation", canonical)
            self.assertNotIn(b"MIT", canonical)
            # Simulate the root legal files of an extracted source release.
            for name in ("LICENSE.txt", "NOTICE", "LICENSE-project.txt"):
                self.write(name, read_member(archive, name))
        for tracked in (False, True):
            with self.subTest(canonical_tracked=tracked):
                if tracked:
                    self.track("LICENSE-project.txt", b"Staged stale license", "100755")
                    self.write("LICENSE-project.txt", canonical)
                status, _, stderr = self.run_main()
                self.assertEqual(0, status, stderr)
                self.assertEqual(first, self.output.read_bytes())
                self.assertEqual(rendered, (self.root / "LICENSE.txt").read_bytes())
                self.assertEqual(canonical, (self.root / "LICENSE-project.txt").read_bytes())
                with tarfile.open(self.output, "r:gz") as archive:
                    self.assertEqual(1, archive.getnames().count("LICENSE-project.txt"))
                    self.assertEqual(0o644, archive.getmember("LICENSE-project.txt").mode)
                    self.assertEqual(canonical, read_member(archive, "LICENSE-project.txt"))

    def test_gzip_and_tar_are_deterministic_independent_of_filesystem_mtime_and_output_name(self):
        self.track("file", b"working bytes")
        status, _, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        first = self.output.read_bytes()
        self.assertEqual(b"\0\0\0\0", first[4:8])
        os.utime(self.root / "file", (123456, 123456))
        self.output = self.output.with_name("renamed.tar.gz")
        status, _, stderr = self.run_main()
        self.assertEqual(0, status, stderr)
        self.assertEqual(first, self.output.read_bytes())

    def test_source_date_epoch_sets_all_record_and_gzip_timestamps(self):
        self.track("file", b"data")
        status, _, stderr = self.run_main("123456789")
        self.assertEqual(0, status, stderr)
        self.assertEqual(123456789, int.from_bytes(self.output.read_bytes()[4:8], "little"))
        with tarfile.open(self.output, "r:gz") as archive:
            self.assertTrue(all(member.mtime == 123456789 for member in archive.getmembers()))

    def test_actual_unmerged_index_is_rejected(self):
        oid = self.git("hash-object", "-w", "--stdin", data=b"base").decode().strip()
        line = f"100644 {oid} 1\tconflict\n".encode()
        self.git("update-index", "--index-info", data=line)
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Unmerged tracked file conflict", stderr)

    def test_actual_gitlink_is_rejected(self):
        # Git accepts a syntactically valid object id for a gitlink without an object.
        self.git("update-index", "--add", "--cacheinfo", "160000", "1" * 40, "submodule")
        status, _, stderr = self.run_main()
        self.assertEqual(1, status)
        self.assertIn("Unsupported Git mode 160000", stderr)


if __name__ == "__main__":
    unittest.main()
