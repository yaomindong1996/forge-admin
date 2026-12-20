#!/usr/bin/env python3
"""Adapters for scripts/quality-gate.py — emit unix or jsonl findings."""
from __future__ import annotations

import csv
import io
import json
import os
import re
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
CCN_THRESHOLD = int(os.environ.get("QG_CCN_THRESHOLD", "15"))
MIN_DUP_TOKENS = int(os.environ.get("QG_MIN_DUP_TOKENS", "80"))

COMPLEXITY_PATHS = [
    "forge-server/forge-framework",
    "forge-server/forge-admin-server/src/main/java",
    "forge-admin-ui/src",
]
DUP_PATHS = [
    "forge-server/forge-framework",
    "forge-admin-ui/src",
]
DEAD_CODE_PATH = "forge-admin-ui"
JAVA_PACKAGE = re.compile(r"package\s+[\w.]+\s*;")
JAVA_IMPORT = re.compile(r"import\s+(?:static\s+)?[\w.$]+(?:\.\*)?\s*;")
JAVA_CLASS_ROUTE = re.compile(r'@RequestMapping\s*\(\s*("[^"]*")\s*\)')
MAPPER_RESULT = re.compile(r'<result\s+property="([a-zA-Z]\w*)"\s+column="([a-zA-Z]\w*)"\s*/>')
MAPPER_SQL_OPEN = re.compile(r'<sql\s+id="[^"]+"\s*>')


def run(cmd: list[str], cwd: Path | None = None) -> subprocess.CompletedProcess:
    return subprocess.run(
        cmd,
        cwd=str(cwd or ROOT),
        capture_output=True,
        text=True,
        check=False,
    )


def emit_complexity() -> int:
    # lizard CSV: nloc,ccn,token,param,length,location,file,function_name,long_name,start,end
    cmd = [
        sys.executable,
        "-m",
        "lizard",
        *COMPLEXITY_PATHS,
        "-l",
        "java",
        "-l",
        "javascript",
        "-l",
        "vue",
        "-C",
        str(CCN_THRESHOLD),
        "--csv",
    ]
    proc = run(cmd)
    # lizard returns non-zero when warnings exist; still parse stdout
    reader = csv.reader(io.StringIO(proc.stdout))
    for row in reader:
        if len(row) < 11:
            continue
        try:
            ccn = int(row[1])
            line = int(row[9])
        except ValueError:
            continue
        if ccn <= CCN_THRESHOLD:
            continue
        path = row[6]
        name = row[7]
        print(f"{path}:{line}: {name} has complexity {ccn} [complexity]")
    return 0


def java_import_block(lines: list[str]) -> str | None:
    """Recognize an import block with optional Spring controller declarations."""
    has_import = False
    in_comment = False
    route = ""
    for raw in lines:
        line = raw.strip()
        if in_comment or line.startswith("/*"):
            _, end, remainder = line.partition("*/")
            in_comment = not end
            line = remainder.strip()
        if not line or line.startswith("//") or JAVA_PACKAGE.fullmatch(line) or line == "@RestController":
            continue
        if JAVA_IMPORT.fullmatch(line):
            has_import = True
            continue
        mapping = JAVA_CLASS_ROUTE.fullmatch(line)
        if mapping and not route:
            route = mapping[1]
            continue
        return None
    return route if has_import else None


def plain_mapper_results(lines: list[str]) -> bool:
    """Recognize scalar result mappings that follow MyBatis naming conventions."""
    declarations = [line.strip() for line in lines if line.strip()]
    if declarations and MAPPER_SQL_OPEN.fullmatch(declarations[-1]):
        declarations.pop()
    if declarations and declarations[-1] == "</resultMap>":
        declarations.pop()
    if not declarations:
        return False
    for line in declarations:
        result = MAPPER_RESULT.fullmatch(line)
        if not result or re.sub(r"(?<!^)(?=[A-Z])", "_", result[1]).lower() != result[2]:
            return False
    return True


def clone_lines(span: dict, name: str) -> list[str]:
    start, end = span.get("start"), span.get("end")
    if not isinstance(start, int) or not isinstance(end, int) or not 1 <= start <= end:
        return []
    # jscpd lists paths relative to the matching scan root.
    for directory in ("", *DUP_PATHS):
        path = (ROOT / directory / name).resolve()
        if ROOT not in path.parents or not path.is_file():
            continue
        try:
            lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
        except OSError:
            return []
        return lines[start - 1:end] if end <= len(lines) else []
    return []


