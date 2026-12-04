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

"""Standalone tests: python -B -m unittest discover -s scripts -p test_update_license_headers.py."""

import contextlib
import importlib.util
import io
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest import mock


SPEC = importlib.util.spec_from_file_location(
    "update_license_headers", Path(__file__).with_name("update_license_headers.py")
)
assert SPEC is not None and SPEC.loader is not None
updater = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(updater)

ASF_TEXT = '''Licensed to the Apache Software Foundation (ASF) under one or more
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
limitations under the License.'''

UBER_COPYRIGHT = "Copyright (c) 2017 Uber Technologies, Inc."
APACHE_TEXT = '''Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.'''
MIT_TEXT = '''Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in
all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
THE SOFTWARE.'''
BODIES = {
    "block": "package example;\n\nclass Example {}\n",
    "hash": "value = 'caf\u00e9'\n",
    "markup": "<project><name>Example</name></project>\n",
}


def comment(text, style, newline="\n"):
    """Render independent fixtures without using the implementation's renderer."""
    lines = text.split("\n")
    if style == "block":
        lines = ["/*"] + [" * " + line if line else " *" for line in lines] + [" */"]
    elif style == "hash":
        lines = ["# " + line if line else "#" for line in lines]
    elif style == "markup":
        lines = ["<!--"] + lines + ["-->"]
    else:
        raise AssertionError("Unknown fixture style: " + style)
    return newline.join(lines)


def uber_header(style, license_text=APACHE_TEXT, newline="\n"):
    """Construct a complete Uber-owned license fixture."""
    return comment(UBER_COPYRIGHT + "\n\n" + license_text, style, newline)


