#!/usr/bin/env python3
"""Maakt testrapport.md uit features/*.feature, testresultaten.csv en defecten.csv.

Gebruik: py maak_testrapport.py [--check]
Met --check wordt niets geschreven; de afsluitcode is 1 als de invoer niet klopt
of als testrapport.md niet meer bij de invoer past.
"""
import csv
import pathlib
import re
import sys

HERE = pathlib.Path(__file__).resolve().parent
VERDICTS = {"pass", "fail", "inconclusive", "blocked"}
METHODS = {"automatisch", "handmatig"}
LABEL = {
    "pass": "✅ pass",
    "fail": "❌ fail",
    "retest": "🔁 fail, hersteld, hertest nodig",
    "inconclusive": "❔ onbeslist",
    "blocked": "⛔ geblokkeerd",
    "skip": "⬜ niet uitgevoerd",
}
NO_CLICK = "Klik op de NPC zelf niet getest"
SCENARIO = re.compile(r"(?:Abstract Scenario|Scenario): (.+)")


def read_features():
    cases, errors = {}, []
    for path in sorted((HERE / "features").glob("*.feature")):
        feature = rule = ""
        tags = []
        for line in path.read_text(encoding="utf-8").splitlines():
            text = line.strip()
            if text.startswith("@"):
                tags += text.split()
            elif text.startswith("Functionaliteit:"):
                feature, tags = text.split(":", 1)[1].strip(), []
            elif text.startswith("Regel:"):
                rule, tags = text.split(":", 1)[1].strip(), []
            elif match := SCENARIO.match(text):
                ids = [t[1:] for t in tags if t.startswith("@TC-")]
                modes = [t for t in tags if t in ("@auto", "@handmatig")]
                if len(ids) != 1 or len(modes) != 1:
                    errors.append(f"{path.name}: '{match[1]}' heeft niet precies één @TC en één @auto of @handmatig")
                elif ids[0] in cases:
                    errors.append(f"{path.name}: {ids[0]} bestaat al")
                else:
                    cases[ids[0]] = dict(name=match[1], feature=feature, rule=rule, file=path.name,
                                         mode="automatisch" if modes[0] == "@auto" else "handmatig",
                                         no_click="@zonder-klik" in tags)
                tags = []
    return cases, errors


def read_csv(name):
    with open(HERE / name, encoding="utf-8", newline="") as handle:
        return list(csv.DictReader(handle, delimiter=";"))


def judge(runs, defects):
    """De laatste run met een oordeel telt; een onbesliste run wist dat oordeel niet."""
    decided = [r for r in runs if r["uitslag"] in ("pass", "fail")]
    if decided:
        last = decided[-1]
        if last["uitslag"] == "fail" and defects and all(d["hersteld_in"] for d in defects):
            return "retest", last
        return last["uitslag"], last
    if runs:
        return runs[-1]["uitslag"], runs[-1]
    return "skip", None


# In de kolom hersteld_in van wat bij nader inzien een bewuste afwijking is.
NO_DEFECT = "geen defect"
# En van een melding die alleen door de manier van testen kwam.
TEST_FAULT = "fout in de test"


def unproven(defect):
    """Aangepast zonder dat de oorzaak vaststaat: dat is nog geen herstel."""
    return "Oorzaak niet bewezen" in defect["omschrijving"]


def outcome(defect):
    fix = defect["hersteld_in"]
    return "open" if not fix else "geen defect, bewuste afwijking" if fix == NO_DEFECT else \
        "geen defect, fout in de test" if fix == TEST_FAULT else \
        f"{'aangepast, oorzaak niet bewezen,' if unproven(defect) else 'hersteld'} in `{fix}`"


def cell(text):
    return (text or "").replace("|", "\\|")