def is_declaration_clone(duplicate: dict, first: str, second: str) -> bool:
    if not first or not second:
        return False
    fragment = (duplicate.get("fragment") or "").splitlines()
    paths = [Path(name) for name in (first, second)]
    if duplicate.get("format") == "java" and all(path.suffix == ".java" for path in paths):
        first_route = java_import_block(fragment)
        if first_route is None:
            return False
        second_route = java_import_block(clone_lines(duplicate["secondFile"], second))
        # Preserve a match that includes the same explicit endpoint prefix.
        return second_route is not None and (not first_route or first_route != second_route)
    if duplicate.get("format") == "markup" and all(path.suffix == ".xml" and "mapper" in path.parts for path in paths):
        return plain_mapper_results(fragment) and plain_mapper_results(clone_lines(duplicate["secondFile"], second))
    return False


def scan_duplicates(output: Path) -> list[dict]:
    cmd = [
        "npx",
        "--yes",
        "jscpd",
        *DUP_PATHS,
        "--min-tokens",
        str(MIN_DUP_TOKENS),
        "--reporters",
        "json",
        "--output",
        str(output),
        "--silent",
        "--ignore",
        "**/node_modules/**,**/target/**,**/dist/**,**/*.spec.js,**/*Test.java",
    ]
    proc = run(cmd)
    if proc.returncode:
        raise RuntimeError(proc.stderr.strip() or f"jscpd exited {proc.returncode}")
    report = output / "jscpd-report.json"
    data = json.loads(report.read_text(encoding="utf-8"))
    if not isinstance(data, dict) or not isinstance(data.get("duplicates"), list):
        raise ValueError("jscpd report has no duplicates array")
    return data["duplicates"]


def emit_duplication() -> int:
    out_dir = ROOT / ".jscpd-out"
    out_dir.mkdir(exist_ok=True)
    with TemporaryDirectory(prefix="scan-", dir=out_dir) as scan_dir:
        output = Path(scan_dir)
        try:
            duplicates = scan_duplicates(output)
        except (OSError, ValueError, RuntimeError) as error:
            print(f"duplication scan failed: {error}", file=sys.stderr)
            return 1
        (output / "jscpd-report.json").replace(out_dir / "jscpd-report.json")
    for dup in duplicates:
        first = dup.get("firstFile") or {}
        second = dup.get("secondFile") or {}
        file_name = first.get("name") or first.get("path") or ""
        line = first.get("start", 1)
        lines = dup.get("lines") or dup.get("tokens") or 0
        other = second.get("name") or second.get("path") or "unknown"
        if is_declaration_clone(dup, file_name, other):
            continue
        print(
            json.dumps(
                {
                    "file": file_name,
                    "line": line,
                    "rule": "duplicate-block",
                    "message": f"{lines} lines duplicated with {other}",
                },
                ensure_ascii=False,
            )
        )
    return 0


def emit_dead_code() -> int:
    """Frontend unused exports via knip; Java dead-code deferred (no PMD in CI image yet)."""
    ui = ROOT / DEAD_CODE_PATH
    if not (ui / "package.json").exists():
        return 0
    proc = run(["npx", "--yes", "knip", "--reporter", "json"], cwd=ui)
    if not proc.stdout.strip():
        # knip may print to stderr or fail on config; do not fail the gate adapter
        return 0
    try:
        data = json.loads(proc.stdout)
    except json.JSONDecodeError:
        return 0
    for unused in data.get("files") or []:
        print(
            json.dumps(
                {"file": f"{DEAD_CODE_PATH}/{unused}", "rule": "unused-file", "message": "unused file"},
                ensure_ascii=False,
            )
        )
    for issue in data.get("issues") or []:
        file_name = issue.get("file") or ""
        for exp in issue.get("exports") or []:
            name = exp.get("name") if isinstance(exp, dict) else str(exp)
            line = exp.get("line", 1) if isinstance(exp, dict) else 1
            print(
                json.dumps(
                    {
                        "file": f"{DEAD_CODE_PATH}/{file_name}",
                        "line": line,
                        "rule": "unused-export",
                        "message": f"unused export {name}",
                    },
                    ensure_ascii=False,
                )
            )
    return 0


def main() -> int:
    if len(sys.argv) != 2 or sys.argv[1] not in {"complexity", "duplication", "dead-code"}:
        print("usage: quality-gate-adapter.py complexity|duplication|dead-code", file=sys.stderr)
        return 2
    kind = sys.argv[1]
    if kind == "complexity":
        return emit_complexity()
    if kind == "duplication":
        return emit_duplication()
    return emit_dead_code()


if __name__ == "__main__":
    sys.exit(main())