class UpdateHeaderTests(unittest.TestCase):
    def test_render_header_matches_standard_asf_text(self):
        for style in BODIES:
            for newline in ("\n", "\r\n"):
                with self.subTest(style=style, newline=repr(newline)):
                    self.assertEqual(
                        comment(ASF_TEXT, style, newline),
                        updater.render_header(style, newline),
                    )

    def test_replace_uber_apache_and_mit_headers(self):
        for style, body in BODIES.items():
            for license_text in (APACHE_TEXT, MIT_TEXT):
                with self.subTest(style=style, license=license_text[:20]):
                    original = uber_header(style, license_text) + "\n\n" + body
                    self.assertEqual(
                        comment(ASF_TEXT, style) + "\n\n" + body,
                        updater.update_header(original, style),
                    )

    def test_missing_headers_across_comment_styles(self):
        for style, body in BODIES.items():
            with self.subTest(style=style):
                self.assertEqual(
                    comment(ASF_TEXT, style) + "\n\n" + body,
                    updater.update_header(body, style),
                )

    def test_empty_files_receive_headers(self):
        for style in BODIES:
            with self.subTest(style=style):
                self.assertEqual(
                    comment(ASF_TEXT, style) + "\n\n",
                    updater.update_header("", style),
                )

    def test_nonlicense_leading_comments_are_preserved(self):
        for style, body in BODIES.items():
            with self.subTest(style=style):
                original = comment("Keep this explanatory comment exactly.", style) + "\n\n" + body
                self.assertEqual(
                    comment(ASF_TEXT, style) + "\n\n" + original,
                    updater.update_header(original, style),
                )

    def test_adjacent_hash_body_comment_is_not_part_of_license(self):
        body = "# Keep this configuration explanation.\nvalue = 42\n"
        original = uber_header("hash") + "\n" + body
        self.assertEqual(
            comment(ASF_TEXT, "hash") + "\n" + body,
            updater.update_header(original, "hash"),
        )

    def test_third_party_and_mixed_copyright_headers_are_unchanged(self):
        owners = (
            "Copyright 2014 Google Inc. All Rights Reserved.",
            "Copyright (c) 2025 Nima Karimipour",
            "Copyright 2014 Google Inc. All Rights Reserved.\n\n"
            "Modifications copyright (C) 2017 Uber Technologies, Inc.",
            UBER_COPYRIGHT + "\nCopyright 2014 Google Inc. All Rights Reserved.",
        )
        for style, body in BODIES.items():
            for owner in owners:
                for license_text in (APACHE_TEXT, MIT_TEXT):
                    with self.subTest(style=style, owner=owner, license=license_text[:20]):
                        original = comment(owner + "\n\n" + license_text, style) + "\n\n" + body
                        self.assertEqual(original, updater.update_header(original, style))

    def test_license_only_and_spdx_comments_are_unchanged(self):
        for style, body in BODIES.items():
            for notice in (APACHE_TEXT, "SPDX-License-Identifier: BSD-3-Clause"):
                with self.subTest(style=style, notice=notice[:30]):
                    original = comment(notice, style) + "\n\n" + body
                    self.assertEqual(original, updater.update_header(original, style))

    def test_existing_asf_headers_are_unchanged(self):
        for style, body in BODIES.items():
            with self.subTest(style=style):
                original = comment(ASF_TEXT, style) + "\n\n" + body
                self.assertEqual(original, updater.update_header(original, style))

    def test_unrecognized_uber_license_requires_manual_review(self):
        for style in BODIES:
            with self.subTest(style=style):
                original = comment(UBER_COPYRIGHT + "\nAll rights reserved.", style)
                with self.assertRaisesRegex(ValueError, "review manually"):
                    updater.update_header(original, style)

    def test_idempotence_after_insertion_and_replacement(self):
        for style, body in BODIES.items():
            for original in (
                body,
                comment("An ordinary leading comment.", style) + "\n" + body,
                uber_header(style) + "\n\n" + body,
                uber_header(style, MIT_TEXT) + "\n\n" + body,
            ):
                with self.subTest(style=style, original=original[:60]):
                    updated = updater.update_header(original, style)
                    self.assertEqual(updated, updater.update_header(updated, style))
                    self.assertEqual(1, updated.count(ASF_TEXT.splitlines()[0]))

    def test_shebang_and_xml_declaration_remain_first(self):
        for style, prefix in (
            ("hash", "#!/usr/bin/env python3\n"),
            ("markup", '<?xml version="1.0" encoding="UTF-8"?>\n'),
        ):
            for old_header in ("", uber_header(style) + "\n\n"):
                with self.subTest(style=style, replacement=bool(old_header)):
                    original = prefix + old_header + BODIES[style]
                    self.assertEqual(
                        prefix + comment(ASF_TEXT, style) + "\n\n" + BODIES[style],
                        updater.update_header(original, style),
                    )

    def test_prefix_without_final_newline(self):
        for style, prefix in (
            ("hash", "#!/bin/sh"),
            ("markup", '<?xml version="1.0"?>'),
        ):
            with self.subTest(style=style):
                updated = updater.update_header(prefix, style)
                self.assertEqual(prefix + "\n" + comment(ASF_TEXT, style) + "\n\n", updated)
                self.assertEqual(updated, updater.update_header(updated, style))

    def test_blank_line_after_shebang_does_not_hide_existing_header(self):
        prefix = "#!/usr/bin/env python3\n\n"
        original = prefix + uber_header("hash") + "\n\n" + BODIES["hash"]
        self.assertEqual(
            prefix + comment(ASF_TEXT, "hash") + "\n\n" + BODIES["hash"],
            updater.update_header(original, "hash"),
        )

    def test_existing_asf_header_after_blank_shebang_separator_is_unchanged(self):
        original = "#!/bin/sh\n\n" + comment(ASF_TEXT, "hash") + "\n\necho ok\n"
        self.assertEqual(original, updater.update_header(original, "hash"))

    def test_bom_and_crlf_survive_insertion_and_replacement(self):
        for style in BODIES:
            for prefix in ("", "\ufeff"):
                for prolog in ("", "#!/bin/sh\r\n" if style == "hash" else
                               '<?xml version="1.0"?>\r\n' if style == "markup" else ""):
                    for old_header in ("", uber_header(style, MIT_TEXT, "\r\n") + "\r\n\r\n"):
                        with self.subTest(style=style, bom=bool(prefix), prolog=prolog,
                                          replacement=bool(old_header)):
                            body = BODIES[style].replace("\n", "\r\n")
                            original = prefix + prolog + old_header + body
                            expected = prefix + prolog + comment(ASF_TEXT, style, "\r\n") + "\r\n\r\n" + body
                            updated = updater.update_header(original, style)
                            self.assertEqual(expected.encode("utf-8"), updated.encode("utf-8"))
                            self.assertNotIn("\n", updated.replace("\r\n", ""))
                            self.assertEqual(updated, updater.update_header(updated, style))

    def test_body_whitespace_and_missing_final_newline_are_preserved(self):
        for style in BODIES:
            for body in ("\tvalue  =  42;  ", "\n\n\tvalue = 'caf\u00e9';\r\n\n"):
                with self.subTest(style=style, body=repr(body)):
                    newline = "\r\n" if "\r\n" in body else "\n"
                    original = uber_header(style, newline=newline) + newline + newline + body
                    self.assertEqual(
                        comment(ASF_TEXT, style, newline) + newline + newline + body,
                        updater.update_header(original, style),
                    )

    def test_embedded_java_test_sources_and_license_strings_are_untouched(self):
        body = (
            'package example;\nclass Tests {\n'
            '  String source = """\n'
            '      package fixture;\n'
            '      // BUG: Diagnostic contains: dereferenced expression\n'
            '      class Fixture {}\n'
            '      """;\n'
            '  String oldHeader = """\n' + uber_header("block", MIT_TEXT) + '\n      """;\n'
            '  String line = "Fixture.java:3";\n'
            '  String offset = "<offset>246</offset>";\n}\n'
        )
        for leading_header in ("", uber_header("block") + "\n\n"):
            with self.subTest(replacement=bool(leading_header)):
                self.assertEqual(
                    comment(ASF_TEXT, "block") + "\n\n" + body,
                    updater.update_header(leading_header + body, "block", is_java=True),
                )

    def test_post_package_uber_mit_migrates_original_and_asf_sources(self):
        for newline in ("\n", "\r\n"):
            for bom in ("", "\ufeff"):
                for leading in ("", comment(ASF_TEXT, "block", newline) + newline * 2,
                                uber_header("block", newline=newline) + newline * 2,
                                uber_header("block", MIT_TEXT, newline) + newline * 2):
                    for year in ("2017", "2019", "2024"):
                        for after_notice in (newline, newline * 2):
                            with self.subTest(newline=repr(newline), bom=bool(bom),
                                              leading=leading[:50], year=year,
                                              after_notice=repr(after_notice)):
                                package = "package example.handlers;" + newline * 2
                                body = "import example.Other;" + newline + "class Example {}"
                                notice = uber_header("block", MIT_TEXT, newline).replace("2017", year)
                                original = bom + leading + package + notice + after_notice + body
                                expected = (bom + comment(ASF_TEXT, "block", newline)
                                            + newline * 2 + package + body)
                                updated = updater.update_header(original, "block", is_java=True)
                                self.assertEqual(expected, updated)
                                self.assertEqual(updated, updater.update_header(
                                    updated, "block", is_java=True))
                                self.assertEqual(1, updated.count(ASF_TEXT.splitlines()[0]))

    def test_post_package_mit_title_and_adjacent_body_comment(self):
        notice = comment("MIT License\n\n" + UBER_COPYRIGHT + "\n\n" + MIT_TEXT, "block")
        prefix = comment(ASF_TEXT, "block") + "\n\npackage example;\n\n"
        body = "/* Keep this explanation. */\nclass Example {}\n"
        self.assertEqual(prefix + body, updater.update_header(
            prefix + notice + "\n\n" + body, "block", is_java=True))

    def test_post_package_third_party_and_mixed_notices_are_unchanged(self):
        for owner in (
            "Copyright 2014 Google Inc. All Rights Reserved.",
            "Copyright (c) 2025 Nima Karimipour",
            UBER_COPYRIGHT + "\nCopyright 2014 Google Inc. All Rights Reserved.",
            "Copyright 2014 Google Inc. All Rights Reserved.\n" + UBER_COPYRIGHT,
            "Copyright (c) 2017 Uber Technologies, Inc. and Google Inc.",
        ):
            for license_text in (APACHE_TEXT, MIT_TEXT):
                with self.subTest(owner=owner, license=license_text[:20]):
                    original = (comment(ASF_TEXT, "block") + "\n\npackage example;\n\n"
                                + comment(owner + "\n\n" + license_text, "block")
                                + "\n\nclass Example {}\n")
                    self.assertEqual(original, updater.update_header(
                        original, "block", is_java=True))

    def test_other_post_package_comments_and_non_mit_licenses_are_unchanged(self):
        for notice in (
            comment("Keep this body comment exactly.", "block"),
            comment(UBER_COPYRIGHT, "block"),
            uber_header("block"),
            uber_header("block", MIT_TEXT.replace("THE SOFTWARE.", "THE SOFTWARE!")),
            comment("This is documentation, not a license header.\n"
                    + UBER_COPYRIGHT + "\n\n" + MIT_TEXT, "block"),
            comment(UBER_COPYRIGHT + "\n\n" + MIT_TEXT
                    + "\nKeep this additional body explanation.", "block"),
        ):
            with self.subTest(notice=notice[:90]):
                original = (comment(ASF_TEXT, "block") + "\n\npackage example;\n\n"
                            + notice + "\n\nclass Example {}\n")
                self.assertEqual(original, updater.update_header(
                    original, "block", is_java=True))

    def test_later_uber_mit_comments_and_java_strings_are_untouched(self):
        notice = uber_header("block", MIT_TEXT)
        fake_unit = "package fixture;\n\n" + notice + "\nclass Fixture {}\n"
        for before_notice in ("import example.Other;\n\n", "// Keep this comment.\n",
                              "/* Keep this comment. */\n\n"):
            with self.subTest(before_notice=before_notice):
                original = (comment(ASF_TEXT, "block") + "\n\npackage example;\n\n"
                            + before_notice + notice + '\nclass Tests {\n'
                            + 'String source = """\n' + fake_unit + '""";\n'
                            + 'String text = "package fake; /* Copyright Uber */";\n}\n')
                self.assertEqual(original, updater.update_header(
                    original, "block", is_java=True))

    def test_package_in_leading_comments_is_not_a_declaration(self):
        fake_unit = "package fake;\n\n" + uber_header("block", MIT_TEXT)
        for leading in ("/* ordinary comment */\n/* " + fake_unit + "\n*/\n",
                        "// package fake;\n/* " + fake_unit + "\n*/\n"):
            original = comment(ASF_TEXT, "block") + "\n\n" + leading + "class Example {}\n"
            self.assertEqual(original, updater.update_header(original, "block", is_java=True))

    def test_post_package_cleanup_is_java_only(self):
        body = "package example;\n\n" + uber_header("block", MIT_TEXT) + "\nclass Example {}\n"
        original = comment(ASF_TEXT, "block") + "\n\n" + body
        self.assertEqual(original, updater.update_header(original, "block"))


