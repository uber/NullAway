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

"""Migrate tracked, first-party text files to ASF contributor headers.

Run `python scripts/update_license_headers.py` to apply, or pass `--check`
to report pending changes without writing. Requires Python 3 and Git.

Header text follows Apache Commons Lang's ArrayUtils.java:
https://github.com/apache/commons-lang/blob/master/src/main/java/org/apache/commons/lang3/ArrayUtils.java

Only Uber-only license headers are replaced. Other copyright/license notices
(including mixed Google/Uber notices and generated Gradle wrappers) are retained.
This mechanical migration assumes the copyright owners have authorized it.
Binaries, upstream patches, JSON (which cannot contain comments), and the legal
LICENSE/NOTICE texts, licenses/ directory, and root AGENTS.md are excluded.
Untracked files and build output are never visited. In Java, an Uber-only MIT block immediately after
the package declaration is removed before migrating the top header. Source
strings and other body comments are not modified.
"""

import argparse
from pathlib import Path
import re
import subprocess


ROOT = Path(__file__).resolve().parents[1]
HEADER = '''Licensed to the Apache Software Foundation (ASF) under one or more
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

# Match the complete permission notice before removing a post-package comment.
MIT_PERMISSION = '''Permission is hereby granted, free of charge, to any person obtaining a copy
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

# Explicitly enumerate formats so new binary or structured formats are not
# accidentally treated as source code. ServiceLoader descriptors support #.
STYLES = {
    **dict.fromkeys((".java", ".gradle", ".kts", ".buggy"), "block"),
    **dict.fromkeys((".py", ".sh", ".properties", ".yml", ".yaml", ".toml",
                     ".gmk", ".config", ".template", ".Plugin"), "hash"),
    ".md": "markup",
    ".xml": "markup",
}
NAMED_STYLES = {
    ".gitignore": "hash",
    "config/hooks/pre-commit": "hash",
    "config/hooks/pre-commit-stub": "hash",
}
# Generated upstream scripts must retain their original notices.
UPSTREAM_FILES = {"gradlew", "gradlew.bat"}
# Agent instructions are loaded into every context; keep boilerplate out.
HEADERLESS_FILES = {"AGENTS.md"}


def render_header(style, newline):
    """Wrap the Commons Lang header in the file format's comment syntax."""
    lines = HEADER.splitlines()
    if style == "block":
        lines = ["/*"] + [(" * " + line).rstrip() for line in lines] + [" */"]
    elif style == "hash":
        lines = [("# " + line).rstrip() for line in lines]
    else:
        lines = ["<!--"] + lines + ["-->"]
    return newline.join(lines)


def remove_post_package_uber_mit(text):
    """Remove only a complete Uber MIT notice directly after a Java package.

    Anchor the package to the compilation-unit prologue, allowing only whitespace
    and comments before it. Comment patterns cannot cross their first closing
    delimiter, so a fake package in a comment or source string is never scanned
    as code. Preserve the package's separator and all subsequent body text.
    """
    block = r"/\*(?:[^*]|\*(?!/))*\*/"
    identifier = r"[\w$]+"
    match = re.match(
        rf"\A(?:\s|{block}|//[^\r\n]*)*"
        rf"package\s+{identifier}(?:\s*\.\s*{identifier})*\s*;\s*"
        rf"(?P<notice>{block})(?:[ \t]*\r?\n)*",
        text,
    )
    if match is None:
        return text
    notice = re.sub(r"(?m)^[ \t]*\* ?", "", match.group("notice")[2:-2]).strip()
    if notice.startswith("MIT License\n") or notice.startswith("MIT License\r\n"):
        notice = notice.split("\n", 1)[1].lstrip()
    owner, separator, permission = notice.partition("\n")
    if not separator or re.fullmatch(
        r"Copyright (?:\(c\)|©) \d{4}(?:-\d{4})? Uber Technologies, Inc\.",
        owner.strip(),
        re.IGNORECASE,
    ) is None:
        return text
    if " ".join(permission.split()) != " ".join(MIT_PERMISSION.split()):
        return text
    return text[:match.start("notice")] + text[match.end():]