def main():
    cases, errors = read_features()
    results, defects = read_csv("testresultaten.csv"), read_csv("defecten.csv")
    for row in results:
        where = f"testresultaten.csv: {row['testcase']} {row['datum']}"
        if None in row or None in row.values():
            errors.append(f"{where}: verkeerd aantal kolommen")
        if row["testcase"] not in cases:
            errors.append(f"{where}: onbekende testcase")
        if row["uitslag"] not in VERDICTS or row["methode"] not in METHODS:
            errors.append(f"{where}: onbekende uitslag of methode")
    for row in defects:
        # Leeg mag alleen bij een open defect: de testcase komt dan met het herstel.
        if row["testcase"] not in cases and (row["testcase"] or row["hersteld_in"]):
            errors.append(f"defecten.csv: {row['defect']} noemt een onbekende testcase")
    if errors:
        print("\n".join(errors))
        return 1

    by_case = {c: [r for r in results if r["testcase"] == c] for c in cases}
    bugs = {c: [d for d in defects if d["testcase"] == c] for c in cases}
    state = {c: judge(by_case[c], bugs[c]) for c in cases}
    count = lambda ids, s: sum(state[c][0] == s for c in ids)

    out = ["# Testrapport clienttests", "",
           "Gemaakt door `maak_testrapport.py`; wijzig dit bestand niet met de hand.",
           f"Laatste resultaat: {max(r['datum'] for r in results)}.", "",
           "## Samenvatting", "",
           "| Functionaliteit | Testcases | Pass | Fail | Hertest nodig | Onbeslist of geblokkeerd | Niet uitgevoerd |",
           "|---|---|---|---|---|---|---|"]
    features = list(dict.fromkeys(c["feature"] for c in cases.values()))
    groups = [(f, [i for i, c in cases.items() if c["feature"] == f]) for f in features]
    for name, ids in groups + [("**Totaal**", list(cases))]:
        out.append(f"| {name} | {len(ids)} | {count(ids, 'pass')} | {count(ids, 'fail')} | {count(ids, 'retest')} | "
                   f"{count(ids, 'inconclusive') + count(ids, 'blocked')} | {count(ids, 'skip')} |")
    out += ["", "Een onbesliste run telt nooit als pass. De status volgt de laatste run met een oordeel, "
            "ook als een latere run onbeslist was.", "", "## Uitslag per testcase"]
    for name, ids in groups:
        out += ["", f"### {name}", "", f"Scenario's: [`{cases[ids[0]]['file']}`](features/{cases[ids[0]]['file']})"]
        for rule in dict.fromkeys(cases[i]["rule"] for i in ids):
            out += ["", f"**{rule}**", "", "| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |",
                    "|---|---|---|---|---|---|---|"]
            for i in (i for i in ids if cases[i]["rule"] == rule):
                status, run = state[i]
                run = run or {}
                notes = [run.get("opmerking", "")]
                notes += [NO_CLICK] * cases[i]["no_click"]
                notes += [f"{d['defect']}: {outcome(d)}"
                          for d in bugs[i] if status in ("fail", "retest", "skip", "inconclusive")]
                label = LABEL[status]
                if status == "retest" and any(unproven(d) for d in bugs[i]):
                    label = label.replace("hersteld", "aangepast")
                out.append(f"| {i} | {cell(cases[i]['name'])} | {cases[i]['mode']} | {label} | "
                           f"{run.get('build', '')} | {cell(run.get('gemeten'))} | {cell('. '.join(n for n in notes if n))} |")
    out += ["", "## Defecten", "", "| Defect | Testcase | Omschrijving | Gevonden in | Hersteld in | Status |", "|---|---|---|---|---|---|"]
    for d in defects:
        status = (outcome(d) if d["hersteld_in"] in ("", NO_DEFECT, TEST_FAULT) else
                  "bevestigd in de client" if state[d["testcase"]][0] == "pass" else
                  "aangepast, oorzaak niet bewezen, hertest nodig" if unproven(d) else "hersteld, nog niet bevestigd")
        out.append(f"| {d['defect']} | {d['testcase'] or 'nog geen'} | {cell(d['omschrijving'])} | {d['gevonden_in']} | {d['hersteld_in']} | {status} |")
    out += ["", "## Uitvoeringen", "", "| Testcase | Datum | Build | Methode | Runs | Uitslag | Gemeten | Opmerking | Bewijs |",
            "|---|---|---|---|---|---|---|---|---|"]
    for r in results:
        out.append("| " + " | ".join(cell(r[k]) for k in ("testcase", "datum", "build", "methode", "runs")) +
                   f" | {LABEL[r['uitslag']]} | " + " | ".join(cell(r[k]) for k in ("gemeten", "opmerking", "bewijs")) + " |")
    text = "\n".join(out) + "\n"

    report = HERE / "testrapport.md"
    if "--check" in sys.argv:
        if not report.exists() or report.read_text(encoding="utf-8") != text:
            print("testrapport.md past niet bij de invoer; draai maak_testrapport.py")
            return 1
    else:
        report.write_text(text, encoding="utf-8", newline="\n")
    print(f"ok, {len(cases)} testcases, {len(results)} uitvoeringen, {len(defects)} defecten")
    return 0


if __name__ == "__main__":
    sys.exit(main())