@unittest.skipUnless(shutil.which("git"), "Git is required for temporary-repository tests")
class TemporaryGitRepositoryTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        subprocess.run(
            ["git", "init", "--quiet", str(self.root)],
            check=True, capture_output=True, timeout=15,
        )
        patcher = mock.patch.object(updater, "ROOT", self.root)
        patcher.start()
        self.addCleanup(patcher.stop)

    def write(self, name, data):
        """Create a fixture only inside the disposable repository."""
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data if isinstance(data, bytes) else data.encode("utf-8"))
        return path

    def track(self, *names):
        """Stage explicit fixture paths, disabling platform newline conversion."""
        subprocess.run(
            ["git", "-c", "core.autocrlf=false", "add", "--", *names],
            cwd=self.root, check=True, capture_output=True, timeout=15,
        )

    def run_main(self, *args):
        """Invoke the CLI entry point with a patched root and capture its report."""
        output = io.StringIO()
        with mock.patch.object(sys, "argv", ["update_license_headers.py", *args]):
            with contextlib.redirect_stdout(output):
                result = updater.main()
        return result, output.getvalue()

    def test_only_tracked_files_are_listed_and_modified(self):
        tracked = "src/space and caf\u00e9.java"
        original = uber_header("block") + "\n\n" + BODIES["block"]
        tracked_path = self.write(tracked, original)
        untracked = {
            "untracked.py": b"print('leave alone')\n",
            "pr5-baseline/Baseline.java": b"class Baseline {}\n",
            "pr5-regressions/Regression.java": b"class Regression {}\n",
            "proposed-patches/proposal.java": b"class Proposal {}\n",
        }
        for name, data in untracked.items():
            self.write(name, data)
        self.track(tracked)
        self.assertEqual([Path(tracked)], updater.tracked_files())
        result, report = self.run_main()
        self.assertEqual(0, result)
        self.assertIn("Updated " + tracked, report)
        self.assertEqual(
            (comment(ASF_TEXT, "block") + "\n\n" + BODIES["block"]).encode("utf-8"),
            tracked_path.read_bytes(),
        )
        for name, data in untracked.items():
            with self.subTest(untracked=name):
                self.assertEqual(data, (self.root / name).read_bytes())
                self.assertNotIn(name, report)

    def test_check_reports_changes_without_writing_and_passes_after_apply(self):
        path = self.write("example.py", b"\xef\xbb\xbf#!/usr/bin/env python3\r\nprint('ok')\r\n")
        self.track("example.py")
        original = path.read_bytes()
        result, report = self.run_main("--check")
        self.assertEqual(1, result)
        self.assertIn("Would update example.py", report)
        self.assertIn("1 file(s) need updating", report)
        self.assertEqual(original, path.read_bytes())
        result, report = self.run_main()
        self.assertEqual(0, result)
        self.assertIn("Updated example.py", report)
        updated = path.read_bytes()
        self.assertEqual(
            ("\ufeff#!/usr/bin/env python3\r\n" + comment(ASF_TEXT, "hash", "\r\n")
             + "\r\n\r\nprint('ok')\r\n").encode("utf-8"),
            updated,
        )
        result, report = self.run_main("--check")
        self.assertEqual(0, result)
        self.assertIn("0 file(s) need updating", report)
        self.assertNotIn("Would update", report)
        self.assertEqual(updated, path.read_bytes())
        result, report = self.run_main()
        self.assertEqual(0, result)
        self.assertIn("0 file(s) updated", report)
        self.assertEqual(updated, path.read_bytes())

    def test_excluded_formats_wrappers_and_third_party_notices_are_untouched(self):
        fixtures = {
            "AGENTS.md": "# Agent instructions\n\nKeep the original instructions unchanged.\n",
            "gradlew": "#!/bin/sh\n# Copyright 2015 the original authors.\necho ok\n",
            "gradlew.bat": "@rem Copyright 2015 the original authors.\r\n",
            "gradle/wrapper/gradle-wrapper.jar": b"PK\x03\x04\x00\xff",
            "LICENSE.txt": MIT_TEXT,
            "NOTICE": "Third-party notices\n",
            "renovate.json": '{"enabled": true}\n',
            "upstream/fix.patch": "diff --git a/A.java b/A.java\n",
            "models/model.astubx": b"\x1c\xb8\xd2\xd3\x00\xff",
            "image.png": b"\x89PNG\x00\xff",
            "ThirdParty.java": comment(
                "Copyright 2014 Google Inc. All Rights Reserved.\n\n" + APACHE_TEXT,
                "block",
            ) + "\n\nclass ThirdParty {}\n",
        }
        for name, data in fixtures.items():
            self.write(name, data)
        self.track(*fixtures)
        before = {name: (self.root / name).read_bytes() for name in fixtures}
        for args in (("--check",), ()):
            with self.subTest(args=args):
                result, report = self.run_main(*args)
                self.assertEqual(0, result)
                self.assertNotIn("Would update ", report)
                self.assertNotIn("Updated ", report)
                for name, data in before.items():
                    with self.subTest(path=name):
                        self.assertEqual(data, (self.root / name).read_bytes())

    def test_post_package_mit_cleanup_through_cli_is_idempotent(self):
        original = ("package example;\n\n" + uber_header("block", MIT_TEXT)
                    + "\n\nclass Example {}\n")
        path = self.write("Example.java", original)
        # Sharing the block comment style is not sufficient to enable Java cleanup.
        gradle = comment(ASF_TEXT, "block") + "\n\n" + original
        gradle_path = self.write("example.gradle", gradle)
        self.track("Example.java", "example.gradle")
        result, report = self.run_main("--check")
        self.assertEqual(1, result)
        self.assertIn("Would update Example.java", report)
        self.assertEqual(original.encode(), path.read_bytes())
        result, _ = self.run_main()
        self.assertEqual(0, result)
        expected = (comment(ASF_TEXT, "block")
                    + "\n\npackage example;\n\nclass Example {}\n").encode()
        self.assertEqual(expected, path.read_bytes())
        self.assertEqual(gradle.encode(), gradle_path.read_bytes())
        result, report = self.run_main("--check")
        self.assertEqual(0, result)
        self.assertIn("0 file(s) need updating", report)
        result, _ = self.run_main()
        self.assertEqual(0, result)
        self.assertEqual(expected, path.read_bytes())

    def test_license_directory_is_excluded_before_and_after_tracking(self):
        fixtures = {
            "licenses/Original.md": b"# Original upstream legal text\r\n",
            "licenses/nested/Original.java": ("package original;\n\n"
                                              + uber_header("block", MIT_TEXT)).encode(),
            "licenses/nested/Original.py": b"invalid UTF-8: \xff\x00\n",
            "licenses/original.properties": b"original=true\n",
        }
        for name, data in fixtures.items():
            self.write(name, data)
        # Run before and after staging: exclusion must not depend on being untracked.
        for tracked in (False, True):
            if tracked:
                self.track(*fixtures)
            for args in (("--check",), (), ("--check",)):
                with self.subTest(tracked=tracked, args=args):
                    result, report = self.run_main(*args)
                    self.assertEqual(0, result)
                    self.assertIn("0 file(s)", report)
                    for name, data in fixtures.items():
                        self.assertEqual(data, (self.root / name).read_bytes())
                        self.assertNotIn(name, report)

    def test_license_directory_exclusion_is_scoped_to_root(self):
        names = ("licenses-nearby/Example.java", "src/licenses/Example.java")
        for name in names:
            self.write(name, BODIES["block"])
        self.track(*names)
        result, report = self.run_main()
        self.assertEqual(0, result)
        for name in names:
            self.assertIn("Updated " + name, report)
            self.assertEqual((comment(ASF_TEXT, "block") + "\n\n" + BODIES["block"]).encode(),
                             (self.root / name).read_bytes())

    def test_git_symlink_mode_is_preserved_when_checked_out_as_a_plain_file(self):
        target = self.write("target.py", comment(ASF_TEXT, "hash") + "\n\npass\n")
        alias = self.write("alias.py", b"target.py")
        self.track("target.py")
        subprocess.run(["git", "config", "core.symlinks", "false"], cwd=self.root, check=True)
        object_id = subprocess.check_output(
            ["git", "hash-object", "-w", "--stdin"], cwd=self.root, input=b"target.py"
        ).decode().strip()
        subprocess.run(
            ["git", "update-index", "--add", "--cacheinfo", f"120000,{object_id},alias.py"],
            cwd=self.root, check=True,
        )
        self.assertFalse(alias.is_symlink())
        original = target.read_bytes()
        for arguments in (("--check",), ()):
            result, report = self.run_main(*arguments)
            self.assertEqual(0, result)
            self.assertNotIn("alias.py", report)
            self.assertEqual(b"target.py", alias.read_bytes())
            self.assertEqual(original, target.read_bytes())

    def test_named_and_extension_styles_are_applied(self):
        fixtures = {
            ".gitignore": ("hash", "build/\n"),
            "config/hooks/pre-commit": ("hash", "#!/bin/sh\necho ok\n"),
            "example.gradle.kts": ("block", "plugins {}\n"),
            "example.java.buggy": ("block", "class Example {}\n"),
            "settings.toml": ("hash", "enabled = true\n"),
            "META-INF/services/com.sun.source.util.Plugin": ("hash", "example.Plugin\n"),
            "README.md": ("markup", "# Example\n"),
            "manifest.xml": ("markup", '<?xml version="1.0"?>\n<manifest/>\n'),
        }
        for name, (_, body) in fixtures.items():
            self.write(name, body)
        self.track(*fixtures)
        result, _ = self.run_main()
        self.assertEqual(0, result)
        for name, (style, body) in fixtures.items():
            with self.subTest(path=name):
                prefix = ""
                if body.startswith(("#!", "<?xml")):
                    first, _, body = body.partition("\n")
                    prefix = first + "\n"
                self.assertEqual(
                    (prefix + comment(ASF_TEXT, style) + "\n\n" + body).encode("utf-8"),
                    (self.root / name).read_bytes(),
                )


if __name__ == "__main__":
    unittest.main()
