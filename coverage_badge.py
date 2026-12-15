#!/usr/bin/env python3
"""Gera/valida o badge de cobertura (shields endpoint) a partir do JaCoCo.

O plugin JaCoCo (pom.xml) gera target/site/jacoco/jacoco.xml na fase test.
Este script lê o contador LINE de nível de relatório e escreve
coverage-badge.json (formato do shields.io/endpoint), usado pelo badge
no README. Rode depois dos testes para atualizar o badge e commite o JSON.

Uso:
  python3 coverage_badge.py           # regenera coverage-badge.json
  python3 coverage_badge.py --check   # exit 1 se o JSON commitado estiver stale (uso no CI)
"""
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent
XML_PATH = ROOT / "target/site/jacoco/jacoco.xml"
BADGE_PATH = ROOT / "coverage-badge.json"


def line_coverage_percent() -> float:
    report = ET.parse(XML_PATH).getroot()
    for counter in report.findall("counter"):  # só os diretos de <report>
        if counter.get("type") == "LINE":
            covered = int(counter.get("covered", 0))
            missed = int(counter.get("missed", 0))
            total = covered + missed
            return 100.0 * covered / total if total else 0.0
    raise SystemExit("contador LINE não encontrado no jacoco.xml")


def badge_for(pct: float) -> dict:
    if pct >= 90:
        color = "brightgreen"
    elif pct >= 75:
        color = "yellowgreen"
    elif pct >= 60:
        color = "yellow"
    elif pct >= 40:
        color = "orange"
    else:
        color = "red"
    return {
        "schemaVersion": 1,
        "label": "coverage (linhas)",
        "message": f"{pct:.1f}%",
        "color": color,
    }


def main() -> int:
    check = "--check" in sys.argv[1:]
    if not XML_PATH.exists():
        print(f"aviso: {XML_PATH} nao existe; rode os testes primeiro", file=sys.stderr)
        return 0 if check else 2
    expected = badge_for(line_coverage_percent())
    if check:
        if not BADGE_PATH.exists():
            print("badge ausente: rode `python3 coverage_badge.py` e commite o JSON",
                  file=sys.stderr)
            return 1
        current = json.loads(BADGE_PATH.read_text(encoding="utf-8"))
        if current != expected:
            print(f"badge stale: commitado={current} calculado={expected} "
                  "— regenere com `python3 coverage_badge.py`", file=sys.stderr)
            return 1
        print(f"badge ok: {expected['message']}")
        return 0
    BADGE_PATH.write_text(json.dumps(expected, indent=2) + "\n", encoding="utf-8")
    print(f"badge atualizado: {expected['message']} ({expected['color']})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