def update_header(text, style, *, is_java=False):
    """Migrate the top header and, for Java, a misplaced Uber-only MIT block."""
    newline = "\r\n" if "\r\n" in text else "\n"
    prefix = ""
    if text.startswith("\ufeff"):
        prefix, text = text[0], text[1:]
    if is_java:
        text = remove_post_package_uber_mit(text)
    # Executable shebangs and XML declarations must remain first.
    if text.startswith(("#!", "<?xml")):
        first, separator, text = text.partition("\n")
        prefix += first + separator
        if not separator:
            prefix += newline
    whitespace_match = re.match(r"(?:[ \t]*\r?\n)*", text)
    assert whitespace_match is not None  # The pattern also matches the empty string.
    whitespace = whitespace_match.group()
    prefix += whitespace
    text = text[len(whitespace):]

    patterns = {
        "block": r"\A/\*.*?\*/",
        "hash": r"\A(?:#[^\r\n]*(?:\r?\n|$))+",
        "markup": r"\A<!--.*?-->",
    }
    match = re.match(patterns[style], text, re.DOTALL)
    comment = match.group() if match else ""
    if "Licensed to the Apache Software Foundation (ASF)" in comment:
        return prefix + text

    copyrights = re.findall(
        r"(?im)^[ \t]*(?:\*|#)?[ \t]*(?:Modifications )?copyright[^\r\n]*",
        comment,
    )
    if copyrights and any("uber technologies" not in line.lower() for line in copyrights):
        return prefix + text
    header = render_header(style, newline)
    if match is not None and copyrights:
        if not ("Licensed under the Apache License" in comment
                or "Permission is hereby granted, free of charge" in comment):
            raise ValueError("Unrecognized Uber license header; review manually")
        end = match.end()
        if style == "hash":
            # Stop at the license's final sentence, not an adjacent code comment.
            ending = re.search(
                r"(?m)^#[ \t]*(?:limitations under the License\.|THE SOFTWARE\.)"
                r"[ \t]*(?=\r?$)(?:\r?\n#[ \t]*(?=\r?$))*",
                comment,
            )
            if ending is None:
                raise ValueError("Unrecognized Uber license ending; review manually")
            end = ending.end()
        return prefix + header + text[end:]
    if "SPDX-License-Identifier:" in comment or "Licensed under" in comment:
        return prefix + text
    return prefix + header + newline + newline + text


def tracked_files():
    """List tracked regular files, honoring Git modes even with core.symlinks=false."""
    output = subprocess.check_output(["git", "ls-files", "--stage", "-z"], cwd=ROOT)
    entries = [entry.partition(b"\t") for entry in output.split(b"\0") if entry]
    return [Path(name.decode("utf-8")) for metadata, _, name in entries
            if metadata.split()[0] in (b"100644", b"100755")]


def main():
    """Apply the migration, or exit nonzero if --check finds missing headers."""
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="report without writing")
    args = parser.parse_args()
    changed = 0
    skipped = 0
    for relative in tracked_files():
        name = relative.as_posix()
        style = NAMED_STYLES.get(name, STYLES.get(relative.suffix))
        path = ROOT / relative
        if (relative.parts[0] == "licenses" or name in UPSTREAM_FILES
                or name in HEADERLESS_FILES or style is None or path.is_symlink()):
            skipped += 1
            continue
        original = path.read_bytes()
        updated = update_header(
            original.decode("utf-8"), style, is_java=relative.suffix == ".java"
        ).encode("utf-8")
        if updated != original:
            changed += 1
            print(("Would update " if args.check else "Updated ") + name)
            if not args.check:
                path.write_bytes(updated)
    print(f"{changed} file(s) {'need updating' if args.check else 'updated'}; "
          f"{skipped} excluded file(s). Third-party notices retained.")
    return 1 if args.check and changed else 0


if __name__ == "__main__":
    raise SystemExit(main())
