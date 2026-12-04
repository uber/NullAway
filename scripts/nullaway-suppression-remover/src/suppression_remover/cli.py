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

"""Command-line interface for the suppression remover."""

import argparse
import codecs
import sys
from pathlib import Path

from . import core


def positive_int(value: str) -> int:
    """Parse a command-line value that must be a positive integer."""
    try:
        parsed = int(value)
    except ValueError as error:
        raise argparse.ArgumentTypeError("must be a positive integer") from error
    if parsed < 1:
        raise argparse.ArgumentTypeError("must be a positive integer")
    return parsed


def source_encoding(value: str) -> str:
    """Validate a Python codec name supplied for Java source files."""
    try:
        codecs.lookup(value)
    except LookupError as error:
        raise argparse.ArgumentTypeError(f"unknown source encoding: {value}") from error
    try:
        "".encode(value)
    except LookupError as error:
        raise argparse.ArgumentTypeError(
            f"source encoding is not a text encoding: {value}"
        ) from error
    return value


def parse_args(input_args=None):
    parser = argparse.ArgumentParser(
        description="Remove unnecessary @SuppressWarnings annotations for a checker.",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog=(
            "Examples:\n"
            "  # Gradle project, targeting the 'caffeine' submodule\n"
            "  suppression-remover caffeine NullAway --alt-suppression NullAway.Init\n"
            "\n"
            "  # Explicit module path and project root\n"
            "  suppression-remover ./submodule NullAway --project-root /path/to/repo\n"
            "\n"
            "  # Custom build command\n"
            '  suppression-remover . MyChecker --build-cmd "./gradlew build --continue"'
        ),
    )
    parser.add_argument(
        "module",
        help=(
            "Module directory to process (relative to project root). "
            "Use '.' to process every src tree under the project root; "
            "this requires --build-cmd."
        ),
    )
    parser.add_argument(
        "checker",
        help="Checker name as it appears in build errors (e.g. NullAway)",
    )
    parser.add_argument(
        "--alt-suppression",
        action="append",
        default=[],
        dest="alt_suppressions",
        metavar="ALT",
        help=(
            "Alternate suppression string for the same checker (may be repeated). "
            "Annotations containing this string are also treated as suppressing "
            "the checker and will be removed if unnecessary."
        ),
    )
    parser.add_argument(
        "--project-root",
        default=None,
        metavar="DIR",
        help=(
            "Project root directory. Auto-detected if not provided "
            "(walks up from cwd looking for build files)."
        ),
    )
    parser.add_argument(
        "--build-cmd",
        default=None,
        metavar="CMD",
        help=(
            "Custom build command. Overrides the default Gradle invocation. "
            "Must compile the target module (or all modules when MODULE is '.') "
            "and exit non-zero on errors."
        ),
    )
    parser.add_argument(
        "--max-iterations",
        type=positive_int,
        default=core.MAX_ITERATIONS,
        metavar="N",
        help=(
            "Maximum number of restore-and-verify iterations after the initial "
            f"build (default: {core.MAX_ITERATIONS})."
        ),
    )
    parser.add_argument(
        "--source-encoding",
        type=source_encoding,
        default="utf-8",
        metavar="ENCODING",
        help="Encoding of Java source files (default: utf-8).",
    )
    return parser.parse_args(input_args)


def main(input_args=None):
    args = parse_args(input_args)

    if args.project_root:
        project_root = Path(args.project_root).resolve()
    else:
        project_root = core.find_project_root()

    module_dir = (project_root / args.module).resolve()
    if not module_dir.is_dir():
        sys.exit(f"Module directory does not exist: {module_dir}")
    if module_dir != project_root and project_root not in module_dir.parents:
        sys.exit(f"Module directory is outside the project root: {module_dir}")

    build_cmd = None
    if args.build_cmd:
        import shlex

        build_cmd = shlex.split(args.build_cmd)

    if module_dir == project_root and build_cmd is None:
        sys.exit("Processing the project root requires --build-cmd.")

    core.run(
        module_dir,
        args.checker,
        args.alt_suppressions,
        project_root,
        build_cmd=build_cmd,
        max_iterations=args.max_iterations,
        source_encoding=args.source_encoding,
    )


if __name__ == "__main__":
    main()
