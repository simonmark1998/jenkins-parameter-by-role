import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as XML

from jenkins_jobs_with_roles import PACKAGE, PLUGIN

RUNNER = Path(__file__).with_name("jenkins_jobs_with_roles.py")


class ParametersTest(unittest.TestCase):
    def generate(self, directory, parameters):
        source = directory / "job.yaml"
        source.write_text("- job:\n    name: prober\n    parameters:\n" + parameters)
        output = directory / "output"
        result = subprocess.run(
            [sys.executable, str(RUNNER), "test", "-o", str(output), str(source)],
            text=True,
            capture_output=True,
        )
        return result, output

    def test_native_values_and_types_are_preserved(self):
        with tempfile.TemporaryDirectory() as tmp:
            result, output = self.generate(
                Path(tmp),
                """      - bool:
          name: PLAIN
          default: true
      - bool:
          name: CLEANUP
          default: false
          role: Release & QA
      - string:
          name: IMAGE
          default: stable
          trim: true
          role: image-maintainers
      - choice:
          name: TARGET
          choices: [test, production]
          role: release-operators
""",
            )
            self.assertEqual(0, result.returncode, result.stderr)
            job = XML.parse(output / "prober")
        plain, boolean, string, choice = job.findall(".//parameterDefinitions/*")
        self.assertEqual("hudson.model.BooleanParameterDefinition", plain.tag)
        self.assertEqual("true", plain.findtext("defaultValue"))
        self.assertIsNone(plain.find("role"))
        for definition, parameter_type, role in (
            (boolean, "Boolean", "Release & QA"),
            (string, "String", "image-maintainers"),
            (choice, "Choice", "release-operators"),
        ):
            self.assertEqual(f"{PACKAGE}.AdminOnly{parameter_type}ParameterDefinition", definition.tag)
            self.assertEqual(PLUGIN, definition.get("plugin"))
            self.assertEqual(role, definition.findtext("role"))
        self.assertEqual("false", boolean.findtext("defaultValue"))
        self.assertEqual("stable", string.findtext("defaultValue"))
        self.assertEqual("true", string.findtext("trim"))
        self.assertEqual(["test", "production"], [entry.text for entry in choice.findall("choices/a/string")])

    def test_malformed_and_unsupported_roles_do_not_generate_unprotected_parameters(self):
        for kind, role, error in (
            ("bool", "''", "must be a non-empty Jenkins group name"),
            ("bool", "false", "must be a non-empty Jenkins group name"),
            ("password", "release-operators", "not supported on parameter type 'password'"),
        ):
            with self.subTest(kind=kind, role=role), tempfile.TemporaryDirectory() as tmp:
                result, _ = self.generate(Path(tmp), f"      - {kind}:\n          name: TEST\n          role: {role}\n")
                self.assertNotEqual(0, result.returncode)
                self.assertIn(error, result.stderr)
