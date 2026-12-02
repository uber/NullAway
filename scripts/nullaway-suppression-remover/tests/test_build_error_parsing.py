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

from unittest import TestCase

from suppression_remover.core import parse_checker_errors


class TestParseCheckerErrors(TestCase):
    def _output(self, *lines):
        return "\n".join(lines)

    def test_single_error(self):
        output = self._output(
            "src/main/java/com/example/Foo.java:42: error: [NullAway] message here"
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [("src/main/java/com/example/Foo.java", 42)])

    def test_single_warning(self):
        output = self._output(
            "src/main/java/com/example/Foo.java:10: warning: [NullAway] message"
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [("src/main/java/com/example/Foo.java", 10)])

    def test_indented_diagnostic(self):
        output = self._output(
            "  > src/main/java/com/example/Foo.java:10: error: [NullAway] message"
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [("src/main/java/com/example/Foo.java", 10)])

    def test_path_containing_spaces(self):
        output = self._output(
            "module with spaces/src/main/java/Foo.java:12: error: [NullAway] message"
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(
            errors,
            [("module with spaces/src/main/java/Foo.java", 12)],
        )

    def test_multiple_files(self):
        output = self._output(
            "com/Foo.java:1: error: [NullAway] msg",
            "com/Bar.java:2: error: [NullAway] msg",
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(len(errors), 2)
        self.assertIn(("com/Foo.java", 1), errors)
        self.assertIn(("com/Bar.java", 2), errors)

    def test_deduplication(self):
        output = self._output(
            "com/Foo.java:5: error: [NullAway] first",
            "com/Foo.java:5: error: [NullAway] second",
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [("com/Foo.java", 5)])

    def test_different_checker_not_matched(self):
        output = self._output(
            "com/Foo.java:1: error: [unchecked] msg",
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [])

    def test_no_errors(self):
        output = "Build successful."
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [])

    def test_checker_with_special_regex_chars(self):
        output = self._output(
            "com/Foo.java:7: error: [NullAway.Init] msg",
        )
        errors = parse_checker_errors(output, "NullAway.Init")
        self.assertEqual(errors, [("com/Foo.java", 7)])

    def test_does_not_match_partial_checker_name(self):
        output = self._output(
            "com/Foo.java:1: error: [NullAwayExtra] msg",
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(errors, [])

    def test_preserves_order(self):
        output = self._output(
            "com/Foo.java:30: error: [NullAway] msg",
            "com/Foo.java:10: error: [NullAway] msg",
            "com/Bar.java:5: error: [NullAway] msg",
        )
        errors = parse_checker_errors(output, "NullAway")
        self.assertEqual(
            errors,
            [("com/Foo.java", 30), ("com/Foo.java", 10), ("com/Bar.java", 5)],
        )
