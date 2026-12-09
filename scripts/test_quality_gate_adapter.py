import importlib.util
import io
import json
import subprocess
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch


spec = importlib.util.spec_from_file_location("quality_gate_adapter", Path(__file__).with_name("quality-gate-adapter.py"))
adapter = importlib.util.module_from_spec(spec)
spec.loader.exec_module(adapter)


class DuplicateDeclarationsTest(unittest.TestCase):
    java_imports = """package fixture;

import java.util.ArrayList;
import static java.util.Collections.emptyList;
"""
    mapper_results = """        <result property="tenantId" column="tenant_id"/>
        <result property="updateTime" column="update_time"/>
    </resultMap>

    <sql id="BaseColumns">"""

    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name).resolve()
        root = patch.object(adapter, "ROOT", self.root)
        root.start()
        self.addCleanup(root.stop)

    def duplicate(self, language, first, second, left, right):
        right_path = self.root / adapter.DUP_PATHS[0] / right
        right_path.parent.mkdir(parents=True, exist_ok=True)
        right_path.write_text(second, encoding="utf-8")
        return {
            "format": language,
            "fragment": first,
            "lines": len(first.splitlines()),
            "firstFile": {"name": left, "start": 1, "end": len(first.splitlines())},
            "secondFile": {"name": right, "start": 1, "end": len(second.splitlines())},
        }

    def is_declaration(self, language, first, second, left, right):
        return adapter.is_declaration_clone(self.duplicate(language, first, second, left, right), left, right)

    def test_identical_java_imports_and_trailing_javadoc_are_declarations(self):
        self.assertTrue(self.is_declaration(
            "java", self.java_imports + "/**\n * First type.",
            self.java_imports + "/**\n * Second type.", "First.java", "Second.java",
        ))

    def test_ignores_a_shared_controller_prefix_with_distinct_route_values(self):
        left = self.java_imports + '@RestController\n@RequestMapping("/first")'
        right = self.java_imports + '@RestController\n@RequestMapping("/second")'
        self.assertTrue(self.is_declaration("java", left, right, "First.java", "Second.java"))
        self.assertFalse(self.is_declaration("java", left, left, "First.java", "Second.java"))

    def test_keeps_java_code_and_requires_both_fragments_to_be_declarations(self):
        for tail in (
            "public class Service {\n  void run() { executeQuery(); }\n}",
            '@PreAuthorize("hasAuthority(\'audit\')")',
            "/* Docs end here. */ public class Service { }",
        ):
            with self.subTest(tail=tail):
                self.assertFalse(self.is_declaration(
                    "java", self.java_imports, self.java_imports + tail, "First.java", "Second.java",
                ))

    def test_ignores_only_unadorned_conventional_mapper_mappings(self):
        left, right = "resources/mapper/First.xml", "resources/mapper/Second.xml"
        self.assertTrue(self.is_declaration("markup", self.mapper_results, self.mapper_results, left, right))
        for other in (
            self.mapper_results + "\nSELECT tenant_id FROM audit_log",
            self.mapper_results.replace('column="tenant_id"', 'column="owner_tenant_id"'),
            self.mapper_results.replace('column="tenant_id"', 'column="tenant_id" typeHandler="CustomHandler"'),
            self.mapper_results.replace('<result property="tenantId"', '<association property="tenantId"'),
        ):
            with self.subTest(other=other):
                self.assertFalse(self.is_declaration("markup", other, other, left, right))
        self.assertFalse(self.is_declaration(
            "markup", self.mapper_results, self.mapper_results, "resources/First.xml", right,
        ))

    def test_reports_actual_duplicates_and_saves_the_raw_scan(self):
        metadata = self.duplicate("java", self.java_imports, self.java_imports, "First.java", "Second.java")
        code = self.duplicate("java", "return compute();", "return compute();", "Third.java", "Fourth.java")
        payload = {"duplicates": [metadata, code]}

        def run(command):
            report_dir = Path(command[command.index("--output") + 1])
            (report_dir / "jscpd-report.json").write_text(json.dumps(payload), encoding="utf-8")
            return subprocess.CompletedProcess(command, 0, "", "")

        output = io.StringIO()
        with patch.object(adapter, "run", side_effect=run), redirect_stdout(output):
            self.assertEqual(adapter.emit_duplication(), 0)
        self.assertEqual([json.loads(line)["file"] for line in output.getvalue().splitlines()], ["Third.java"])
        self.assertEqual(json.loads((self.root / ".jscpd-out/jscpd-report.json").read_text()), payload)

    def test_failed_scan_cannot_use_a_previous_report(self):
        out_dir = self.root / ".jscpd-out"
        out_dir.mkdir()
        previous_report = out_dir / "jscpd-report.json"
        previous_report.write_text('{"duplicates": []}', encoding="utf-8")
        for exit_code in (0, 1):
            with self.subTest(exit_code=exit_code):
                errors = io.StringIO()
                process = subprocess.CompletedProcess([], exit_code, "", "jscpd exited")
                with patch.object(adapter, "run", return_value=process), redirect_stderr(errors):
                    self.assertEqual(adapter.emit_duplication(), 1)
                self.assertIn("duplication scan failed", errors.getvalue())
                self.assertEqual(previous_report.read_text(), '{"duplicates": []}')


if __name__ == "__main__":
    unittest.main()
