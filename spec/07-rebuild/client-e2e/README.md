# Clienttests: scenario's, testcases en uitslagen

Deze map beschrijft wat de speler in de 2.4.3-client (build 8606) moet zien, en wat daarvan is aangetoond.
De tests draaien tegen de echte client (`p0_client`) en horen niet bij `mvn test`.

| Bestand | Inhoud |
|---|---|
| `features/*.feature` | Scenario's in Gherkin (Nederlands, `# language: nl`) |
| `testresultaten.csv` | Een regel per uitvoering van een testcase |
| `defecten.csv` | Gevonden serverfouten en de commit die ze herstelt |
| `D-21-healthstone.md` | Onderzoek naar D-21, hersteld in `aec49411` |
| `testrapport.md` | Gemaakt uit de drie bovenstaande bronnen; niet met de hand wijzigen |

## Opbouw

- **Functionaliteit**: een groep spells of features.
- **Regel**: het testscenario, dus het gedrag dat bewezen moet worden.
- **Scenario**: een testcase met beginsituatie (`Gegeven`), handeling (`Als`) en verwachting (`Dan`).
- **`@TC-6.19`**: het vaste nummer, gelijk aan het rijnummer in de testlijst. Een letter erachter splitst een rij in losse testcases. `TC-O` is ouder werk, `TC-A` is aanvullend. Hernummer nooit.
- **`@auto`**: er is een script in `tools/client-e2e`. **`@handmatig`**: iemand voert de stappen zelf uit.
- **`@zonder-klik`**: het script opent het venster van de NPC met `.tester talk` (`docs/features/tester-talk.md`) en bedient het venster met de functies van de client. De klik met de rechtermuisknop is dan niet getest; het rapport zegt dat bij de testcase.

De bestaande `TP-`cases in `../test-cases.yaml` beschrijven protocol en server; hun Cucumber-scenario's draaien met een nagebootste client.

## Uitslagen

| Uitslag | Betekenis |
|---|---|
| `pass` | Alle verwachtingen zijn in de client aangetoond |
| `fail` | Minstens een verwachting klopt niet door de server |
| `inconclusive` | De opzet mislukte, bijvoorbeeld door een dood personage of een scriptfout. Telt nooit als pass |
| `blocked` | De test kon niet beginnen |

Een testcase zonder uitvoering staat in het rapport als "niet uitgevoerd". Een `fail` waarvan alle defecten een herstelcommit hebben, staat als "hertest nodig" tot een nieuwe run slaagt.

## Bijwerken

1. Nieuw gedrag: voeg een scenario toe met een nieuw nummer.
2. Na een run: voeg een regel toe aan `testresultaten.csv`. Wijzig oude regels niet.
3. Serverfout: voeg een regel toe aan `defecten.csv` en vul later de herstelcommit in. De testcase mag leeg blijven zolang het defect open is. Blijkt het een bewuste afwijking, zet dan `geen defect` in die kolom.
4. Draai `py maak_testrapport.py`. `--check` controleert of het rapport bij de invoer past.
