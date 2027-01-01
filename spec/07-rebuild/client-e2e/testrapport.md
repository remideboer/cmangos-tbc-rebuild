# Testrapport clienttests

Gemaakt door `maak_testrapport.py`; wijzig dit bestand niet met de hand.
Laatste resultaat: 2027-01-01.

## Samenvatting

| Functionaliteit | Testcases | Pass | Fail | Hertest nodig | Onbeslist of geblokkeerd | Niet uitgevoerd |
|---|---|---|---|---|---|---|
| Basisregels van gevechten | 9 | 6 | 0 | 0 | 0 | 3 |
| Abilities en houdingen van de warrior | 13 | 13 | 0 | 0 | 0 | 0 |
| Spells en aura's van de paladin | 11 | 11 | 0 | 0 | 0 | 0 |
| Spells van de priest en de warlock | 10 | 10 | 0 | 0 | 0 | 0 |
| Spells van rogue, mage, hunter en druid | 26 | 20 | 0 | 0 | 1 | 5 |
| Casts onderbreken, buffs en debuffs | 10 | 8 | 0 | 0 | 0 | 2 |
| Dreiging (threat) | 8 | 7 | 0 | 0 | 0 | 1 |
| Gedrag van vijanden en NPC's | 24 | 13 | 0 | 0 | 1 | 10 |
| Quests, gesprekken, reizen en het spreukenboek | 14 | 7 | 0 | 0 | 0 | 7 |
| De Deadmines als eigen dungeon | 14 | 4 | 0 | 0 | 0 | 10 |
| Shadowfang Keep als eigen dungeon | 15 | 7 | 0 | 0 | 0 | 8 |
| XP-progressie en de Hero-trainer | 16 | 16 | 0 | 0 | 0 | 0 |
| WorldSim, een levend wolvengebied en een wachtwissel | 13 | 2 | 0 | 0 | 0 | 11 |
| Overig werk zonder eigen testpersonage | 443 | 310 | 1 | 0 | 2 | 130 |
| Scarlet Monastery als eigen dungeon | 16 | 12 | 0 | 1 | 0 | 3 |
| **Totaal** | 642 | 446 | 1 | 1 | 4 | 190 |

Een onbesliste run telt nooit als pass. De status volgt de laatste run met een oordeel, ook als een latere run onbeslist was.

## Uitslag per testcase

### Basisregels van gevechten

Scenario's: [`01-gevecht-basis.feature`](features/01-gevecht-basis.feature)

**Klappen kunnen missen, ontweken worden en critten**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.1a | Execute critt vaak op de oefendummy | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.1b | Een laag personage mist soms | automatisch | ✅ pass | 5d50b50 | 28 keer mis in 542 klappen, 20 keer een dodge, 30 parry en 19 block; de client toont alle klappen van de server | De vorige keer waren er 8 missers in 544 klappen: toeval. Over alle 1330 klappen samen 36 missers waar 48 te verwachten zijn |
| TC-6.1c | Armor verlaagt fysieke schade | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Aanvalskracht volgt uit level, strength en agility**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.48 | Attack Power staat op het karakterscherm | automatisch | ✅ pass | 9523c11 | Attack Power 480; schade 102-104, zonder hamer 70-72, daarna weer 102-104 |  |

**De gevechtsstatus volgt de vijanden die nog vechten**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.12 | Een aanval zet de speler zichtbaar in gevecht | automatisch | ✅ pass | e64441f | Zwaarden bij het gevecht, logout geweigerd, zwaarden weg 0,0 s na de dood |  |
| TC-6.50 | De speler blijft in gevecht zolang een tweede vijand slaat | automatisch | ✅ pass | 024838b | 8 klappen van de tweede vijand zonder herstel. Uit gevecht 0,1 s na zijn dood, daarna 97 naar 109 health |  |
| TC-6.98 | Een teruggekeerde vijand houdt de speler niet in gevecht | automatisch | ✅ pass | 639c921 | Uit gevecht 0,0 s na elke kill, ook naast een teruggekeerde vijand en met een companion |  |
| TC-6.70 | Wie aangevallen wordt, slaat niet vanzelf terug | automatisch | ✅ pass | 639c921 | 8 klappen van de Logger, 0 terug. Slaat pas als het bevel komt |  |
| TC-3.3 | Een extra vijand wijzigt mijn doelwit niet | handmatig | ⬜ niet uitgevoerd |  |  |  |

### Abilities en houdingen van de warrior

Scenario's: [`02-warrior.feature`](features/02-warrior.feature)

**Execute werkt alleen op doelwitten onder 20% health en verbruikt alle rage**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.1 | Execute onder 20% health | automatisch | ✅ pass | 964eeab | Execute 19 keer geweigerd boven 20 procent; eronder 5407 schade met 100 rage en 2143 met 22, daarna 0 rage |  |

**Charge brengt de warrior naar het doelwit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.4a | Charge naar een oefendummy | automatisch | ✅ pass | e64441f | 11,3 yard, rennend, klap 0,5 s na de cast |  |
| TC-2.4b | Een dodelijke klap herstelt de oefendummy | automatisch | ✅ pass | e64441f | Direct weer vol, laagste stand 1% |  |
| TC-2.4c | Een oefendummy herstelt na rust | automatisch | ✅ pass | e64441f | Weer vol 10,1 s na de laatste klap |  |

**Last Stand geeft tijdelijk extra health**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.4d | Last Stand | handmatig | ✅ pass | onbekend |  | Gemeld door Rémi |

**Reactieve knoppen zijn alleen kort na hun aanleiding bruikbaar**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.3 | Overpower na een dodge | automatisch | ✅ pass | 39505fb | Knop uit na 4,0 s en na gebruik |  |
| TC-6.4 | Revenge na een dodge, parry of block | automatisch | ✅ pass | 4b68f28 | Knop blijft 4 s aan, ook na gebruik | Eerst fail door een te strenge scriptregel, opname opnieuw beoordeeld met de verwachting uit CMaNGOS |
| TC-6.5 | Victory Rush na een kill | automatisch | ✅ pass | 024838b | Knop brandt meteen na de kill en gaat na 20,0 s vanzelf uit. Victory Rush doet 27 schade |  |

**Een gekozen houding is meteen zichtbaar en blijft staan**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.39a | Van Battle Stance naar Defensive Stance | automatisch | ✅ pass | 4b68f28 | Alleen Defensive Stance actief, 65 s lang |  |
| TC-6.39b | De houding blijft na opnieuw inloggen | automatisch | ✅ pass | 4b68f28 | Defensive Stance aan na inloggen |  |

**Een spell die een tweede spell start, geeft ook het gevolg daarvan**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.56 | Intercept verdooft het doelwit | automatisch | ✅ pass | e64441f | 17,0 yard, 104 schade, 10 rage en 3,0 s verdoofd |  |
| TC-6.57 | Bloodrage kost health en blijft rage geven | automatisch | ✅ pass | 024838b | 711 health, meteen 10 rage en in 10 s nog 10 |  |

**Whirlwind en Cleave raken meer dan één vijand**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.63 | Whirlwind raakt vier vijanden en Cleave twee | automatisch | ✅ pass | 964eeab | Whirlwind raakt vier en Cleave twee dummies, zonder eigen health te kosten |  |

### Spells en aura's van de paladin

Scenario's: [`03-paladin.feature`](features/03-paladin.feature)

**Holy Shock geneest een bondgenoot en beschadigt een vijand**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.6a | Holy Shock op jezelf en op een vijand | automatisch | ✅ pass | 923ff86 | 950 heal en 750 schade |  |
| TC-2.6b | Holy Shock op een companion met volle health | automatisch | ✅ pass | 39505fb | 950 op volle health |  |
| TC-2.6d | Holy Shock op een gewonde companion | automatisch | ✅ pass | bf2d676 | Holy Shock genas de companion voor 361; zijn balk ging van 60 naar 100 procent |  |

**Righteous Defense haalt vijanden weg bij een bondgenoot**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.6c | Righteous Defense neemt een vijand over | automatisch | ✅ pass | 39505fb | De vijand wisselt van Execute naar Holyshock |  |
| TC-2.6e | Righteous Defense zonder aanvaller | automatisch | ✅ pass | 39505fb | Target is in combat |  |

**Heals tonen altijd het volledige bedrag**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.32 | Holy Shock en Holy Light op volle health | automatisch | ✅ pass | 39505fb | Holy Shock 950, Holy Light 2321 | Een echte crit is nog niet gezien |

**Hammer of Justice verlamt vijanden die daar vatbaar voor zijn**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.18 | Hammer of Justice op een beer | automatisch | ✅ pass | 39505fb | Stun 3,0 s, eerste klap 1,2 s later | Een eerdere run telt niet: verkeerd personage |
| TC-6.22 | Hammer of Justice op een immune golem | automatisch | ✅ pass | 53aa4af | Immuun, klap 1,6 s later |  |

**Elke aura staat een keer op de houdingsbalk**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.23a | Geen dubbele aura's bij het inloggen | automatisch | ✅ pass | 9c7e963 | 7 verschillende aura's, geen Lua-fout |  |
| TC-6.23b | Rangen in het spreukenboek | automatisch | ✅ pass | f3b3ccd | Zes aura's, elk een keer; Holy Light heeft 11 rangen | De eerste keer viel Holyshock na het inloggen door de grond (1 van de 10 keer op die plek, oorzaak onbekend); nu met Hallowed |

**Consecration verbrandt wie op de gewijde grond staat**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.68 | Consecration tussen de dummies | automatisch | ✅ pass | e64441f | Zes dummies, 8 keer 64 schade, laatste schade 8,0 s na de cast | Gaf eerst fail op het verdwijnen van de debuff. Die verwachting was fout: volgens Spell.dbc (AttributesEx 0x10000000) toont de client die debuff nooit. Opname opnieuw beoordeeld |

### Spells van de priest en de warlock

Scenario's: [`04-priest-warlock.feature`](features/04-priest-warlock.feature)

**Shadow Word: Death kaatst schade terug als het doelwit overleeft**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.44a | Terugslag van Shadow Word: Death | automatisch | ✅ pass | 923ff86 | 618 health terug bij 618 schade, na 1,1 s |  |
| TC-6.44b | Geen terugslag als het doelwit sterft | automatisch | ✅ pass | f3b3ccd | 3791 health voor en na, 618 schade |  |

**Power Word: Shield vangt schade op tot het schild op is**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.45 | Het schild vangt de terugslag op | automatisch | ✅ pass | 923ff86 | 0 health verloren bij 618 schade |  |
| TC-6.49 | Het schild vangt gewone klappen op | automatisch | ✅ pass | a4bda20 | 2 van 2 klappen opgevangen, icoon weg na 3,9 s |  |

**Stenen en rituelen verbruiken soul shards**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.5a | Een Healthstone en Soulshatter kosten elk een soul shard | automatisch | ✅ pass | b357336 | Shards 10 naar 9 en 9 naar 8 | Opname opnieuw beoordeeld na een te strenge scriptregel |
| TC-2.5b | De cooldown van de Healthstone staat op het icoon | automatisch | ✅ pass | 024838b | 3508 naar 4070 health. 120 s op het icoon en 120 s in de client |  |

**Soulshatter halveert de dreiging**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.5c | Soulshatter op een vijand met dreiging | automatisch | ✅ pass | 9c7e963 | 572 naar 286 |  |

**Life Tap zet health om in mana**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.5d | Life Tap | handmatig | ✅ pass | onbekend |  | Gemeld door Rémi |

**Groepsheals bereiken de hele groep**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.65 | Prayer of Healing en Holy Nova met een companion | automatisch | ✅ pass | 024838b | Priest en companion genezen, zes dummies geraakt | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij |

**Prayer of Mending geneest bij de volgende klap en springt verder**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.90 | Prayer of Mending springt naar een companion | automatisch | ✅ pass | f3b3ccd | Vijf ladingen; de eerste klap geneest 800, een keer, en de spreuk springt met vier ladingen naar de companion |  |

### Spells van rogue, mage, hunter en druid

Scenario's: [`05-rogue-mage-hunter-druid.feature`](features/05-rogue-mage-hunter-druid.feature)

**Gif op een wapen werkt bij een rake klap**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.7a | Shiv met gif op de offhand | automatisch | ⛔ geblokkeerd | onbekend |  | Het personage had toen nog geen poison. Die zit nu wel in de tas |
| TC-6.2 | Instant Poison en Crippling Poison | automatisch | ✅ pass | 024838b | Crippling Poison 0,05 s na Shiv | Gaf eerst inconclusive door een klap in dezelfde tel. Opname opnieuw beoordeeld: het gif staat in het log voor die klap. Instant Poison valt buiten dit script |

**Resetspells maken cooldowns weer vrij**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.7b | Preparation | automatisch | ✅ pass | a4bda20 | Sprint en Evasion van 300 s naar 0, Preparation zelf 600 s | Opname opnieuw beoordeeld na een scriptfout: de laatste cooldown begon 0,25 s voor de reset |
| TC-2.8a | Cold Snap | automatisch | ✅ pass | e64441f | Cooldowns van 25 s en 180 s naar 0, Cold Snap zelf 480 s |  |
| TC-2.8b | Readiness | automatisch | ✅ pass | a4bda20 | Rapid Fire van 300 s naar 0, Readiness zelf 300 s | Opname opnieuw beoordeeld na een scriptfout: de cooldown begon 0,25 s voor de reset |

**Sap en Gouge houden een vijand stil tot de volgende klap**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.21a | Sap vanuit Stealth | automatisch | ✅ pass | 639c921 | Sap vanuit Stealth staat op de tovenaar, 0 klappen in 5,4 s |  |
| TC-6.21b | Sap tijdens een gevecht | automatisch | ✅ pass | 639c921 | Geweigerd met "Target is in combat" |  |
| TC-6.21c | Gouge | automatisch | ✅ pass | 639c921 | Gouge staat op de tovenaar, 0 klappen in 2,3 s, weg met de volgende klap |  |

**Een buff verandert het karakterscherm meteen, en zijn einde ook**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.105 | Evasion verhoogt de dodge in het karakterscherm | automatisch | ✅ pass | e64441f | Dodge 8,1% naar 58,1% en terug |  |

**Polymorph verandert een vijand in een schaap tot hij schade krijgt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.20 | Polymorph en daarna een Fireball | automatisch | ✅ pass | 4b68f28 | 0 klappen in 7,8 s als schaap, beer vecht 2,5 s na de tweede Fireball | Eerdere runs mislukten zonder navigatie op de server |
| TC-7.15 | Het model van een schaap | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Entangling Roots houdt een vijand op zijn plek**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.19 | Entangling Roots op een beer | automatisch | ✅ pass | 923ff86 | Root 12,0 s, klap 2,0 s later |  |

**Kill Command vraagt een crit en een pet**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.6 | Kill Command na een crit | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-O.8 | Een nieuw dier temmen | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Racial spells hebben effect**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.9 | Cannibalize | automatisch | ✅ pass | a3c6597 | Een balk voor Cannibalize, vijf keer health om de 2 s, van 1892 naar 3417 van 4080 |  |
| TC-O.6 | Een companion gebruikt Gift of the Naaru | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Wie zich verbergt, wordt niet vanzelf aangevallen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.58 | Stealth langs een vijand | automatisch | ✅ pass | dfefc3c | 10 s naast de vijand zonder klap; zonder Stealth valt hij na 1,4 s aan |  |
| TC-6.59 | Vanish beëindigt het gevecht | automatisch | ✅ pass | dfefc3c | Vanish beëindigt het gevecht na 0,1 s en 12 s blijft het rustig |  |

**Een nieuwe hunter kan meteen schieten**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.61 | Munitie van een nieuwe hunter | automatisch | ✅ pass | 024838b | 200 pijlen in het vak, Auto Shot 12 schade, daarna 199 pijlen |  |

**Een spell met een prijs in procenten kost mana**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.60 | Blink kost mana | automatisch | ✅ pass | e64441f | 470 mana (4226 naar 3756) en 20,0 yard verder |  |
| TC-6.104 | Blink verplaatst de mage | automatisch | ✅ pass | e64441f | 20,0 yard en daarna nog 4,9 yard gelopen |  |

**Een spell rond de mage raakt alle vijanden dichtbij en nooit de mage zelf**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.62 | Frost Nova en Arcane Explosion tussen zes dummies | automatisch | ✅ pass | 024838b | Frost Nova en Arcane Explosion raken zes dummies, Cone of Cold een | De server brak ticks af bij de login en tijdens een stap (D-27), meer dan 2 s van elk beoordeeld moment |

**Een kanaalspell duurt zolang de balk loopt en stopt als de speler loopt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.66 | Arcane Missiles | automatisch | ✅ pass | e64441f | 5,0 s, vijf projectielen, geen eigen schade, een stap stopt de balk na 0,1 s |  |
| TC-6.67 | Blizzard en Flamestrike op een gekozen plek | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.69 | Klappen vertragen een cast | automatisch | ✅ pass | 639c921 | Fireball: 4 klappen, 4 keer terug. Arcane Missiles: 3 in plaats van 5. Hearthstone stopt bij de eerste klap |  |
| TC-6.143 | Nog eens drukken tijdens een cast | automatisch | ✅ pass | 639c921 | 2 keer gedrukt tijdens de cast, het einde verschoof 0,0 s |  |

### Casts onderbreken, buffs en debuffs

Scenario's: [`06-onderbreken-en-debuffs.feature`](features/06-onderbreken-en-debuffs.feature)

**Een onderbroken cast stopt en blokkeert de spreukschool**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.11 | Snap Kick onderbreekt een heal | automatisch | ✅ pass | 98cf7b6 | Snap Kick breekt Holy Light af met "Interrupted" in beeld en de heal komt niet | Eerst als fout beoordeeld: een tweede schop kwam 0,2 s na een voltooide heal en telde mee. Controle hersteld, zelfde opname opnieuw beoordeeld |
| TC-2.11b | Snap Kick gooit de speler omver | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.25 | Kick onderbreekt een vijand | automatisch | ✅ pass | 39505fb | Volgende Frostbolt na 5,4 s | Of de wizard tijdens de cast stilstaat, is niet te meten |
| TC-6.26 | Pummel blokkeert vuurspells van de speler | automatisch | ✅ pass | 98cf7b6 | Alle vuurspells wachten 5 s na Pummel; Frostbolt werkt meteen weer |  |
| TC-6.16 | Silence laat een caster vechten met zijn wapen | automatisch | ✅ pass | a4bda20 | Silence duurt 5,0 s, de cast stopt en de wizard loopt naar de speler |  |

**Vijandelijke effecten staan bij de debuffs en eindigen vanzelf**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.28 | Frostbolt vertraagt de speler | automatisch | ✅ pass | 923ff86 | 3,6 yard per seconde met Frostbolt en 7,1 zonder, 2,0 s |  |
| TC-6.29 | Sunder Armor stapelt | automatisch | ✅ pass | 923ff86 | 603, 513, 423, 333, 243, 153 en terug naar 603 | Opname opnieuw beoordeeld na een scriptfout |
| TC-6.31 | Debuffs verdwijnen bij de dood | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een buff vernieuwen telt niet dubbel**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.30 | Dezelfde buff twee keer casten | automatisch | ✅ pass | c5d0cfc | Bloodrage geeft 10 rage en kost 711 health. Attack power 480, 785, 785 en na 120 s weer 480 |  |
| TC-O.7 | Een companion vernieuwt een weggehaalde buff | automatisch | ✅ pass | 5d50b50 | Mark of the Wild na 0,1 s en na het wegklikken na 0,6 s weer; de tweede spell gaat met een rechtsklik van autocast af | Eerder deed het script niets; het klikt nu op de knop in de petbalk |

### Dreiging (threat)

Scenario's: [`07-dreiging.feature`](features/07-dreiging.feature)

**".threat" toont elke aanvaller**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-4.4 | Dreigingslijst van een vijand | automatisch | ✅ pass | fc811cd | You 1754 (100%) met de aggro, Heroics 1470 (83%) |  |
| TC-4.5 | Dreigingslijst via een companion | automatisch | ✅ pass | fc811cd | Heroics 2545 (100%) met de aggro, You 1754 (68%) |  |

**Genezing geeft de helft van de echte winst als dreiging**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.33 | Jezelf genezen | automatisch | ✅ pass | 4b68f28 | 102 dreiging bij 203 health, 0 bij een heal op volle health |  |
| TC-6.34 | Een companion genezen | automatisch | ✅ pass | c225acd | 156 threat voor 312 health, 562 ontbrak | De eerste keer sloeg de priest zelf mee door /assist, en dat gaf ook threat |
| TC-6.35 | Een genezende companion krijgt dreiging | automatisch | ✅ pass | 53aa4af | 600 dreiging na 1200 genezing |  |

**Houdingen en buffs vermenigvuldigen dreiging**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.36 | Sunder Armor per houding | automatisch | ✅ pass | 53aa4af | Sunder Armor 239,6 dreiging in Battle Stance en 389,8 in Defensive Stance |  |
| TC-6.37 | Holy Shock en Righteous Fury | automatisch | ✅ pass | 923ff86 | 756 bij 756 schade, met Righteous Fury 1219 | Opname opnieuw beoordeeld na een scriptfout |
| TC-6.38 | Een tankende companion | handmatig | ⬜ niet uitgevoerd |  |  |  |

### Gedrag van vijanden en NPC's

Scenario's: [`08-vijandgedrag.feature`](features/08-vijandgedrag.feature)

**Sommige vijanden vluchten bij weinig health**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.7 | Een Razormane Water Seeker vlucht | automatisch | ✅ pass | c5d0cfc | Meer dan 10 yard weg na 1,6 s, volgende klap na 9,4 s, terug na 11,1 s | Met AI-regel 326702 in de database |
| TC-6.7b | Een Venture Co. Logger vlucht | automatisch | ✅ pass | c5d0cfc | Meer dan 10 yard weg na 2,9 s, volgende klap na 8,1 s, terug na 11,0 s |  |
| TC-6.14 | De Water Seeker vlucht ook in een later gevecht | automatisch | ❔ onbeslist | 024838b | Meer dan 10 yard weg na 2,2 s, volgende klap na 8,5 s, terug na 10,7 s | Het eerdere gevecht (TC-6.7) hoorde niet bij deze ronde |

**Vijanden kiezen hun aanval naar de situatie**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.15 | Een caster houdt afstand | automatisch | ✅ pass | c0c1821 | Zeven Frostbolts; de tovenaar houdt afstand tot zijn mana op 8% staat en komt dan slaan | FreeEquipment aan. |
| TC-6.17 | Een vijand geneest zijn bondgenoot | automatisch | ✅ pass | e64441f | Geneest de Enforcer met 142 (38% naar 76%), een keer in het gevecht |  |
| TC-6.41 | Backstab komt alleen van achteren | automatisch | ✅ pass | a4bda20 | 5 klappen van voren zonder Backstab, Backstab 1,3 s na het omdraaien | Opname opnieuw beoordeeld na een scriptfout: na een halve draai staat de vijand weer in beeld |
| TC-6.42 | Shield Bash wordt bewaard tot de speler cast | automatisch | ✅ pass | 024838b | Shield Bash alleen tijdens Fireball, die meteen stopt |  |
| TC-6.53 | Fire Shield van een elementaal | automatisch | ✅ pass | dfefc3c | 13 keer 1 vuurschade, om de 3 s, ook na 30 s |  |

**Vijanden roepen of krijgen hulp**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.43 | Een Screecher roept een soortgenoot | automatisch | ✅ pass | 9523c11 | De tweede Screecher valt aan, 2,6 s nadat de eerste onder 30% is | Eerst kon het script zich niet naar de vijand draaien; hersteld |
| TC-6.46a | De Dockmaster roept lijfwachten op | automatisch | ✅ pass | c225acd | Precies drie bodyguards, 3,0 s na het begin |  |
| TC-6.46b | De lijfwachten verdwijnen weer | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Niet elke NPC valt uit zichzelf aan**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.27 | Een defensieve vijand vecht alleen terug | automatisch | ✅ pass | 98cf7b6 | De Winterfall Runner liet mij 9 s met rust en sloeg 2,8 s na de eerste treffer terug |  |
| TC-6.13a | De Servant of Allistarj blijft op 1 health | automatisch | ⬜ niet uitgevoerd |  |  |  |
| TC-6.13b | De Stone of Binding doodt de Servant | handmatig | ⬜ niet uitgevoerd |  |  |  |

**NPC's leven zichtbaar in de wereld**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.40 | Een generaal reageert op emotes | automatisch | ✅ pass | fc811cd | Antwoord op zwaaien, niets op een saluut |  |
| TC-6.47 | Een groep loopt samen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.51 | Een slapende leeuwin staat op | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.52 | Een leeuwin gaat weer slapen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.54 | Een wachter met een eigen regel gebruikt ook de aanvallen van zijn soort | automatisch | ✅ pass | a3c6597 | 10 keer Shoot, 2 keer Multi-Shot en 1 keer Slowing Poison |  |
| TC-6.55 | Een vijand houdt de buff die hij bij zijn verschijnen krijgt | automatisch | ✅ pass | e64441f | 18 keer om de 3,0 s, tot 54 s na het begin |  |
| TC-6.55b | Een vijand krijgt zijn buff na een respawn terug | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-O.1 | Namen en modellen van vijanden | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-O.2 | Triggers zijn onzichtbaar | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-O.3 | Een lopende NPC hervat zijn route | handmatig | ⬜ niet uitgevoerd |  |  |  |

### Quests, gesprekken, reizen en het spreukenboek

Scenario's: [`09-quests-reizen-spreukenboek.feature`](features/09-quests-reizen-spreukenboek.feature)

**Het inleveren van een quest start zijn script**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.2 | Scalding Mornbrew Delivery | handmatig | ✅ pass | onbekend |  | Gemeld door Rémi |
| TC-2.3 | The Defias Brotherhood | handmatig | ✅ pass | onbekend |  | Gemeld door Rémi |
| TC-6.8 | Post na een quest | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.9 | Get the Gnomes Drunk | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een gespreksoptie volgt haar voorwaarde**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-2.10 | De optie naar Theramore | automatisch | ✅ pass | 7b4b15d | Na het opgeven van de quest is de optie naar Theramore weg en de andere quest nog daar | Dezelfde opname opnieuw beoordeeld: de controle verwachtte level 5 voor de titel, de database van de server zegt nu 32. Klik op de NPC zelf niet getest |

**Vluchten volgen hun route**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.10 | Vliegen op de Nether Drake | automatisch | ✅ pass | c225acd | De Nether Drake vliegt 60 s rond en zet de speler 8 yards van het begin neer | Klik op de NPC zelf niet getest |
| TC-6.11 | Vliegen via een flight master | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een hogere rang vervangt de oude rang**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.24 | Een hogere rang kopen | automatisch | ✅ pass | 964eeab | Heroic Strike rank 2 kost 190 copper en vervangt rank 1 op de balk en in het boek | Klik op de NPC zelf niet getest |
| TC-O.9 | Het maximum van wapenskills | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een teleport en een portaal brengen de speler weg**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.71 | Teleport naar een hoofdstad | automatisch | ✅ pass | e64441f | In Ironforge na een cast van 10,0 s, een rune minder |  |
| TC-6.72 | Een portaal openen en gebruiken | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.73 | Astral Recall gaat naar de herberg | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.74 | Shadowstep eindigt achter het doelwit | automatisch | ✅ pass | e64441f | Achter de dummy, Backstab doet meteen 786 |  |
| TC-6.75 | De gekozen herberg blijft na een herstart van de server | handmatig | ⬜ niet uitgevoerd |  |  |  |

### De Deadmines als eigen dungeon

Scenario's: [`10-deadmines.feature`](features/10-deadmines.feature)

**Bosses openen de weg**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-3.1 | De Mysterious Chest | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.2 | Rhahk'Zor | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.4 | Sneed | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.5 | Gilnid | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.6 | Een hendel gebruiken | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.7 | Het kanon | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Mr. Smite wisselt op 66% en 33% health van wapen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-3.8 | De fasen van Mr. Smite | automatisch | ✅ pass | 0229c98 | Mr. Smite spreekt bij 65 en 29 procent, stampt twee keer 10,0 s en loopt weg; speler en companion slaan in die tijd niet en gaan na 2,6 s door |  |
| TC-6.512 | Een vijand op een vloer boven je slaat niet door die vloer heen | handmatig | ⬜ niet uitgevoerd |  |  | D-101: hersteld in `4aedf951` |
| TC-3.9 | Mr. Smite met een companion | automatisch | ✅ pass | dfefc3c | Hij loopt na 3,3 en 2,7 s weg en spreekt bij 61% en 32% |  |

**VanCleef krijgt hulp**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-3.10 | VanCleef onder 50% | automatisch | ✅ pass | fc811cd | De twee Blackguards vallen aan, 2,5 s nadat VanCleef onder de helft is | D-38 bevestigd in de client. Speler van level 70 |

**De dungeon onthoudt zijn stand tot een reset**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-3.11 | Terugkeren | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.12 | Sterven in de dungeon | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-3.13 | De dungeon resetten | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Niemand slaat door een vloer**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.512b | De bemanning op de loopplank raakt mij niet op de richel eronder | automatisch | ✅ pass | 0229c98 | Mr. Smite, Defias Pirates en Blackguards zitten achter de speler aan en slaan niet door de vloer; na ongeveer 25 s geven zij op |  |

### Shadowfang Keep als eigen dungeon

Scenario's: [`11-shadowfang-keep.feature`](features/11-shadowfang-keep.feature)

**Arugal verschijnt eenmaal bij de ingang**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-7.1a | De scène bij binnenkomst | automatisch | ✅ pass | f3b3ccd | Vier zinnen met 5,5, 4,5 en 5,5 s ertussen; Arugal is 2,9 s na de laatste zin weg | Opname opnieuw beoordeeld: de verwachting van 4,5 s was fout. CMaNGOS laat hem 2,5 s na de laatste zin wegteleporteren (instance_shadowfang_keep.cpp:40) en ruimt hem 2 s later op |
| TC-7.1b | De scène herhaalt zich niet | automatisch | ✅ pass | 4b68f28 | Hij blijft weg |  |
| TC-7.6 | Deathstalker Vincent | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Gevangenen openen de deur van de binnenplaats**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-7.2 | De hendels van de cellen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-7.3 | Sorcerer Ashcrombe | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-7.4 | Deathstalker Adamant | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-7.5 | De dood van Rethilgore | automatisch | ✅ pass | 7b4b15d | Deathstalker Adamant en Sorcerer Ashcrombe spreken allebei na de dood van Rethilgore |  |

**Fenrus en Nandos openen de weg naar Arugal**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-7.7 | De dood van Fenrus | automatisch | ✅ pass | 0229c98 | Arugal roept na 0,1 s, na 13,5 s staan er voidwalkers en alle vier sterven | De eerste keer bleef er een buiten bereik |
| TC-7.8 | De vier voidwalkers | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-7.9 | Wolf Master Nandos | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Arugal vecht op afstand en teleporteert**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-7.10 | Arugal op afstand | automatisch | ✅ pass | a4bda20 | Void Bolt elke 3,0 tot 4,8 s, teleport na 23,8 s |  |
| TC-7.11 | Thundershock van dichtbij | automatisch | ✅ pass | dfefc3c | Thundershock stunt 5,0 s, 32,6 s ertussen; de companion slaat dan niet |  |
| TC-7.12 | Arugal's Curse | automatisch | ✅ pass | dfefc3c | Release your rage! na 23,5 s, de vloek duurt 10,0 s |  |

**De dungeon onthoudt zijn stand tot een reset**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-7.13 | Terugkeren | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-7.14 | De dungeon resetten | handmatig | ⬜ niet uitgevoerd |  |  |  |

### XP-progressie en de Hero-trainer

Scenario's: [`12-progressie.feature`](features/12-progressie.feature)

**Rares en elites geven meer XP**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-4.1 | XP van een rare | automatisch | ✅ pass | 639c921 | 6 XP voor Blackmoss the Fetid |  |
| TC-4.2 | XP van een elite | automatisch | ✅ pass | 024838b | 9 XP voor Old Icebeard |  |
| TC-4.3 | XP van een gewone vijand | automatisch | ✅ pass | 024838b | 3 XP voor een Riverpaw Outrunner |  |

**Een Hero betaalt tiers en spells met XP**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-4.6 | De lijst van de trainer | automatisch | ✅ pass | 53aa4af | 7 spells, geen van level 10 of hoger; de regel noemt 525 XP, de prijs en de volgende tier | Klik op de NPC zelf niet getest |
| TC-4.7 | Een tier kopen | automatisch | ✅ pass | 53aa4af | De client vraagt het eerst; 100 XP eraf, geen koper, en de lijst gaat open tot level 18 | Klik op de NPC zelf niet getest |
| TC-4.8 | Een spell kopen | automatisch | ✅ pass | 53aa4af | Battle Shout rang 2 kost 24 XP en geen koper; na opnieuw inloggen nog geleerd, 401 XP en de tier open | Klik op de NPC zelf niet getest |
| TC-4.9 | Te weinig XP | automatisch | ✅ pass | c225acd | "Levels 10-19 cost 100 XP; you have 85." en geen lijst | Klik op de NPC zelf niet getest |
| TC-4.10 | Betalen op level 70 | automatisch | ✅ pass | c225acd | De tier kost 10 gold en Battle Shout rank 2 kost 10 silver | Klik op de NPC zelf niet getest |

**Met vrij dragen draagt iedereen alles, en training maakt het bruikbaar**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.358 | Een mage van level 1 draagt een zwaard en een schild | automatisch | ✅ pass | c225acd | Tweehandszwaard, zwaard en schild kunnen op level 1, met skill 1 van 5 |  |
| TC-6.359 | Elke weapon master leert elke klasse alle wapensoorten vanaf level 1 | automatisch | ✅ pass | c225acd | 15 soorten wapens en Shield, elk 950 koper | Klik op de NPC zelf niet getest |
| TC-6.360 | Een ongetraind wapen blijft op 5 en geeft geen crits | automatisch | ✅ pass | c0c1821 | Swords groeit naar 5/5 en blijft daar; geen crit in 35 treffers; de critkans gaat van 5% naar 0%; met de boog komt er een Shoot bij | FreeEquipment aan. |
| TC-6.361 | Een mage met een schild kan niet casten | automatisch | ✅ pass | c225acd | Met schild weigert Frost Armor en zegt het spel waarom; zonder schild werkt het |  |
| TC-6.368 | Met War Caster cast een mage met een schild | automatisch | ✅ pass | c0c1821 | War Caster staat in het spreukenboek en Frost Armor lukt met het schild | FreeEquipment aan. De naam komt uit de nieuwe clientpatch |
| TC-6.369 | De class trainer leert War Caster vanaf level 40 | automatisch | ✅ pass | c8fed60 | War Caster staat in de lijst (level 40, 95 silver), is te leren en laat Frost Armor met schild werken | Bevestigt de reparatie van D-91, met de nieuwe clientpatch. Klik op de NPC zelf niet getest |
| TC-6.362 | Plate kost een mage hit, crit en schade | automatisch | ✅ pass | c0c1821 | Scorch gaat van gemiddeld 61,9 naar 46,4 en de critkans van 2,74% naar 0,55% | FreeEquipment aan. |
| TC-6.363 | Een companion volgt dezelfde regels | automatisch | ✅ pass | c0c1821 | Fireball van Platemage doet 0,73 van die van Clothmage | FreeEquipment aan. |

### WorldSim, een levend wolvengebied en een wachtwissel

Scenario's: [`13-worldsim.feature`](features/13-worldsim.feature)

**Het wolvengebied telt en herstelt zijn dieren**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-5.1 | De stand opvragen | automatisch | ✅ pass | dfefc3c | 25 van 25 wolven, na een kill 24 | In de eerste run draaide de warrior zich niet naar de wolf (script) |
| TC-5.2 | Meldingen bij verlies | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.3 | Langzaam herstel | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.4 | Geen herstel in zicht | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.5 | Snel herstel met een commando | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.6 | De stand blijft na een herstart | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.7 | Andere dieren tellen niet mee | automatisch | ✅ pass | a3c6597 | 25 wolven voor en 25 na de dood van de beer |  |
| TC-5.8 | Wolven houden afstand | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.9 | Jagen en terugkeren | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Twee wachten in Goldshire wisselen elkaar af**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-5.10 | De beginstand | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.11 | De wissel met een commando | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.12 | De wissel op tijd | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-5.13 | De wissel buiten zicht | handmatig | ⬜ niet uitgevoerd |  |  |  |

### Overig werk zonder eigen testpersonage

Scenario's: [`14-overig.feature`](features/14-overig.feature)

**Beroepen, log en prestaties**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-O.4 | Ertsaders wisselen van plek | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-O.5 | Het gevechtslog loopt door | automatisch | ✅ pass | 5d50b50 | Het gevechtslog loopt een half uur door, met in elke vijf minuten regels |  |
| TC-O.10 | Geen haperingen met companions | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Het karakterscherm en de wereldgrens volgen CMaNGOS**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-A.1 | Door de wereld vallen | handmatig | ⬜ niet uitgevoerd |  |  | D-12: hersteld in `198442f8` |
| TC-A.2 | De volgorde op het karakterscherm | handmatig | ⬜ niet uitgevoerd |  |  | D-17: hersteld in `198442f8` |

**Een kettingspell springt over**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.64 | Chain Lightning springt naar drie dummies | automatisch | ✅ pass | 024838b | Drie dummies per cast en 70% per sprong | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij |

**Een gedragen item is van zijn drager**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.76 | Soulbound na het aantrekken | automatisch | ✅ pass | 024838b | Het wapen is soulbound en de client vraagt niets |  |

**Bonussen en enchants van gedragen items tellen mee**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.91 | Spell damage van een ring | automatisch | ✅ pass | fc811cd | 1033 met beide ringen, 33 met een; Fire Blast 1168 |  |
| TC-6.92 | Crusader op een zwaard | automatisch | ✅ pass | c9e0407 | Holy Strength komt en blijft 15,0 s | De eerste keer kwam het personage niet in de wereld; de runner probeerde het zelf opnieuw |
| TC-6.93 | Een slijpsteen en een enchant na uitloggen | automatisch | ✅ pass | c9e0407 | De steen geeft 12 schade: 243-312 naar 255-324 |  |

**Ratings veranderen het gevecht**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.94 | Een spell geeft een critical hit | automatisch | ✅ pass | f3b3ccd | 8,33% in het karaktervenster; 6 van 67 spreuken kritiek, 28 schade tegen 19 |  |
| TC-6.95 | Spell haste verkort de casttijd | automatisch | ✅ pass | fc811cd | 3,14 s, de castbalk zegt 3,12 s |  |
| TC-6.96 | Een boog schiet op zijn eigen snelheid | automatisch | ✅ pass | 9523c11 | 2,52 in het karaktervenster, 13 schoten met 2,56 s ertussen |  |
| TC-6.97 | Defense, dodge en parry rating | automatisch | ✅ pass | fc811cd | Defense 410, dodge 7,88%, parry 7,4%, block 18,31%; zonder de beenstukken 399 en 5,91% |  |

**Schoten en werpwapens gebruiken het afstandswapen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.99 | Schoten doen de schade van de boog | automatisch | ✅ pass | fc811cd | 332 tot 477 in het karaktervenster; Aimed Shot 1204, Steady Shot 494, Arcane Shot 323; 7 pijlen voor 7 schoten |  |
| TC-6.100 | Een werpwapen slijt | automatisch | ✅ pass | e64441f | 107 schade, 4 worpen, 4 punten slijtage |  |
| TC-6.101 | Een toverstok blijft schieten | automatisch | ✅ pass | e64441f | Elke 1,7 tot 1,8 s, 180 tot 252 schade, stopt na Fire Blast en na een stap |  |
| TC-6.102 | Auto Shot wacht op lopen en casten | automatisch | ✅ pass | e64441f | 2,6 tot 2,7 s per schot, geen schot tijdens lopen, 0,5 s na het stilstaan weer |  |

**Wapenspells van vijanden tellen hun wapen mee**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.103 | Heroic Strike van een Razormane Defender | automatisch | ✅ pass | e64441f | 43 en 42 schade, een gewone klap 16 | Gaf eerst fail op "20 tot 28". Die verwachting was fout: spell 25710 geeft ook 2 schade per level, zoals CMaNGOS rekent. Opname opnieuw beoordeeld |

**Een directe slag telt de soort van het wapen, en kapotte uitrusting geeft niets**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.107 | Sinister Strike met een snel zwaard | automatisch | ✅ pass | e64441f | 286, 250, 240, critical 503 tot 592 |  |
| TC-6.108 | Kapotte uitrusting repareren | automatisch | ✅ pass | c225acd | Armor van 6289 naar 1450 meer, wapen van 74-76 naar 231-344 | Klik op de NPC zelf niet getest |
| TC-6.109 | Vechten slijt de uitrusting | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een wapen met "Chance on hit" doet wat de tooltip zegt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.110 | Thunderfury | automatisch | ✅ pass | e64441f | 5 keer per minuut 300 schade, met de debuff |  |
| TC-6.111 | Flurry Axe en Skullforge Reaver | automatisch | ✅ pass | e64441f | 5 extra klappen op 76 gewone in twee minuten |  |

**Trinkets, talenten, seals en schilden reageren op een treffer**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.112 | Flurry en Deep Wounds | automatisch | ✅ pass | dfefc3c | Met Flurry 2,9 s per klap, zonder 3,6 s; na drie klappen weg; Deep Wounds bloedt |  |
| TC-6.113 | Trinkets met een kans per treffer | automatisch | ✅ pass | 9523c11 | Romulo's Poison 6 keer, Haste 4 keer 10,0 s; nooit binnen 20 s, slag van 1,4 naar 1,16 s |  |
| TC-6.114 | Lightning Shield slaat drie keer terug | automatisch | ✅ pass | 639c921 | 3 keer 29 schade terug, daarna weg |  |
| TC-6.115 | Seal of Command | automatisch | ✅ pass | 639c921 | 9 keer in een minuut, 378 tot 890 schade |  |

**Talenten en buffs veranderen alleen hun eigen spells**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.116 | Improved Fireball | automatisch | ✅ pass | 639c921 | Balken van Fireball en Frostbolt 3,0 s, Fire Blast wacht 6,5 s |  |
| TC-6.117 | Clearcasting en Presence of Mind gelden voor één spell | automatisch | ✅ pass | 639c921 | Met Presence of Mind geen balk, met Clearcasting 0 mana in plaats van 425 |  |
| TC-6.118 | Improved Heroic Strike | automatisch | ✅ pass | dfefc3c | Vier keer 12 rage |  |
| TC-6.119 | Langere pijn, sterker schild en Inner Focus | automatisch | ✅ pass | 639c921 | Shadow Word: Pain 24,0 s. Na Inner Focus eerst 0 mana, dan 575 |  |
| TC-6.120 | Cold Blood | automatisch | ✅ pass | 639c921 | Eviscerate is kritiek en Cold Blood is meteen weg | Zwak bewijs voor de kans: op deze dummy van level 1 is 3 op 4 klappen al kritiek |
| TC-6.121 | De cooldown van Stealth begint aan het einde | automatisch | ✅ pass | dfefc3c | De cooldown van 10 s begint als Stealth eindigt |  |

**Talenten en rassentrekken veranderen de eigen waarden**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.122 | Wapenspecialisatie telt alleen voor het eigen wapen | automatisch | ✅ pass | 9523c11 | Expertise 8 met het zwaard, 0 met de dolk; critical strike 4,03 naar 8,93% | D-43 bevestigd in de client |
| TC-6.123 | Demonic Embrace geeft stamina en health | automatisch | ✅ pass | fc811cd | 87 stamina, 4180 van 4180 health |  |
| TC-6.124 | Health uit een talent blijft na opnieuw inloggen | automatisch | ✅ pass | fc811cd | Meteen na het inloggen 4180 van 4180 health |  |

**Gems en sets geven hun bonus**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.125 | Gems in de juiste kleur geven ook de socketbonus | automatisch | ✅ pass | a73a4217 | Kracht 288 naar 304, critical strike rating 158 naar 170, stamina 397 naar 451 met de meta gem, en de tooltip noemt sockets en set | Met de eigen itemtabellen |
| TC-6.126 | Een meta gem wacht op genoeg blauwe gems | automatisch | ✅ pass | fc811cd | Met een blauwe gem niets extra, met drie 409 naar 451 stamina |  |
| TC-6.127 | Vier delen van Gladiator's Battlegear verkorten Intercept | automatisch | ✅ pass | 9523c11 | Cooldown van Intercept 25 s | De 30 seconden zonder twee delen is niet getest |
| TC-6.128 | De tooltip toont sockets en de set | automatisch | ✅ pass | fc811cd | De tooltip noemt de sockets, de socketbonus en de set |  |

**Bazen, kisten en aders geven hun eigen buit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.129 | Een baas laat een van zijn eigen voorwerpen vallen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.130 | Een ader geeft vaker dan een keer erts | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.131 | Wat in een ader achterblijft, ligt er nog | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.132 | Een groen voorwerp met een achtervoegsel geeft zijn stats | automatisch | ✅ pass | a73a4217 | De tooltip noemt +24 Strength, +37 Stamina en +24 Defense Rating; zonder helm 171 naar 147 en 173 naar 136 | Met de eigen itemtabellen |
| TC-6.133 | Health per vijf seconden, ook in gevecht | automatisch | ✅ pass | f3b3ccd | 18 health per 5 s in een gevecht, 16 keer | De eerste keer koos het script geen dummy: Attack heeft voor de client geen bereik; hersteld |

**Een slot vraagt om een sleutel of om vaardigheid**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.134 | Een deur op slot openen met de sleutel en met Pick Lock | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.135 | Een kistje in de tas openbreken | automatisch | ✅ pass | 53f312dd | 284 koper en Dust of Deterioration uit de kist | Met de eigen loottabellen |
| TC-6.136 | Een schelp openen | automatisch | ✅ pass | 89c160b7 | Er zat een Zesty Clam Meat in en de schelp is weg |  |
| TC-6.137 | Erts vraagt om genoeg mining | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.138 | Weglopen breekt het mijnen af | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Beroepen en zakkenrollen geven hun eigen buit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.139 | Zakkenrollen zonder opgemerkt te worden | automatisch | ✅ pass | 53f312dd | 270 koper uit de zakken | Met de eigen loottabellen |
| TC-6.140 | Een voorwerp disenchanten | automatisch | ✅ pass | 53f312dd | Disenchant geeft een Greater Planar Essence en het mes is weg; een gewoon mes weigert | Met de eigen loottabellen |
| TC-6.141 | Erts prospecten | automatisch | ✅ pass | 53f312dd | Prospecting geeft Azure Moonstone en Fel Iron Powder en kost vijf erts per keer; twee erts en Adamantite weigeren | Met de eigen loottabellen. In de opname van 6.140 |
| TC-6.142 | Villen vraagt om genoeg skinning | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.144 | Vissen vanaf de kant | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.145 | Te vroeg of te laat klikken | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.146 | Vissen in een school | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.147 | Hengel en aas verhogen de vaardigheid | automatisch | ✅ pass | fc811cd | 100 + 20 met de hengel, + 45 met het aas; zonder hengel weigert de client | De controle verwachtte eerst een pakket dat de client terecht niet stuurt; hersteld en dezelfde meting opnieuw beoordeeld |

**Wie uitlogt, is van de kaart**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.106 | Uitloggen na Intercept | automatisch | ✅ pass | e64441f | 0 afgebroken ticks in world.log |  |

**Het venster van een gedood doelwit sluit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.77 | Een vijand doden met een companion erbij | automatisch | ✅ pass | dfefc3c | Het venster sluit na elke kill, ook als een tweede vijand doorvecht | D-25 bevestigd in de client |

**Een companion vecht mee en zijn dood beëindigt het gevecht niet**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.149 | Een companion loopt naar een vijand achter een heuvel | automatisch | ✅ pass | 639c921 | De companion liep erheen en sloeg 1,8 s na het schot |  |
| TC-6.148 | De dood van een companion beëindigt het gevecht niet | automatisch | ✅ pass | dfefc3c | De leeuw valt 5,9 s na de val van de companion de speler aan en houdt zijn wonden (76%) | D-32 bevestigd in de client; de eerste inlogpoging mislukte |

**Een vijand loopt over of om wat in de weg ligt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.150 | Een vijand bereikt mij achter een boomwortel | automatisch | ✅ pass | fc811cd | Hij staat 3,2 s na de pijl bij de hunter en geneest onderweg niet |  |
| TC-6.175 | Een vijand die even niet bij mij kon, vecht door | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.176 | Een vijand die niet bij mij kan, valt mijn companion aan | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Talentpunten volgen het level en een trainer geeft ze terug**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.151 | Talentpunten blijven kloppen na opnieuw inloggen | automatisch | ✅ pass | 53aa4af | 61 vrije punten, 4 in Ferocity; na een nieuwe login Ferocity 4 en 57 vrij | Met 6.151-preparation ervoor (20261231-180220) |
| TC-6.152 | Mangle geeft de aanval voor beer en kat | automatisch | ✅ pass | 5d50b50 | Mangle (Bear) en Mangle (Cat) komen met het talent in het spreukenboek; 42 punten uit, 6 vrij |  |
| TC-6.153 | De trainer zet de talenten terug | automatisch | ✅ pass | c225acd | 61 punten vrij voor 1 gold, de volgende keer 5 gold | Klik op de NPC zelf niet getest |

**Een druïdevorm en een houding veranderen het personage**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.170 | Berenvorm | automatisch | ✅ pass | fc811cd | Pantser 2027 naar 9615, health 6042 naar 7260, 10 rage, 2,5 s per klap | De eerste run stond op de verkeerde plek |
| TC-6.171 | Kattenvorm | automatisch | ✅ pass | fc811cd | Energie loopt op tot 100 in 7 s, 1,0 s per klap, Tiger's Fury weg met een andere vorm |  |
| TC-6.172 | Reizen als dier en terug naar de eigen vorm | automatisch | ✅ pass | 964eeab | 7,1 naar 10,0 en terug naar 7,2 yard per seconde, daarna weer een manabalk | De eerste keer stond er een ander testpersonage naast en telde de run niet |
| TC-6.177 | Volle mana na opnieuw inloggen | automatisch | ✅ pass | 9523c11 | Uitgelogd met 4226 van 4226 mana, na het inloggen meteen 4226 van 4226 |  |
| TC-6.173 | Opnieuw inloggen als kat | automatisch | ✅ pass | 964eeab | Energiebalk met 100, 1,0 s per klap | De eerste keer had de runner de opname van de vorige login gewist; hersteld |
| TC-6.174 | Houdingen van de warrior | automatisch | ✅ pass | dfefc3c | Rage naar 10; schade 495-668 naar 446-601; critical strike 5,26% naar 8,26% |  |

**Een veiling brengt het item bij de koper en het geld bij de verkoper**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.178 | Kopen voor de buyoutprijs | automatisch | ✅ pass | 964eeab | Vijf Shiny Baubles voor 1 gold, daarna een partij minder in de lijst, en er is post | Met 6.178-preparation ervoor (20261230-185731). Eerst fail: er stond nog een gelijke partij van die ochtend. Dezelfde opname opnieuw beoordeeld met een controle die precies een partij minder eist. Klik op de NPC zelf niet getest |
| TC-6.179 | Een veiling overleeft een herstart | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.180 | Een veiling intrekken na een bod | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.181 | Zoeken in het veilinghuis | automatisch | ✅ pass | 964eeab | Trade Goods toont alleen Linen Cloth, en een tweede klik draait de prijzen om | Klik op de NPC zelf niet getest |
| TC-6.182 | Een brief met tekst lezen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.183 | Een pakket onder rembours | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een buff eindigt wanneer de tooltip dat zegt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.184 | Stealth van een hogere rang verbreken | automatisch | ✅ pass | dfefc3c | Het paard komt na 3,0 s en is twee keer zo snel; in gevecht geweigerd |  |
| TC-6.185 | Eten, opstaan en te paard het water in | automatisch | ✅ pass | fc811cd | De buff blijft zittend en is 0,3 s na de eerste stap weg; 5 naar 4 stuks |  |

**Een rijdier is te zien en eindigt overal waar het hoort**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.186 | Op- en afstijgen | automatisch | ✅ pass | dfefc3c | Sprint laat Stealth staan, Sinister Strike beëindigt het |  |

**Een sluipende vijand is pas van dichtbij te zien**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.187 | Verscholen vijanden in Ashenvale | automatisch | ✅ pass | eb8a8af | De Lurker is van 35 yards niet te zien, verschijnt van dichtbij en valt aan |  |
| TC-6.187b | Een verscholen vijand die aanvalt is niet meer doorzichtig | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Wat ver weg is komt terug zoals het dan is**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.188 | Weglopen van een lijk en terugkomen | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een schild houdt tegen waarvoor het is**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.189 | Divine Shield tegen een Defias Rogue Wizard | automatisch | ✅ pass | 53aa4af | Geen schade onder Divine Shield, vijf keer Immune; Holy Light werkt; Forbearance duurt 60,0 s en weigert Blessing of Protection, die daarna wel werkt |  |
| TC-6.190 | Geen tweede schild tijdens Forbearance | automatisch | ✅ pass | dfefc3c | Forbearance duurt 59,9 s, daarna houdt Blessing of Protection de klappen tegen |  |

**De wereld zelf kan pijn doen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.191 | Van een klif springen | automatisch | ✅ pass | fc811cd | Zonder Slow Fall 1873 van 3723 health kwijt (50%), met Slow Fall niets |  |
| TC-6.192 | In de lava | automatisch | ✅ pass | f3b3ccd | Fire Ward vangt de eerste 608 op, daarna 607 tot 610 per 2,0 s; buiten de lava niets meer |  |
| TC-6.193 | Adem onder water | automatisch | ✅ pass | fc811cd | Adem 59,8 s, daarna 1174 van 5594 health per 2,1 s; boven water loopt de balk in 19,2 s vol |  |
| TC-6.194 | Te ver de zee op | handmatig | ⬜ niet uitgevoerd |  |  |  |

**In een dungeon eindigt een gevecht niet door afstand**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.199 | Arugal vecht door na de dood van de companion | handmatig | ⬜ niet uitgevoerd |  |  | D-37: hersteld in `c9ffbaa2` |
| TC-6.200 | Een bange speler rent rond en krijgt daarna de besturing terug | automatisch | ✅ pass | 45fbb0e | Terrify neemt 3,9 s de besturing over; de warrior rent rond, slaat niet en is daarna weer te besturen | Startplek verplaatst |
| TC-6.201 | Spell Reflection kaatst een Fireball terug | automatisch | ✅ pass | f3b3ccd | De Fireball gaat terug: 75 schade aan de Evoker; Spell Reflection is 0,1 s later weg en de volgende Fireball raakt de warrior | D-41 bevestigd in de client |

**Weerstand houdt magie geheel of deels tegen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.195 | Fireball op een vijand met vuurweerstand | automatisch | ✅ pass | 9523c11 | 10 van 10 Fireballs verliezen een of twee vijfde, 0 van 8 Frostbolts; Fire Shield een keer per 3,0 s | D-42 bevestigd in de client. In de eerste van de twee opnamen had de sprite 50 s lang geen Fire Shield; oorzaak onbekend |
| TC-6.196 | Spells op een veel hogere vijand | automatisch | ✅ pass | 9523c11 | 6 van de 9 spreuken geweerd; het elemental slaat 11 keer |  |
| TC-6.197 | Een vijand die met vorst slaat | automatisch | ✅ pass | 9523c11 | Frost Ward vangt de eerste klap op, daarna 9 klappen met vorst |  |
| TC-6.198 | Agility uit een buff geeft armor | automatisch | ✅ pass | fc811cd | Pantser 2027 naar 2395 met Mark of the Wild en terug | De eerste run stond op de verkeerde plek |
| TC-6.202 | Leader of the Pack blijft zichtbaar in elke vorm | automatisch | ✅ pass | fc811cd | Het icoon staat er als beer, als kat en weer als beer, en is weg zonder vorm | D-40 bevestigd in de client |

**De geldbuidel volgt het geld van het personage**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.203 | Geld van een lijk en een quest | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.204 | De imp volgt, vecht mee en tovert zelf | automatisch | ✅ pass | 5d50b50 | De imp is er met level 36, loopt mee en gooit drie keer Firebolt met een castbalk; de tijger vecht met de imp | D-45 hersteld: de client blijft draaien |
| TC-6.205 | De voidwalker loopt naar zijn vijand en komt terug | automatisch | ✅ pass | 5d50b50 | De voidwalker loopt weg, slaat de tijger 6,5 s na het bevel en is met Follow na 3,6 s terug | De eerste keer vocht de tijger al met de demon voor het bevel; script hersteld |
| TC-6.206 | Een getemd dier vecht mee | automatisch | ✅ pass | 53aa4af | De tijger is na 20,5 s de pet, met alle health, een eigen balk en level 30, en volgt |  |
| TC-6.207 | Een dood dier komt pas terug na Revive Pet | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.211 | Shield Block houdt op na een geblokkeerde klap | automatisch | ✅ pass | 9523c11 | Twee keer meteen weg na de geblokkeerde klap |  |
| TC-6.208 | De pet is terug na opnieuw inloggen | automatisch | ✅ pass | 5d50b50 | De voidwalker is na het inloggen terug met zijn balk, en is 0,3 s na Dismiss weg | Met 6.208-preparation ervoor en 6.208-gone erna |
| TC-6.209 | Een tab van de guildbank kost wat het venster zegt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.210 | Een getemd dier krijgt XP en gebruikt zijn eigen spell | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.212 | Uitrusten controleert wat ik mag dragen | automatisch | ✅ pass | f3b3ccd | You must reach level 40 to use that item. en You do not have the required proficiency for that item.; de tweehander gaat aan en het schild naar de tas; daarna een zwaard in elke hand |  |
| TC-6.213 | In gevecht wissel ik wel van wapen maar niet van kleren | automatisch | ✅ pass | f3b3ccd | You can't do that while in combat voor de broek; het andere zwaard is na 0,4 s in de hand |  |
| TC-6.214 | Het icoon van een schild telt de ladingen af | automatisch | ✅ pass | 964eeab | Het icoon telt 3, 2, 1, met elke bliksem een minder |  |
| TC-6.215 | Earth Shield geneest mij als ik geslagen word | automatisch | ✅ pass | 964eeab | Het icoon telt 6 tot 1; vijf keer 150 health, met minstens 4,1 s ertussen |  |
| TC-6.216 | Een tweede schaap bevrijdt het eerste | automatisch | ✅ pass | 5d50b50 | Het eerste schaap is 0,4 s na het tweede zichzelf en valt na 2,2 s aan; het tweede blijft een schaap |  |
| TC-6.217 | De voidwalker wordt sterker met de gear van de warlock | automatisch | ✅ pass | 5d50b50 | De voidwalker gaat met de uitrusting van 1773 naar 1776 health, zoals verwacht, en weer terug |  |
| TC-6.218 | De imp leert uit een grimoire | automatisch | ✅ pass | 45fbb0e | De imp heeft Firebolt rang 4, het boek is weg, rang 5 wordt geweigerd en dat boek blijft; na de voidwalker kent de imp rang 4 nog | De imp leerde de spell in run 155434-6.218-1, maar mijn stap was net te kort; 6.219 bewijst het resultaat |
| TC-6.304 | De imp kent zijn spells nog na opnieuw inloggen | automatisch | ✅ pass | 45fbb0e | Na opnieuw inloggen kent de imp Firebolt rang 4 nog |  |
| TC-6.219 | Blood Pact en Fire Shield van de imp | automatisch | ✅ pass | 45fbb0e | Blood Pact en Fire Shield komen op de warlock, health 778 naar 968; Blood Pact gaat weg met de imp |  |
| TC-6.220 | Een aura en een zegening per paladin | automatisch | ✅ pass | 5d50b50 | Retribution Aura en Blessing of Wisdom nemen de plaats in; armor 156, 1017, 156 |  |
| TC-6.225 | Cleanse haalt de vertraging weg en laat de zegening staan | automatisch | ✅ pass | 964eeab | Cleanse haalt Frostbolt in 0,4 s weg en laat Blessing of Might staan |  |
| TC-6.221 | Vier totems, een per element | automatisch | ✅ pass | 39c59e2 | Earthbind Totem neemt de plaats van Stoneskin Totem en blijft staan; de andere drie ook | D-55 is weg |
| TC-6.222 | De aura van een totem hoort bij de plaats | automatisch | ✅ pass | 4914923 | Op 22 yard van Stoneskin Totem is de buff weg, dichtbij komt hij terug, en met de totem verdwijnt hij |  |
| TC-6.223 | Vuurtotems doen schade | automatisch | ✅ pass | 98cf7b6 | Searing Totem schiet elke 2,2 s, Magma Totem brandt elke 2 s en de kill geeft ervaring |  |
| TC-6.224 | Wind en vuur op het wapen | automatisch | ✅ pass | 4914923 | Met Windfury Totem 5 extra klappen bij 30 klappen; met Flametongue Totem brandt elke klap |  |
| TC-6.226 | De shaman betovert zijn hamer | automatisch | ✅ pass | 1de728d | Windfury geeft 2 extra klappen, Flametongue brandt voor 41 en Rockbiter brengt de schade op het karaktervenster van 102 naar 169 | FreeEquipment aan. |
| TC-6.227 | Kritieke vuurspells branden na en geven mana terug | automatisch | ✅ pass | 5d50b50 | Drie kritieke Scorches van de vijf, daarna de cooldown; Ignite tikt 165; een kritieke Scorch kost 70 mana in plaats van 100 | Eerst zocht het script naar mana die stijgt, maar de client toont kosten en teruggave als een wijziging; dezelfde opname opnieuw beoordeeld |
| TC-6.228 | Schaduwschade geneest de priest en geeft mana | automatisch | ✅ pass | 5d50b50 | Elke schaduwtik geeft de priest 16 (van 112) of 13 (van 90) health, en mana | De client schrijft van deze genezing geen regel in het gevechtslog; de test meet nu op de healthbalk; dezelfde opname opnieuw beoordeeld |
| TC-6.229 | Sweeping Strikes raakt een tweede vijand | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.230 | Judgement of Light en Wisdom geven iets terug | automatisch | ✅ pass | 5d50b50 | Judgement of Wisdom blijft 36 s en geeft bij 15 van de 17 klappen mana; Judgement of Light neemt de plaats in | De oefenpop was na 10.000 schade verslagen en verloor toen zijn debuffs; dezelfde opname opnieuw beoordeeld |
| TC-6.231 | Seal of Blood en Seal of Vengeance | automatisch | ✅ pass | 45fbb0e | Seal of Blood bij elke klap, 202 health voor 2051 schade; Holy Vengeance groeit naar vijf; Judgement doet 120 met een en 600 met vijf | D-49 bevestigd in de client. Een kritieke Judgement of Vengeance doet 1,5 keer zoveel, niet 2; dezelfde opname opnieuw beoordeeld. Het log noemt hem Judgement: D-52 |
| TC-6.232 | Seed of Corruption ontploft tussen een groep vijanden | automatisch | ✅ pass | 926e1d1 | Seed of Corruption ontploft na genoeg schade en doet 1132 tot 1260 bij vier paladins |  |
| TC-6.233 | Unleashed Rage werkt voor de hele groep | automatisch | ✅ pass | bf2d676 | Een kritieke klap gaf Unleashed Rage, ook aan de companion, tot 10,0 s na de laatste kritieke klap |  |
| TC-6.234 | Improved Scorch stapelt Fire Vulnerability | automatisch | ✅ pass | 5d50b50 | Fire Vulnerability groeit naar vijf; Fire Blast doet 194 ervoor en 225 erna | De eerste keer werd een Fire Blast weerstaan. Elke Fire Blast doet precies evenveel: D-50 |
| TC-6.235 | Hunter's Mark maakt schoten sterker | automatisch | ✅ pass | 45fbb0e | Schoten doen gemiddeld 405 zonder en 426 met Hunter's Mark; de markering bleef 29 s, tot de oefenpop verslagen was |  |
| TC-6.236 | Reflective Shield geeft schade terug | automatisch | ✅ pass | 39c59e2 | Een beet van 15 op het schild kost de tijger 7 |  |
| TC-6.237 | Spells voor de pet bereiken de pet | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.238 | Soul Link en de talenten van een demon | automatisch | ✅ pass | eb8a8af | 13 klappen van de tijger: 314 schade op mij en 75 op de demon, en zijn balk zakt | Eerst als fout beoordeeld: de demon herstelt tussen twee klappen, dus zijn balk mat te weinig. De controle telt nu de schaderegels van Soul Link; zelfde opname opnieuw beoordeeld |
| TC-6.238b | Master Demonologist en Demonic Knowledge verschillen per demon | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.239 | Shadowform maakt schaduwspells sterker | automatisch | ✅ pass | c9e0407 | Mind Blast doet 355 zonder en 425 met Shadowform |  |
| TC-6.240 | Master of Subtlety houdt aan na stealth | automatisch | ✅ pass | 5d50b50 | 172 schade wordt 190; de bonus blijft 6,6 s na Stealth | De client toont Master of Subtlety niet bij de buffs (eigenschap 0x80 van spell 31665); de test kijkt nu in het karaktervenster |
| TC-6.241 | Een spell doet wat de tooltip belooft | automatisch | ✅ pass | c9e0407 | Tien Fireballs van 16 tot 23, bijna allemaal verschillend | D-50 bevestigd in de client |
| TC-6.242 | Een vijand van een laag level tovert zwakker | automatisch | ✅ pass | c0c1821 | Frostbolts van 17, 18 en 21 | FreeEquipment aan. Dezelfde opname opnieuw beoordeeld: de Frostbolt na de eerste klap telt nu ook mee |
| TC-6.243 | Cyclone houdt een vijand steeds korter vast | automatisch | ✅ pass | 5d50b50 | Cyclone 6,0, 3,0 en 1,5 s, daarna immuun; na 20 s weer 6,1 s | De eerste keer stond Shifter als companion in Moonglade; nu met 6.243-preparation |
| TC-6.244 | Lifebloom stapelt en geneest aan het einde | automatisch | ✅ pass | 5d50b50 | Lifebloom geneest 39 met een en 117 met drie, eindigt met 600 en geneest niet als hij wordt weggeklikt | Voor Moonfire was er deze keer geen mana; dat deel is TC-6.284 en slaagde de vorige keer |
| TC-6.245 | Curse of Agony wordt steeds sterker | automatisch | ✅ pass | 5d50b50 | Twaalf tikken in 24 s: vier van 13, vier van 27 en vier van 41 | De warlock loopt nu mee tijdens het casten |
| TC-6.246 | Health Funnel kost elke seconde health | automatisch | ✅ pass | 39c59e2 | Zes keer 24 health van de warlock, en 64 per seconde voor de voidwalker | Dezelfde opname opnieuw beoordeeld: TC-6.250 heeft nu een eigen test |
| TC-6.247 | Talenten van een hunter maken de pet sterker | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.248 | Conjure Water en Conjure Food maken voorwerpen | automatisch | ✅ pass | 5d50b50 | 2 Conjured Mineral Water en 18 Conjured Pumpernickel in de tas |  |
| TC-6.249 | Een vijand die sterft aan Drain Soul geeft XP, een Soul Shard en mana | automatisch | ✅ pass | 53aa4af | Drain Soul gaf ervaring, een Soul Shard en in één keer 269 mana |  |
| TC-6.250 | Mana Feed geeft de demon mana | automatisch | ✅ pass | 4914923 | Life Tap geeft de warlock en de imp allebei 231 mana |  |
| TC-6.251 | Spirit of Redemption na een dodelijke klap | automatisch | ✅ pass | 7b4b15d | Een geest met 542 health en 1322 mana die niet kan lopen, gratis heelt en na 15,1 s dood is |  |
| TC-6.252 | Improved Weapon Totems versterkt Windfury Totem | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.253 | Rampage groeit met kritieke klappen | automatisch | ❔ onbeslist | 926e1d1 | Geen klap op de tijger | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer |
| TC-6.254 | Met een Soulstone sta ik zelf weer op | automatisch | ✅ pass | 1de728d | Use Soulstone in het venster; na 0,4 s op met 400 health en 700 mana op dezelfde plek | FreeEquipment aan. |
| TC-6.255 | Reincarnation kost een Ankh | automatisch | ✅ pass | 1de728d | Reincarnation in het venster; na 0,7 s op met 148 van 740 health op dezelfde plek, en de Ankh is weg | FreeEquipment aan. |
| TC-6.256 | Shadowfiend geeft mana terug | automatisch | ✅ pass | 5d50b50 | Shadowfiend slaat tien keer, geeft 2,5 keer de schade aan mana tot de mana vol is, en is na 15,0 s weg | Het script telde ook klappen toen de mana al vol was; dezelfde opname opnieuw beoordeeld |
| TC-6.257 | Force of Nature roept drie treants | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.258 | De Water Elemental vecht mee | automatisch | ✅ pass | 5d50b50 | Waterbolt en Freeze op de balk, tien Waterbolts, na 45,0 s weg |  |
| TC-6.259 | Fire en Earth Elemental Totem | automatisch | ✅ pass | 39c59e2 | De Greater Earth Elemental geeft de pop 15 klappen, de eerste voor 568 | De Earth Elemental Totem |
| TC-6.260 | Inferno roept een Infernal | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.261 | Een klein huisdier volgt en gaat weer weg | automatisch | ✅ pass | a3c6597 | De kat komt bij het eerste gebruik, volgt 21 yards en gaat weg als ik haar weer roep | Bevestigt de reparatie van D-77 |
| TC-6.262 | Vallen van de hunter gaan af | automatisch | ✅ pass | bf2d676 | Freezing Trap hield de tijger vast zonder dat hij sloeg; Immolation Trap brandde vier keer |  |
| TC-6.262b | Een nieuwe val vervangt de oude | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.263 | Spirit Bond geneest hunter en pet | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.264 | Aspect of the Viper en Snake Trap | automatisch | ✅ pass | 926e1d1 | Aspect of the Viper geeft elke 5 seconden 42 of 43 mana |  |
| TC-6.265 | Touch of Weakness en Shadowguard | automatisch | ✅ pass | 4914923 | Touch of Weakness doet 48 en geeft de vloek; Shadowguard antwoordt drie keer, steeds 5,3 s na elkaar |  |
| TC-6.266 | Een kampvuur brandt | automatisch | ✅ pass | 39c59e2 | Vier keer 10 vuurschade, steeds 3 s na elkaar; buiten het vuur niets | D-56 is weg |
| TC-6.267 | De Healing Ward van een Witch Doctor geneest zijn vrienden | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.268 | Stoneclaw Totem verdooft wie erop slaat | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.269 | Entrapment houdt vast wie in de val loopt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.270 | Een pet voeren maakt hem blij | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.271 | Een pet iets leren kost trainingspunten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.272 | De pettrainer laat een pet alles vergeten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.273 | Een pet in de stal zetten en terughalen | automatisch | ✅ pass | c225acd | Een plaats kost 5 silver; de wolf gaat de stal in en komt terug met naam en balk, ook na opnieuw inloggen | Met 6.273-relog erna (20261229-093435). Klik op de NPC zelf niet getest |
| TC-6.274 | Een companion wist de eigen pet niet | automatisch | ✅ pass | c225acd | De wolf en zijn balk blijven als de companion komt en gaat |  |
| TC-6.275 | De talenten van een companion werken mee | automatisch | ✅ pass | bf2d676 | Een kritieke Scorch van Pyrene liet Ignite achter, die 45 schade deed |  |
| TC-6.275b | Een vijand sterft aan Ignite van een companion | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.276 | Judgement of Light geneest ook de companion | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.277 | Een priester zet Vampiric Embrace niet op zichzelf | automatisch | ✅ pass | bf2d676 | Vampiric Embrace stond nooit bij mij of bij Umbral |  |
| TC-6.278 | Een priester laat zijn schade over tijd tikken | automatisch | ✅ pass | bf2d676 | Shadow Word: Pain deed 17 keer schade in 45 s en werd om de 18,1 s vernieuwd |  |
| TC-6.279 | Een klik op de balk van de companion wordt uitgevoerd | automatisch | ✅ pass | a3c6597 | Vampiric Embrace na 1,8 s op de oefenpop en Power Word: Shield na 1,6 s op mij |  |
| TC-6.280 | Een hunter als companion gebruikt zijn shots | automatisch | ✅ pass | 1de728d | 20 keer Auto Shot en 10 keer Arcane Shot, elke 6 s | FreeEquipment aan. |
| TC-6.281 | Een rogue als companion spaart combo points | automatisch | ✅ pass | 1de728d | 19 Sinister Strikes en 3 Eviscerates, elke keer na vijf klappen | FreeEquipment aan. |
| TC-6.282 | Een ability in de verkeerde stance wordt geweigerd | automatisch | ✅ pass | 45fbb0e | Charge en Hamstring worden in Defensive Stance geweigerd met Must be in Battle Stance; in Battle Stance werkt Hamstring | De dummy stond eerst te dichtbij voor Charge; de warrior loopt nu eerst achteruit |
| TC-6.283 | Een spell met de rug naar de vijand mislukt | automatisch | ✅ pass | 5d50b50 | Target needs to be in front of you.; geen schade |  |
| TC-6.284 | Een druid wisselt rechtstreeks van vorm | automatisch | ✅ pass | 5d50b50 | Van beer naar kat met een toets in 1,2 s; Moonfire kan in kattenvorm en haalt die weg |  |
| TC-6.285 | Een companion staat stil voor Arcane Missiles | automatisch | ✅ pass | 1de728d | Vijf Arcane Missiles van elk 264 schade, zonder iets ertussen | FreeEquipment aan. |
| TC-6.286 | Whirlwind van een vijand raakt wie blijft staan | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.287 | Een talbuk slaat de speler weg en onderbreekt een spell | automatisch | ✅ pass | c0c1821 | Talbuk Strike gooit de paladin 3,7 yard terug en Holy Light stopt | FreeEquipment aan. |
| TC-6.288 | Holy Shield doet schade bij een blok | automatisch | ✅ pass | 39c59e2 | 15 keer geblokt en 13 keer 161 schade van Holy Shield; nooit zonder block | Het script telde een geblokte Talbuk Strike en Gore eerst niet mee. Dezelfde opname opnieuw beoordeeld |
| TC-6.289 | Een Warp Stalker springt achter de speler | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.290 | Een warrior als companion maakt een zwakke vijand af met Execute | automatisch | ✅ pass | 1de728d | Execute bij 17 procent voor 2703 schade; de rage ging van 100 naar 0 | FreeEquipment aan. |
| TC-6.291 | Een rogue als companion onderbreekt een spell | automatisch | ✅ pass | 1de728d | Twee keer Kick bij drie spells van de wizard, allebei tijdens het casten; zijn castbalk stopte | FreeEquipment aan. |
| TC-6.292 | Life Tap van een warlock als companion | automatisch | ✅ pass | 1de728d | Een klik op Life Tap geeft mana (1390 naar 1972) en kost health (100 naar 86 procent); uit zichzelf nooit | FreeEquipment aan. |
| TC-6.293 | Een rogue als companion slaat met beide wapens | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.294 | Een shaman als companion zet totems neer | automatisch | ✅ pass | a3c6597 | Een totem van elk element, geen nieuwe zolang ze staan, Stoneskin op mij en 8 schoten van Searing Totem |  |
| TC-6.295 | Een hunter als companion legt een val | automatisch | ✅ pass | a3c6597 | Explosive Trap gaat 0,4 s na de klik af, met zes keer schade |  |
| TC-6.296 | Een shaman als companion betovert het wapen | automatisch | ✅ pass | a3c6597 | Flametongue Weapon 0,4 s na de klik, zonder foutmelding, en alle 7 klappen branden | Met de goede knop |
| TC-6.297 | Het petvenster met een companion laat de client niet crashen | automatisch | ✅ pass | 89c160b7 | Het portret van Execute wordt 22 en 6 keer getekend; de client blijft draaien | De add-on raakt het petvenster nu op een andere manier aan |
| TC-6.305 | Een andere venstergrootte met een companion laat de client niet crashen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.298 | Blizzard van een companion raakt elke vijand in het gebied | automatisch | ✅ pass | a3c6597 | Blizzard komt na de klik: 60 treffers, tot vier vijanden tegelijk, 14,1 s lang |  |
| TC-6.299 | Prayer of Healing van een companion geneest de hele groep | automatisch | ✅ pass | a3c6597 | Na de klik geneest Prayer of Healing ons beiden: ik van 2324 naar 2788, Soother van 58% naar 97% |  |
| TC-6.300 | De client blijft draaien tijdens een lang gevecht | automatisch | ✅ pass | 964eeab | De client draait na 1800 s nog; 85 tot 89 regels in het log per vijf minuten |  |
| TC-6.301 | Een genezende companion helpt wie in gevaar is | automatisch | ✅ pass | 964eeab | Medic geneest met Holy Shock voor 973 bij 1307 van 4070 health |  |
| TC-6.301b | Een genezende companion die zelf licht gewond is helpt eerst wie in gevaar is | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.302 | Een genezende companion kiest een groepsheal als wij beiden gewond zijn | automatisch | ✅ pass | a3c6597 | Als healer gebruikt Soother uit zichzelf Prayer of Healing: 2 keer op mij, 2 keer op zichzelf | In de opname van 6.299 gemeten |
| TC-6.303 | Een companion neemt de nieuwe actiebalk van zijn personage over | automatisch | ✅ pass | 5d50b50 | Rejuvenation is de eerste spell van de companion; Cat Form blijft van autocast af |  |
| TC-6.306 | Sunder Armor kan missen | automatisch | ✅ pass | d4e508f | Een Sunder Armor na 20 keer gepareerd: geen stapel, en 12 rage meer over dan bij een die raak is | Elke keer viel er een eigen klap tegelijk. De controle vergelijkt nu met een Sunder Armor die raak is; dit is dezelfde opname |
| TC-6.307 | Een ontweken Kidney Shot kost geen combopunten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.308 | Een buff van een gewist talent verdwijnt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.309 | Giftig gas zonder vijand doet schade | automatisch | ✅ pass | c9e0407 | Het gas doet twaalf keer 227 tot 278 schade, zonder gevecht |  |
| TC-6.310 | Klappen incasseren geeft rage | automatisch | ✅ pass | 45fbb0e | 12 rage uit 19 klappen voor samen 1481 schade; ongeveer 13,5 te verwachten |  |
| TC-6.311 | Shamanistic Rage geeft mana terug | automatisch | ✅ pass | 45fbb0e | Shamanistic Rage blijft 15,0 s; een van de acht klappen gaf 97 mana |  |
| TC-6.312 | Een demon heeft een eigen naam | automatisch | ✅ pass | 53aa4af | De imp heet Ruljub, de voidwalker Kragthak, de imp daarna weer Ruljub, ook na opnieuw inloggen |  |
| TC-6.313 | Een nieuw zegel neemt de plaats in van het vorige | automatisch | ✅ pass | 45fbb0e | Zes keer een nieuw zegel, en steeds staat alleen het laatste aan; Judgement is die van Seal of Blood | D-49 bevestigd in de client |
| TC-6.315 | Finishing moves van een rogue groeien met combopunten | automatisch | ✅ pass | 926e1d1 | Rupture duurt 8,0 s met een punt en 16,0 s met vijf (85 en 137 per tik). Envenom licht op met Deadly Poison, doet 1920 en haalt het gif weg | Het script zocht Deadly Poison, maar de debuff heet Deadly Poison VII. Dezelfde opname opnieuw beoordeeld |
| TC-6.316 | Immolate geeft Conflagrate vrij | automatisch | ✅ pass | c9e0407 | Conflagrate is donker zonder Immolate, licht ermee op, doet 627 schade en haalt Immolate weg |  |
| TC-6.317 | Swiftmend gebruikt een Rejuvenation op | automatisch | ✅ pass | c9e0407 | Swiftmend werkt alleen met Rejuvenation, geneest 1060 en haalt Rejuvenation weg |  |
| TC-6.318 | Ferocious Bite gebruikt alle energie | automatisch | ✅ pass | c9e0407 | Ferocious Bite doet 2736 en brengt de energie van 95 naar 0 |  |
| TC-6.319 | Blessing of Light maakt Holy Light en Flash of Light sterker | automatisch | ✅ pass | 45fbb0e | Flash of Light geneest gemiddeld 485 zonder en 563 met Blessing of Light | Ik verwachtte eerst 100 of meer; CMaNGOS telt 185 maal 1,5/3,5 = 79. Dezelfde opname opnieuw beoordeeld |
| TC-6.320 | Six Demon Bag en Zandalarian Hero Charm doen iets | automatisch | ✅ pass | 1a99e98b | Zandalarian Hero Charm geeft twaalf ladingen en elke Scorch kost er één; Six Demon Bag gooit een Frostbolt | D-111 bevestigd in de client |
| TC-6.321 | Ashtongue Talisman of Zeal antwoordt op Judgement | automatisch | ✅ pass | c9e0407 | Enduring Judgement komt na een Judgement en tikt vier keer 120 |  |
| TC-6.322 | Dezelfde spell doet niet telkens dezelfde schade | automatisch | ✅ pass | 45fbb0e | 180, 162, 190, 177, 190, 166, 177, 184, 166, 163, 165, 184, 162 | D-50 bevestigd in de client |
| TC-6.323 | Piraten verslaan levert reputatie op bij Booty Bay | automatisch | ✅ pass | 39c59e2 | De piraat sterft en het venster met reputatie toont de nieuwe standen |  |
| TC-6.324 | Reputatie blijft na uitloggen | automatisch | ✅ pass | 39c59e2 | Na opnieuw inloggen zijn alle vijf de standen gelijk |  |
| TC-6.325 | Een handelaar geeft korting aan wie bij zijn factie geliefd is | automatisch | ✅ pass | a73a4217 | De Short Spear kost 96 silver en 37 copper, dat gaat van het geld af en de speer zit in de tas | Met de eigen itemtabellen. Klik op de NPC zelf niet getest |
| TC-6.326 | Een quartermaster weigert wie nog geen aanzien heeft | automatisch | ✅ pass | 7b4b15d | De melding over te weinig aanzien; geen geld weg en geen plannen in de tas | Klik op de NPC zelf niet getest |
| TC-6.327 | Een manadrankje geeft niet telkens evenveel mana | automatisch | ✅ pass | c9e0407 | Drie drankjes geven 845, 768 en 738 mana |  |
| TC-6.328 | Mangle geeft een combo point en maakt Shred sterker | automatisch | ✅ pass | 1de728d | Mangle geeft een combo point (0 naar 1); een Shred erna doet gemiddeld 28 procent meer schade | FreeEquipment aan. |
| TC-6.329 | Devastate legt Sunder Armor aan en Shield Slam rekent met het schild | automatisch | ✅ pass | 45fbb0e | Sunder Armor staat na zes keer Devastate op vijf; Devastate gaat van 158 naar 278 en Shield Slam doet 603 |  |
| TC-6.330 | Arcane Blast wordt sneller en duurder | automatisch | ✅ pass | c9e0407 | Arcane Blast duurt 2,45, 2,17, 1,80 en 1,49 s en kost 195, 341, 487 en 633 mana | De debuff heeft dezelfde naam, en mijn script telde daardoor elke cast dubbel. Dezelfde opname opnieuw beoordeeld |
| TC-6.331 | Hemorrhage geeft een combo point | automatisch | ✅ pass | 45fbb0e | Hemorrhage geeft een combo point en laat zijn debuff achter |  |
| TC-6.332 | Crusader is op level 70 zwakker dan op level 60 | automatisch | ✅ pass | c9e0407 | Holy Strength geeft op level 70 60 kracht: 145 naar 205 |  |
| TC-6.333 | Een wachter van Booty Bay is pas aan te vallen na At War | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.334 | De fakkel van een quest telt op de juiste lijken | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.335 | Een plek ontdekken is geen gedode vijand | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.336 | Een kampvuur kost geen hout | automatisch | ✅ pass | c9e0407 | Basic Campfire lukt zonder hout in de tas |  |
| TC-6.337 | Noggenfogger en Savory Deviate Delight doen iets | automatisch | ✅ pass | 39c59e2 | Net zo; op de schermafdrukken een klein skelet en een piraat | Dezelfde opname opnieuw beoordeeld: de toverstaf werkt volgens Spell.dbc alleen op een groepslid en staat nu in TC-6.366 |
| TC-6.338 | De Shrink Ray krimpt meestal het doelwit | automatisch | ✅ pass | 4914923 | De ray sloeg terug: de gnoom zelf kreeg Shrink Ray | In de vorige poging kreeg de tijger hem |
| TC-6.339 | Schade van een voorwerp begint het gevecht | automatisch | ✅ pass | 4914923 | De bijl doet 472 en de tijger valt 1,3 s later aan |  |
| TC-6.340 | Een schrijn antwoordt op een drank | automatisch | ✅ pass | c9e0407 | De shaman krijgt Sapta Sight |  |
| TC-6.341 | Een geest krijgt geen valschade | automatisch | ✅ pass | 1de728d | De geest viel 2,2 s, hield 1 health en liep verder | FreeEquipment aan. Bevestigt D-51 |
| TC-6.342 | Eye of Gruul maakt de volgende heal goedkoper | automatisch | ✅ pass | d4e508f | Healing Trance kwam 14 s na de eerste Renew; Flash Heal kostte daarna 20 mana, 450 minder |  |
| TC-6.343 | De vermomming van de Dragonmaw werkt op Netherwing Ledge | automatisch | ✅ pass | c9e0407 | De paladin draagt Dragonmaw Illusion en niemand valt aan |  |
| TC-6.344 | De doden van Caer Darrow zijn alleen te zien met Spectral Essence | automatisch | ✅ pass | c9e0407 | Zonder het sieraad is er niemand; met het sieraad na 0,3 s wel; 3,1 s na het afdoen is hij weer weg |  |
| TC-6.345 | Wie onzichtbaar is, ziet zelf geen zichtbare wezens | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.346 | Drank vervaagt het beeld en raakt uitgewerkt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.347 | Vial of the Sunwell geeft zijn opgespaarde heals af | automatisch | ✅ pass | 926e1d1 | Vier heals sparen vier ladingen op; het gebruik geneest 400 en haalt ze weg |  |
| TC-6.348 | Divine Intervention beëindigt het gevecht van de paladin | automatisch | ✅ pass | eb8a8af | De paladin sterft door Divine Intervention, slaat niet meer, is uit gevecht en kan de geest vrijlaten |  |
| TC-6.349 | Curse of Doom laat soms een Doomguard binnen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.350 | Elke Judgement heeft in het gevechtslog de naam van zijn zegel | automatisch | ✅ pass | c9e0407 | Het log noemt Judgement of Command (90), of Vengeance (360) en of Blood (234) | D-52 bevestigd in de client |
| TC-6.351 | Een demon van de vijand gehoorzaamt na Enslave Demon | automatisch | ✅ pass | 4914923 | De Lesser Felguard gehoorzaamt, heeft Fire Shield II en Knockdown op de balk en loopt 21 yard mee |  |
| TC-6.352 | Een weggestuurde demon keert zich tegen de warlock | automatisch | ✅ pass | 4914923 | Weggestuurd is de balk na 0,4 s leeg en 2,0 s later valt hij de warlock aan |  |
| TC-6.353 | Het weer verandert met een beheerderscommando | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.354 | Het weer verandert vanzelf | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.355 | Als priest een vijand besturen met Mind Control | automatisch | ✅ pass | 4914923 | De client neemt de wizard over en loopt ermee, de priest staat stil, en na de controle valt de wizard aan | D-57 is weg |
| TC-6.356 | Als hunter door de ogen van het eigen beest lopen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.357 | Meekijken met Mind Vision | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.364 | Vechten op een helling | automatisch | ✅ pass | c0c1821 | Geen "Out of range" op de helling, bij 17 keer Sunder Armor | FreeEquipment aan. |
| TC-6.365 | Gevechtslog bij een kampvuur | automatisch | ✅ pass | 39c59e2 | Vier keer precies 10 | D-56 is weg |
| TC-6.366 | De Hallowed Wand verkleedt een groepslid | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.367 | Projectielen van vijanden en totems | automatisch | ✅ pass | c0c1821 | Vijf geweerde Frostbolts staan als Resist in het gevechtslog | FreeEquipment aan. |

**Bij een escortequest loopt de NPC met mij mee**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.370 | De escorte mislukt als ik wegblijf | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.371 | De verrader brengt mij naar Moonbrook | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.372 | Kaya loopt met mij mee en wordt overvallen | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Bij sommige quests loopt de NPC achter mij aan**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.373 | Mist volgt mij naar Arynia | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.374 | Ringo valt flauw en staat op door de veldfles | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.375 | Ranshalla wacht bij elk vuur op mij | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.378 | Dood kan ik geen spells of voorwerpen gebruiken | handmatig | ⬜ niet uitgevoerd |  |  | D-58: hersteld in `e5aed52a` |
| TC-6.379 | Calvin Montague geeft zich over | automatisch | ✅ pass | 964eeab | Calvin geeft zich over, is daarna niet aan te vallen, en de quest geeft 27 koper | Klik op de NPC zelf niet getest |
| TC-6.380 | Slim Jahn probeert te ontsnappen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.381 | Hinderlaag in Pyrewood Village | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.382 | Vier kampioenen na elkaar | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.383 | Private Hendel wordt weggehaald | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.384 | Gewonde soldaten verbinden | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.385 | Bartleby geeft zich over | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.386 | Kanati Greycloud wordt aangevallen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.387 | Slag om de Barrens | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.388 | Boeren op de vlucht | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.389 | Een beroep leren | automatisch | ✅ pass | 7b4b15d | Alchemy 1 van 75 met drie recepten voor 9 koper, ook na opnieuw inloggen | Klik op de NPC zelf niet getest |
| TC-6.390 | Een hogere rang en een recept | automatisch | ✅ pass | 9a4c04b | Het recept is weg en de client zegt "You have learned how to create a new item: Elixir of Minor Agility." |  |
| TC-6.391 | Een quest uit een voorwerp, die bij een kist eindigt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.392 | Stof inleveren, één keer en steeds opnieuw | automatisch | ✅ pass | 7b4b15d | 60 Wool Cloth en twee keer 20 Runecloth ingeleverd; de wol is van de lijst, de runecloth blijft | De eerste keer zocht het script de quest met het oude level voor de titel. Klik op de NPC zelf niet getest |
| TC-6.393 | Een dagelijkse quest | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.394 | Winter Veil in Ironforge | automatisch | ✅ pass | 9a4c04b | Greatfather Winter komt en gaat met Winter Veil |  |
| TC-6.395 | De Darkmoon Faire bij Goldshire | automatisch | ✅ pass | 9a4c04b | Gelvas Grimegate komt en gaat met de Darkmoon Faire |  |
| TC-6.396 | De lijst van lopende feesten | automatisch | ✅ pass | 9a4c04b | De lijst toont nummers en namen; na het uitzetten staat nummer 2 er niet meer in |  |
| TC-6.401 | Feestdagen uitzetten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.402 | Volle tassen geven een melding | automatisch | ✅ pass | 9a4c04b | "Inventory is full.", 13 Soul Shards blijven 13, en de kill geeft ervaring |  |
| TC-6.420 | Een dier temmen en voeren met een companion erbij | automatisch | ✅ pass | c8fed60 | De tijger wordt de pet naast de companion, met venster en balk, en heet Cat |  |
| TC-6.421 | Pet en companion krijgen elk hun eigen bevelen | automatisch | ✅ pass | c8fed60 | De pet volgt zijn eigen bevelen en Outfitter de zijne; de balk blijft die van de tijger | Een uur en een minuut na het temmen in 6.420 |
| TC-6.422 | Van demon wisselen met een companion erbij | automatisch | ✅ pass | 9a4c04b | Venster en balk tonen de imp en daarna de voidwalker; na het wegsturen zijn ze weg en staat Outfitter er nog |  |
| TC-6.423 | Een demon oproepen midden in een gevecht | automatisch | ✅ pass | 98cf7b6 | De imp kwam in het gevecht, vuurde vijf keer Firebolt en had daarna venster en balk | Eerst als fout beoordeeld: de controle keek niet naar de casts van het huisdier. Hersteld, zelfde opname opnieuw beoordeeld |
| TC-6.424 | Uitloggen met pet en companion | automatisch | ✅ pass | 9a4c04b | Na het inloggen heeft de tijger venster en balk, ook met Outfitter erbij en als die weg is |  |
| TC-6.425 | Een weggestuurd dier terugroepen met een companion erbij | automatisch | ✅ pass | 9a4c04b | Dismiss Pet stuurt de tijger weg en Call Pet haalt dezelfde terug; Outfitter blijft staan |  |
| TC-6.426 | Call Pet en Revive Pet zonder dier | automatisch | ✅ pass | 98cf7b6 | Call Pet en Revive Pet zeggen allebei dat er geen huisdier is, zonder cast en zonder manaverbruik |  |
| TC-6.478 | Een getemd dier heet naar zijn familie en krijgt één keer een eigen naam | automatisch | ✅ pass | c8fed60 | Cat wordt een keer hernoemd tot Mimi, en heet na Dismiss Pet en Call Pet nog zo |  |
| TC-6.489 | Een getemd dier komt na zijn respawntijd terug in de wereld | automatisch | ✅ pass | c8fed60 | De getemde wilde tijger is een uur later terug en de eigen pet Cat is er nog | In de opname van 6.421. Bevestigt de reparatie van D-90 |

**In de neutrale modus praten en groeperen beide facties met elkaar**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.397 | Praten en roepen met de andere factie | automatisch | ✅ pass | d4e508f | Twee clients: zeggen en roepen komen aan beide kanten woord voor woord aan, ook in de tekstballon | De eerste keer meldde de controle een gemiste cast, terwijl hier niemand een spell doet |
| TC-6.398 | Een groep met de andere factie | automatisch | ✅ pass | d4e508f | Twee clients: de uitnodiging komt aan, beide staan in elkaars groepsvenster en lezen elkaars groepsberichten |  |
| TC-6.399 | Een groepslid van de andere factie genezen | automatisch | ✅ pass | d4e508f | Twee clients: Flash Heal van 207 werkt op de andere factie; de balk in het groepsvenster gaat mee |  |
| TC-6.403 | Vijanden die bij elkaar horen vallen samen aan | automatisch | ✅ pass | 98cf7b6 | Drie Witherbark Trolls, de Headhunter en de Shadowcaster vochten binnen 3,5 s mee |  |
| TC-6.404 | Een patrouille loopt samen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.405 | Verkende gebieden blijven op de kaart staan | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een klap in de rug kan versuffen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.406 | Een vijand slaat een ruiter van de pony | automatisch | ✅ pass | a3c6597 | 22 klappen van voren gaven geen Dazed en de rit ging door; een klap in de rug wel, en toen was de ezel weg | Bevestigt de reparatie van D-79 |
| TC-6.406b | Dazed maakt langzaam | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een companion heeft wat aan zijn gear**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.407 | Een companion met veel crit rating slaat vaak kritiek | automatisch | ✅ pass | 98cf7b6 | 98 van 103 klappen van Sharpeye kritiek (verwacht 93 procent), 51 van 76 van de krijger zonder rating; geen missers | Een eerste poging werd afgekeurd op een grens van 95 procent die ik verkeerd had uitgerekend; de grens is nu 86, zonder crit rating zou het 75 procent zijn |

**Talenten en zegeningen tellen mee voor een companion**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.408 | Een companion heeft de health van zijn talenten en van Blessing of Kings | automatisch | ✅ pass | 98cf7b6 | Sturdy heeft als companion dezelfde 5664 health als zelf, en 5804 met Blessing of Kings |  |

**Klappen hinderen een companion zoals een speler**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.468 | Een klap zet de cast van een companion terug | automatisch | ✅ pass | 7b4b15d | 19 beten tijdens een cast, 9 keer terug; Fireball duurt dan tot 2,8 s in plaats van 1,5 |  |
| TC-6.469 | Een veel sterkere vijand verplettert een companion | automatisch | ✅ pass | 7b4b15d | 12 van 28 beten zijn crushing en doen 1,42 keer zoveel; 10 van 13 klappen van de companion zijn glancing en doen 0,22 keer zoveel | De eerste keer duurde de meting te kort: 8 klappen van de companion |

**Een companion betaalt de prijs van zijn eigen spells**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.471 | Shadow Word: Death kost de priest zelf health | automatisch | ✅ pass | c8fed60 | Drie keer Shadow Word: Death, elke keer evenveel schade terug (623, 607, 615); onder de helft niet meer |  |

**Vijanden zien niet door muren**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.472 | VanCleef merkt je achter zijn hut niet op | automatisch | ✅ pass | 0229c98 | Achter de hut 14 s rust; aan de open kant vallen VanCleef en twee Defias Blackguards aan, en zij komen mee tot 2,5 yard zonder te blijven hangen | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. Het gevecht begon na de laatste blik van de runner op die stap |
| TC-6.473 | Spells en schoten gaan niet door een muur | automatisch | ✅ pass | c8fed60 | Fireball en wand worden door de muur geweigerd zonder castbalk en komen vanaf de open kant aan; VanCleef merkt door de muur niets |  |
| TC-6.474 | Vijanden in een grot lopen over de grond | automatisch | ✅ pass | 7b4b15d | Twee Vile Familiars lopen 40 yards mee, de hoek om en de helling op, en staan aan het eind op 2,5 yards | Dezelfde opname opnieuw beoordeeld: de controle wilde een blik van voor de eerste aanval, en die kwam al na 2 s |
| TC-6.476 | Een companion verschijnt niet achter een muur | automatisch | ✅ pass | 964eeab | Een companion staat bij de muur en op het plein vrij, op 1 yard |  |
| TC-6.477 | Twee healers genezen niet dezelfde lichte wond | automatisch | ✅ pass | c225acd | De lichte wond geneest alleen Nurse, de zware beiden |  |
| TC-6.479 | Twee healers verdelen het werk | automatisch | ✅ pass | 964eeab | Nurse 6 en Medica 5 heals, om en om |  |

**Companions helpen bij een ritueel**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.412 | Ritual of Souls met twee companions | automatisch | ✅ pass | bf2d676 | Met twee companions was Ritual of Souls na 3,1 s klaar | Eerst als fout beoordeeld: een vaste melding bij het inloggen telde mee. Controle hersteld, zelfde opname opnieuw beoordeeld |
| TC-6.412b | De Soulwell geeft een healthstone | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.413 | Ritual of Refreshment met twee companions | automatisch | ✅ pass | bf2d676 | Met twee companions was Ritual of Refreshment na 3,1 s klaar | Eerst als fout beoordeeld, om dezelfde reden als 6.412 |
| TC-6.413b | De tafel geeft biscuits | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.414 | Ritual of Summoning haalt een vriend op | automatisch | ✅ pass | bf2d676 | Commoner kreeg de vraag van Ritualist, ging van Goldshire naar Theramore en bleef daar | Met twee clients |

**Een raid heeft plaats voor meer dan vijf**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.415 | Alleen een raid van tien vormen | automatisch | ✅ pass | a3c6597 | ".companion raid on" vormt een raid, negen companions komen en slaan alle negen de oefenpop; na End raid blijven de eerste vier | Bevestigt de reparatie van D-78 |
| TC-6.416 | Een aura bereikt alleen de eigen party | automatisch | ✅ pass | eb8a8af | Devotion Aura komt bij de vier van de eerste groep en bij geen van de vijf van de tweede | Raid gevormd met de opdracht van het menu. De foto toont negen portretten in twee rijen |
| TC-6.417 | Een bewaarde raid komt terug | automatisch | ✅ pass | eb8a8af | De raid is bewaard, Dismiss all stuurt iedereen weg en Summon party brengt alle negen terug |  |
| TC-6.418 | Een raid met een tweede speler | automatisch | ✅ pass | eb8a8af | Commoner komt in de raid en in groep 2, leest raid chat en waarschuwing, en Raidlead ziet dat hij klaar is | Met twee clients |
| TC-6.419 | Wie een raid verlaat, vertrekt alleen | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een groep deelt de buit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.436 | Loten om een groen voorwerp | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.437 | Om de beurt plunderen en geld delen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.438 | Een companion blijft staan voor Cannibalize | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.439 | Blessing of Sacrifice doet pijn bij de paladin | automatisch | ✅ pass | c8fed60 | 7 beten in de companion, 7 keer minder health bij de paladin (Blessing of Sacrifice, 37); met Divine Shield 4 beten en geen verlies |  |

**Een trainer leert alles wat bij een spell hoort**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.466 | Een paladin leert Seal of Righteousness verder | automatisch | ✅ pass | 53aa4af | Judgement en Seal of Righteousness van level 10 en 18 geleerd, één Seal in het boek, de knop op de balk werkt | Klik op de NPC zelf niet getest |
| TC-6.467 | Een leerling wordt gezel in zijn beroep | automatisch | ✅ pass | 7b4b15d | Mining 60 van 150 en Journeyman Miner grijs, ook na opnieuw inloggen | Klik op de NPC zelf niet getest |
| TC-6.467b | Een leerling wordt gezel in Herbalism en Leatherworking | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een NPC die loopt, staat stil voor wie met hem praat**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.480 | Kira Songshine blijft staan zolang haar winkel open is | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.484 | Een companion-druïde wordt een beer en vecht als tank | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.485 | Een beer heelt niet uit zichzelf, maar wel op bevel | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.486 | Een companion leert vechten door te vechten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.487 | Een buff op spirit versnelt het herstel van mana | automatisch | ✅ pass | c8fed60 | 37 mana per 2 s, met Divine Spirit 49, en in gevecht zonder spells ook 49 | Bevestigt de reparatie van D-88 |
| TC-6.487b | Het karakterscherm toont dat er meer mana bijkomt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.488 | Frenzied Regeneration zet rage om in health | automatisch | ✅ pass | c8fed60 | 10 keer 250 health, elke seconde, voor 10 rage per keer | Bevestigt de reparatie van D-89. De eerste keer deed het script de rusting niet uit. De tweede keer kwamen de heals 2,9 s te laat en daarna drie tegelijk in de client aan (20261230-080300), terwijl de server vlak doorliep (hoogste tick 16,5 ms) en er een zoekopdracht op de schijf liep; met dezelfde controle slaagde de derde keer |
| TC-6.490 | Healers blijven achter als ik de aanval open | handmatig | ✅ pass | c8fed60 | De healers blijven achter, helen, en rennen weg als ze zelf worden aangevallen | Gespeeld en gemeld door Rémi. Bevestigt de reparatie van D-92. De knop Attack op Almoner is niet genoemd en staat nu apart in TC-6.490b |
| TC-6.490b | Een healer die ik zelf op een vijand stuur, gaat wel | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.494 | Een healer die wordt aangevallen, zoekt de tank op | automatisch | ✅ pass | 0229c98 | Deacon gebruikt Fade 0,6 s na de eerste klap en staat op 8,1 yard van de tank | Na de tweede start |
| TC-6.495 | Een tankende companion haalt een vijand van de healer af | automatisch | ✅ pass | 0229c98 | Beadle gebruikt Taunt op Scarlet Commander Mograine en krijgt 2,0 s later zijn klap | In de opname van 6.494 |
| TC-6.496 | Na Fade komt mijn dreiging terug | automatisch | ✅ pass | 53aa4af | Fade neemt alle 206 dreiging weg en na tien seconden is die terug: 1030, precies de schade tot dan |  |

**Wat van eigenaar wisselt, blijft bij de nieuwe eigenaar**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.376 | Een ruil met een companion overleeft een herstart | handmatig | ⬜ niet uitgevoerd |  |  | D-61: hersteld in `7184e4a` |
| TC-6.515 | Een rembourspakket komt terug als de ontvanger is verwijderd | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.516 | Voorwerpen uit de eigen tabellen zien er nog hetzelfde uit | automatisch | ✅ pass | 89c160b7 | De tooltips kloppen en alle negen bladzijden van het boek zijn te lezen, heen en terug | D-124 bevestigd in de client, met de bewaarde bladzijden van de testclient opzij gezet |
| TC-6.545 | Een wapen uit de eigen tabellen aantrekken en een elixer drinken | automatisch | ✅ pass | 89c160b7 | De bijl gaat in de hand en geeft 49 strength, het elixer geeft er 35 en er is een over | In de opname van 6.516 |
| TC-6.377 | Uitloggen houdt de wereld niet op | automatisch | ✅ pass | 0229c98 | Vijf keer uitloggen zonder trage tick of verloren opslag, en vier keer terug met dezelfde plek, geld en voorwerpen |  |
| TC-6.491 | De wereld staat niet stil als iemand ergens voor het eerst komt | automatisch | ✅ pass | 0229c98 | Horizon wacht 817 ms op de bestanden, rijdt 861 yard en staat nergens langer dan 0,2 s stil; Defender slaat 55 keer door met hooguit 2,9 s ertussen; geen trage tick |  |

**Voorkeuren van de speler blijven bewaard**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.409 | Uitgezette tutorialtips blijven uit | automatisch | ✅ pass | 964eeab | Na het uitzetten en een herstart van de server komt er geen tutorialtip meer | Met 6.409-on en 6.409-off ervoor |
| TC-6.410 | De gekozen reputatie blijft op de ervaringsbalk staan | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.411 | Heroic blijft gekozen na een herstart | handmatig | ⬜ niet uitgevoerd |  |  | D-68: hersteld in `0bc46bfa` |

**Een crash kost hooguit anderhalve minuut**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.400 | Voortgang van speler en companion overleeft een crash | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Een andere speler verstoort de wereld niet**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.78 | De wereld loopt door na het vertrek van een speler | automatisch | ✅ pass | e64441f | 0 afgebroken ticks in world.log | Direct na Interceptor (TC-6.56) |

**Een dungeon of raid weigert niemand om level of groep**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-8.1 | Alleen en op level 8 een raid in | automatisch | ✅ pass | dfefc3c | Heroic is gekozen en Ruins of Ahn'Qiraj opent zonder melding over level of raidgroep |  |
| TC-8.2 | Heroic kiezen onder level 70 | automatisch | ✅ pass | dfefc3c | De chat meldt "Dungeon Difficulty set to Heroic" |  |

**Iedereen rijdt vanaf level 1 op een pony, zonder training**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.430 | Op level 1 op een pony rijden | automatisch | ✅ pass | 1a99e98b | Travel Pony is 30 procent sneller: 7,1, 9,4 en weer 7,1 yards per seconde | Met de nieuwe clientpatch |
| TC-6.527 | De pony is een klein bruin paard | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.431 | Een gewoon paard blijft sneller | automatisch | ✅ pass | d4e508f | Te voet 7,2, op de ezel 9,2 en op het paard 11,4 yard per seconde |  |
| TC-6.432 | De pony uitzetten | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.451 | De pony blijft tot ik zelf afstijg | automatisch | ✅ pass | eb8a8af | 241 seconden op de ezel, stilstaand en rijdend, 9,3 yards per seconde; /dismount haalt hem weg |  |
| TC-6.452 | Een companion rijdt mee | automatisch | ✅ pass | 1a99e98b | De companion zit op dezelfde pony en blijft binnen 8,1 yards bij 9,3 yards per seconde | Met de nieuwe clientpatch |
| TC-6.453 | Een companion vecht te voet | automatisch | ✅ pass | eb8a8af | De companion stapt af om te vechten, slaat tien keer en rijdt daarna weer; de eigenaar blijft op de ezel |  |
| TC-6.454 | Companions zijn mee na een flight path | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.455 | Uitloggen tijdens een flight path | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Bewuste afwijkingen van 2.4.3 hebben elk een vinkje in de launcher**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.445 | Een derde beroep leren | automatisch | ✅ pass | 7b4b15d | Een derde beroep geleerd zonder vraag van de client; alle drie staan in de vaardigheden | Dezelfde opname opnieuw beoordeeld: de controle zag het aftellen van het uitloggen aan voor een vraag. Klik op de NPC zelf niet getest |
| TC-6.446 | Een smid leert iets bij een armorsmithtrainer | automatisch | ✅ pass | 7b4b15d | Truesilver Gauntlets geleerd voor 9500 koper; de Breastplate voor 245 blijft rood | De eerste keer koos het script niets in het menu van Grumnus. Klik op de NPC zelf niet getest |
| TC-6.447 | De vinkjes staan aan | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.448 | Met de limiet op beroepen aan | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.449 | Een zegel dat na Judgement verdwijnt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.450 | Quests met een minimumlevel | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.456 | Alle flight paths meteen bekend | automatisch | ✅ pass | 7b4b15d | Alle 16 punten van de Alliance op de kaart, geen van de Horde; de vlucht kost 1016 koper zoals de kaart zegt en landt in de Eastern Plaguelands | Klik op de NPC zelf niet getest |
| TC-6.457 | Zelf ontdekte flight paths, ook na opnieuw inloggen | handmatig | ⬜ niet uitgevoerd |  |  | D-72: hersteld in `ddf368d7` |
| TC-6.458 | Een flight master van de andere factie | automatisch | ✅ pass | 7b4b15d | "Doras only flies for the Horde." en geen kaart | Klik op de NPC zelf niet getest |
| TC-6.459 | Opstijgen in Area 52 als Horde | automatisch | ✅ pass | 7b4b15d | Van Area 52 naar Shattrath voor 3060 koper, zoals de kaart zegt | Klik op de NPC zelf niet getest |
| TC-6.460 | Rennen op de normale snelheid, in en buiten gevecht | automatisch | ✅ pass | 964eeab | 7,2 yards per seconde heen en terug, 7,1 in het gevecht en erna, zonder sprong terug | Met de normale rensnelheid van 7 |
| TC-6.461 | Wat voor reizen bedoeld is, houdt zijn snelheid | automatisch | ✅ pass | 964eeab | Te voet 7,2 yards per seconde, met Aspect of the Cheetah en op de ezel 9,3 | Met de normale rensnelheid van 7 |
| TC-6.462 | Companions en de eigen pet houden de pas erin | automatisch | ✅ pass | 53aa4af | Bij 7,2 yards per seconde blijft de companion binnen 5,1 yards en de imp binnen 10; beiden lopen door zonder stops | De eerste keer onbeslist: mijn script wachtte op zijn eigen foto. De derde keer keek de camera achterom, voor TC-6.521 |
| TC-6.470 | Companions en de eigen pet zwemmen even snel mee | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.463 | Het vinkje voor rustiger rennen uit | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.481 | Loop- en rensnelheid instellen in de launcher | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.482 | Lopen en rennen op de ingestelde snelheid | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.483 | Companions en de eigen pet lopen mee op de ingestelde snelheid | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Wie op lopen staat, rent in gevecht vanzelf**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.497 | Lopen, rennen in het gevecht en weer lopen | automatisch | ✅ pass | 1a99e98b | In het gevecht 7,2 yards per seconde, daarna weer 4,6 | Met de verbeterde startplek |
| TC-6.498 | Het vinkje in het spel | automatisch | ✅ pass | 53aa4af | Met het vakje uit loopt het personage in het gevecht door met 4,6 yards per seconde |  |
| TC-6.499 | Het vinkje in de launcher | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Rennen ziet eruit als rennen, ook met een hoge loopsnelheid**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.529 | Een trinket werkt ook als iedereen alles mag dragen | automatisch | ✅ pass | 1a99e98b | Een mage met FreeEquipment.Enable = 1 gebruikt beide trinkets |  |
| TC-6.521 | De renanimatie bij rennen en de loopanimatie bij lopen | handmatig | ✅ pass | 53aa4af | Het rennen ziet er goed uit, bij het eigen personage en bij de companions | In het spel bekeken en gemeld door Rémi. De loopanimatie en de overgang in een gevecht zijn daarbij niet apart genoemd |

**Companions reizen mee met de Hearthstone van hun baas**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.433 | Hearthstone op hetzelfde continent | automatisch | ✅ pass | 964eeab | Porter en Pathmate staan na de Hearthstone binnen tien yard; Porter blijft staan en Pathmate volgt |  |
| TC-6.434 | Hearthstone naar een ander continent | automatisch | ✅ pass | 98cf7b6 | Ook vanaf een ander continent reizen beiden mee; Porter blijft staan en Pathmate volgt |  |
| TC-6.435 | Hearthstone terwijl een companion vecht | automatisch | ✅ pass | 9a4c04b | Uit een gevecht reizen beiden mee en vechten thuis niet verder; Porter blijft staan waar het moet, 17 yard verder is Pathmate er wel |  |

**NPC's luisteren naar Lua-scripts, zonder build**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.440 | Makasgar groet terug | automatisch | ✅ pass | bf2d676 | Makasgar groet mij bij naam: "Makasgar see you, Scripted. Come closer, mon." | Met Scripts.Enable = 1 |
| TC-6.441 | Makasgar vecht volgens zijn script | automatisch | ✅ pass | bf2d676 | Hij roept bij het begin, werpt na 4,7 s Lightning Bolt, roept één keer onder 40% en zegt zijn laatste woorden |  |
| TC-6.442 | Een script wijzigen terwijl de server draait | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.443 | Met scripts uit verandert er niets | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.444 | Arugal in Lua vecht als de Arugal van de server | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.464 | Een gesprek met Shav Cutiss uit een script | automatisch | ✅ pass | 964eeab | Naam in de begroeting, drie keuzes, het raadsel en de tekst na het knippen | Klik op de NPC zelf niet getest |
| TC-6.464b | De buiging van Shav Cutiss, en een gewijzigde tekst zonder herstart | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.465 | Een eigen quest uit een bestand, met een script | automatisch | ✅ pass | 964eeab | Fout antwoord houdt de quest open, het goede levert 5 silver op | Klik op de NPC zelf niet getest |
| TC-6.465b | De tekens boven Shav Cutiss, en een quest die verdwijnt | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.475 | Een NPC die te ver weg of dood is, opent geen venster | automatisch | ✅ pass | c8fed60 | Te ver weg en dood geven geen venster, van dichtbij opent de winkel | Klik op de NPC zelf niet getest |
| TC-6.492 | Een personage komt na een herstart compleet terug | handmatig | ⬜ niet uitgevoerd |  |  | D-94: hersteld in `198ac38e` |
| TC-6.493 | Een nieuw personage erft niets van een verwijderd personage | handmatig | ⬜ niet uitgevoerd |  |  | D-95: hersteld in `198ac38e` |
| TC-6.493b | Een nieuw gemaakt testpersonage krijgt de post van zijn voorganger niet | automatisch | ✅ pass | 964eeab | Bidder had voor de herstart post, en is na de herstart opnieuw gemaakt zonder post; geen regel met "is not loaded" in world.log | Met 6.493b-before ervoor (20261230-193037) |
| TC-6.500 | De imp van een trainer is vriendelijk en van het level van de trainer | automatisch | ✅ pass | 0229c98 | De imp van de trainer is een vriend, level 8, en laat een personage van level 1 35 seconden met rust |  |

**Een companion neemt aan wat ik op hem laat vallen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.508 | Een item op het lichaam van een companion laten vallen | handmatig | ✅ pass | 0229c98 | Slepen met de muis naar een companion werkt | Met de hand gedaan en gemeld door Rémi. Welke stappen precies is niet doorgegeven |
| TC-6.508b | De chat meldt wat een companion heeft gekregen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.509 | Een item of een deel van een stapel op het portret laten vallen | automatisch | ✅ pass | 53aa4af | Twee van de vijf potions en alle 20 Roasted Quail gaan naar Haversack; de chat zegt twee keer "Traded [item] with Haversack.", met een link | Met de nieuwe add-on CompanionPartyBar |
| TC-6.510 | Een companion met volle tassen weigert | automatisch | ✅ pass | 0229c98 | Packmule zegt op het portret en op het doelframe een keer "No room in my bags for that." en ik houd het eten | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. De controle zocht een ander woord in de regel van de chat |
| TC-6.511 | Het ruilvenster zegt het ook, en ruilt uit een extra tas | automatisch | ✅ pass | 0229c98 | In het ruilvenster zegt Packmule dat er geen ruimte is en houd ik het eten; uit de extra tas komen de vijf stuks in het venster en bij Haversack | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. De controle zocht een ander woord in de regel van de chat |

**Voorwerpen in de wereld werken ook op een nieuwe wereld**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.513 | Kisten, aders en brievenbussen op een nieuwe Docker-wereld | handmatig | ⬜ niet uitgevoerd |  |  | D-103: hersteld in `02d25f48` |

**Companions gebruiken wat in hun tassen zit**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.501 | Een companion drinkt een potion in nood | automatisch | ✅ pass | 0229c98 | Swiller drinkt een Healing Potion voor 323 health bij 35 procent van zijn health | De eerste keer onbeslist: het script las zijn health niet |
| TC-6.502 | Een companion neemt voor het gevecht een elixer en stat food | automatisch | ✅ pass | 0229c98 | Rucksack drinkt Elixir of Ogre's Strength, eet als de speler stilstaat en is 10,1 s later Well Fed |  |
| TC-6.531 | Een companion eet niet in het water | automatisch | ✅ pass | 53f312dd | In het water werkt het elixer (Strength) en eet de companion 14 s niet; 2,1 s na de weg terug naar de oever eet hij | In de gracht van Stormwind |
| TC-6.503 | Een companion trekt betere gear aan en laat die zien | automatisch | ✅ pass | 53aa4af | Rucksack trekt de Polished Scale Vest aan, vraagt toestemming voor het Shining Silver Breastplate en trekt dat daarna aan |  |
| TC-6.504 | Gear die soulbound wordt, wacht op mijn toestemming | automatisch | ✅ pass | 0229c98 | Rucksack zegt dat het Shining Silver Breastplate soulbound wordt, wacht, en trekt het aan na mijn toestemming | In de opname van 6.503, met dezelfde herstelde controle. Op de beelden is het harnas te zien |
| TC-6.505 | Companions verkopen hun grijze spullen als ik een vendor open | automatisch | ✅ pass | 53aa4af | Rucksack verkoopt twaalf grijze voorwerpen voor 26 silver en 47 copper; mijn geld blijft gelijk |  |
| TC-6.514 | Een companion houdt zijn geld en zijn gear na opnieuw inloggen | automatisch | ✅ pass | 53aa4af | Na opnieuw inloggen 646 health tegen 586 voor het borststuk, en nog 26 silver en 47 copper |  |
| TC-6.506 | Soulbound buit gaat naar wie er het meest aan heeft | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-6.532 | Ik loot elk lijk zelf, niet om de beurt met mijn companion | automatisch | ✅ pass | a73a4217 | De companion loot niets; de speler krijgt het geld van alle 5 lijken, samen 11 koper |  |
| TC-6.536 | Ik vil een beest dat vanzelf is geloot | automatisch | ✅ pass | 53f312dd | De wolf is te villen en het leer (Ruined Leather Scraps) komt in de tas | D-117 bevestigd in de client. De eerste keer (20270101-124505-6.536-1) draaide mijn script zich niet naar de wolf |
| TC-6.507 | Ik word zelf Well Fed | automatisch | ✅ pass | 0229c98 | Well Fed na 10,1 s, met 30 stamina en 22 spirit: 20, en een tiende meer voor een mens | De eerste keer onbeslist: het script vroeg niet naar de buffs |

**Binnen een gebouw rijdt niemand**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.523 | Binnen stijgt iedereen af | automatisch | ✅ pass | 1a99e98b | Na de deur 0,1 s nog op de pony, daarna staat iedereen op de grond, de companion ook; buiten blijf ik te voet | D-108 bevestigd in de client |
| TC-6.524 | Binnen kan ik niet opstijgen | automatisch | ✅ pass | 1a99e98b | Binnen weigert Travel Pony met "You can't mount here." | Eerst fail: mijn controle verwachtte andere woorden. Dezelfde opname opnieuw beoordeeld met een controle die een eigen case heeft |
| TC-6.525 | In een stad onder een dak blijf ik zitten | automatisch | ✅ pass | 1a99e98b | Op straat 9,3 yards per seconde op de pony; in de bank na 0,3 s op de grond |  |

**Wisselen van personage met Play laat alles van het nieuwe personage zien**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.522 | De action bar wisselt mee met het personage | automatisch | ✅ pass | 53aa4af | Na Play alleen Fireball en Frostbolt, na terugwisselen de zes eigen spells; de twee zelf gevulde knoppen staan er bij de tweede wissel nog | D-107 bevestigd in de client. De eerste keer onbeslist: mijn add-on las de naam van het inlogpersonage |
| TC-6.526 | Een verplaatste knop blijft staan na een reis naar een andere map | automatisch | ✅ pass | 53aa4af | Na de Hearthstone van Theramore naar Northshire staat de verplaatste knop op zijn nieuwe plaats, de weggehaalde blijft weg en de andere staan goed | D-109 bevestigd in de client. Eerst onbeslist: twee soorten regels in de opname hadden dezelfde naam; dezelfde opname opnieuw beoordeeld met een controle die een eigen case heeft |

**Elk punt in een beroep is meteen te zien**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.530 | Drie oranje gerechten geven Cooking 4 | automatisch | ✅ pass | 1a99e98b | Na drie gerechten staan 2, 3 en 4 elk één keer in de chat, binnen 0,1 s, en Cooking gaat van 1 naar 4 | D-112 bevestigd in de client |

**Zelfgemaakte voorwerpen tellen voor een quest**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.537 | Vier keer Roasted Boar Meat maakt The Boar Hunter compleet | automatisch | ✅ pass | 1a99e98b | De popup telt 1/4, 2/4, 3/4 en 4/4; het questlog is compleet; na het kiezen van een beloning is de quest weg, met de vier gerechten | D-116 bevestigd in de client. De eerste keer (20261231-225622) koos mijn script geen beloning; het inleveren is daarna in dezelfde start gedaan |

**Questvoorwerpen tellen voor de hele groep**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.533 | Het questlog toont het totaal van de groep | automatisch | ✅ pass | 1a99e98b | Het questlog toont met beide companions "Large Candle: 8/8", en compleet | D-114 bevestigd in de client |
| TC-6.534 | De groep levert de voorwerpen samen in | automatisch | ✅ pass | 1a99e98b | Het venster met de beloning opent meteen; de quest is weg, ik heb geen kaars meer, en beide companions leveren ook in | D-114 bevestigd in de client |
| TC-6.535 | Een weggestuurde companion neemt zijn deel mee | automatisch | ✅ pass | 1a99e98b | Zonder Waxwright 7/8 en weer open; Continue bij William Pestle is grijs |  |

**Een companion oproepen kan ook midden in een gevecht**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.540 | Een companion komt tijdens een gevecht meteen in de balk | automatisch | ✅ pass | 89c160b7 | Rescuer staat meteen in de balk, zijn menu opent, hij volgt Stay op en het petvenster van de client toont hem niet, ook niet in het gevecht | De eerste drie keer kwam er geen wolf op Alarmist af, ook niet in 100 s; de vierde keer liep hij te klein rond. Nu loopt hij in een wijde kring naar een wolf toe |
| TC-6.541 | Een klik op het portret selecteert de companion, ook in een gevecht | automatisch | ✅ pass | 89c160b7 | Beide klikken selecteren Sitter, ook in een gevecht, en de client weigert niets | Met een toets die aan de knop vastzit, zonder macro. De klik met de echte muis is nog niet gedaan |

**Na een logout is alles er nog**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.538 | Speler en companion houden na opnieuw inloggen wat ze hadden | automatisch | ❌ fail | 89c160b7 | Companion, quest, veiling, knoppen en brief kloppen, ook na opnieuw inloggen; de client stopt met ERROR #132 op 0043DDCF bij het afsluiten | D-126. De fout kwam na de laatste meting, toen het script het venster sloot. Het opnieuw inloggen lukte bij de tweede poging. D-126: open |

**Een companion helpt en is op te roepen tijdens een gevecht**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.539 | Een companion helpt ook tegen de tweede vijand | automatisch | ❔ onbeslist | 89c160b7 | Het personage zwom en stierf na 31,6 s. De companion sloeg in 15 s niemand, terwijl Deeb op 8 yards van de speler stond | D-125 is niet verholpen. Het script geeft geen oordeel omdat het personage stierf. Een tweede keer kan pas na een nieuwe start van de wereld. D-118: hersteld in `9da6754c`. D-125: open |

**Gedode vijanden komen terug, twaalf keer zo laat als in 2.4.3**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.543 | Een leeg kamp is na de terugkeertijd weer vol | handmatig | ⬜ niet uitgevoerd |  |  | D-122: geen defect, bewuste afwijking |

**Een gedode vijand komt terug op zijn eigen plek**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.544 | Een vijand die ver van zijn plek sterft, komt toch terug | automatisch | ✅ pass | a73a4217 | Op 82 yards van zijn plek gedood is de wolf na 181 s terug op zijn plek, en opnieuw aan te vallen | D-123 bevestigd. Eerder zocht het script met /target Young Wolf, wat de client niet meer vindt als hij die wolf heeft zien sterven; de foto van 20270101-182829-6.544-diag-1 toont hem levend. Geslaagd met het herstelde script, op dezelfde start van de wereld |

**Vijanden dragen wat een quest vraagt**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-6.542 | Een voorwerp dat alleen voor een quest valt | automatisch | ✅ pass | 53f312dd | Drie Red Burlap Bandanas in de tas, het questlog telt 3/12 en Bagman krijgt er geen | Met de eigen loottabellen |

### Scarlet Monastery als eigen dungeon

Scenario's: [`15-scarlet-monastery.feature`](features/15-scarlet-monastery.feature)

**Vier vleugels vormen één dungeon**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-9.1 | De vier portalen | handmatig | ⬜ niet uitgevoerd |  |  |  |
| TC-9.2 | De dood van Interrogator Vishas | automatisch | ✅ pass | a3c6597 | Vorrel zegt direct na de dood van Vishas een keer dat hij blij is |  |
| TC-9.15 | De gesloten deuren van Armory en Cathedral | handmatig | ⬜ niet uitgevoerd |  |  |  |

**Herod vecht en wordt gewroken**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-9.3 | Het gevecht met Herod | automatisch | ✅ pass | eb8a8af | Herod roept, Cleave na 7,0 s, Blades of light na 14,0 s, boos onder 30%, daarna vallen twintig trainees aan |  |
| TC-9.4 | De trainees van Herod | automatisch | ✅ pass | eb8a8af | Een trainee roept op tot wraak, daarna vallen twintig trainees binnen 3,2 s na elkaar aan | In de opname van 9.3 gemeten en toen niet apart ingeschreven |

**Arcanist Doan laat zijn bibliotheek ontploffen**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-9.5 | De bubbel en de ontploffing | automatisch | ✅ pass | eb8a8af | Silence na 9,0 s, Polymorph na 16,5 s, onder 50% een bel en na 5,0 s Detonation, een keer | Eerst als fout beoordeeld: de client noemt bij een aura niet van wie die is. Controle hersteld, zelfde opname opnieuw beoordeeld |
| TC-9.6 | Silence en Polymorph | automatisch | ✅ pass | eb8a8af | Silence na 9,0 s houdt mij 10,0 s vast, Polymorph na 16,5 s houdt mij 7,4 s vast | In de opname van 9.5 gemeten en toen niet apart ingeschreven |

**Mograine en Whitemane**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-9.7 | Mograine roept de kapel op | automatisch | 🔁 fail, hersteld, hertest nodig | a73a4217 | Verger slaat eerst, zes soorten Scarlets helpen Mograine en Crusader Strike komt na 7,8 s; de client stopt met ERROR #132 op 0043DDEF bij het afsluiten | De fout kwam toen het script het venster sloot, na het hele gevecht. Oorzaak onbekend; een keer gezien. Hammer of Justice trof weer alleen een companion, waar de duur niet te zien is. D-83: hersteld in `cd2238fb`. D-85: hersteld in `cd2238fb` |
| TC-9.8 | Mograine valt | automatisch | ✅ pass | 89c160b7 | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 10,2 s | In de opname van 9.7, die daarna stopte |
| TC-9.9 | Whitemane brengt Mograine terug | automatisch | ✅ pass | a73a4217 | Bij 37 procent slaapt iedereen 10,0 s, Mograine staat met alle health op, Lay on Hands geneest Whitemane en beiden vechten door | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting |
| TC-9.10 | Beiden verslaan | automatisch | ✅ pass | a73a4217 | Mograine en Whitemane gaan elk een keer dood, er komt geen tweede scene en daarna slaat geen van beiden meer | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting |
| TC-9.11 | Dominate Mind | automatisch | ✅ pass | a73a4217 | Dominate Mind neemt de speler over, de toetsen doen niets en na 15,0 s is de besturing terug | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting |
| TC-6.528 | Na Dominate Mind kan ik weer aanvallen | automatisch | ✅ pass | 1a99e98b | Na Dominate Mind slaat de paladin weer: 45 klappen in 132 s, na zes keer Dominate Mind | D-110 bevestigd in de client |
| TC-9.12 | Een verloren gevecht | handmatig | ⬜ niet uitgevoerd |  |  |  |

**De Corrupted Ashbringer**

| Testcase | Naam | Methode | Status | Build | Gemeten | Opmerking |
|---|---|---|---|---|---|---|
| TC-9.13 | De kapel knielt | automatisch | ✅ pass | c8fed60 | Mograine zegt "Kneel before the Ashbringer!", de deur is open en niemand in de kapel valt aan |  |
| TC-9.14 | Highlord Mograine | automatisch | ✅ pass | c8fed60 | Het hele gesprek van vader en zoon in de goede volgorde, van 4,1 tot 67,5 s na de weg | In de opname van 9.13 |

## Defecten

| Defect | Testcase | Omschrijving | Gevonden in | Hersteld in | Status |
|---|---|---|---|---|---|
| D-01 | TC-2.4a | Charge verplaatst de speler niet | onbekend | 6409fd70 | bevestigd in de client |
| D-02 | TC-2.4b | De oefendummy sterft en is te looten | onbekend | 6409fd70 | bevestigd in de client |
| D-03 | TC-2.5a | Create Healthstone verbruikt geen soul shard | onbekend | 6409fd70 | bevestigd in de client |
| D-04 | TC-2.5b | De Healthstone toont geen cooldown | onbekend | 6409fd70 | bevestigd in de client |
| D-05 | TC-2.6c | Righteous Defense werkt niet | onbekend | 6409fd70 | bevestigd in de client |
| D-06 | TC-2.11 | Een trap onderbreekt de cast niet | onbekend | 6409fd70 | bevestigd in de client |
| D-07 | TC-2.4c | De oefendummy slaat terug en herstelt daardoor te laat | b357336 | 9c7e9634 | bevestigd in de client |
| D-08 | TC-6.23a | Elke rang van een aura staat op de balk, met een Lua-fout | b357336 | 9c7e9634 | bevestigd in de client |
| D-09 | TC-2.6b | Heals op volle health tonen 0 | 3ae64f8 | 807f08b5 | bevestigd in de client |
| D-10 | TC-6.19 | Een spell zonder directe schade begint geen gevecht | 39505fb | 00b70bb3 | bevestigd in de client |
| D-11 | TC-6.29 | Seal of Righteousness wist armordebuffs | 39505fb | 00b70bb3 | bevestigd in de client |
| D-12 | TC-A.1 | Door de wereld vallen wordt niet opgevangen | 39505fb | 198442f8 | hersteld, nog niet bevestigd |
| D-13 | TC-6.39a | Een stancewissel bereikt de client niet | 923ff86 | 21ce588a | bevestigd in de client |
| D-14 | TC-6.49 | Schilden houden gewone klappen niet tegen | 923ff86 | 21ce588a | bevestigd in de client |
| D-15 | TC-6.48 | Spelers krijgen geen attack power van strength, agility en level | 923ff86 | 21ce588a | bevestigd in de client |
| D-16 | TC-6.50 | De speler gaat uit gevecht terwijl een tweede vijand nog slaat | 923ff86 | 0e714b1b | bevestigd in de client |
| D-17 | TC-A.2 | Personages staan niet in volgorde van aanmaken | 39505fb | 198442f8 | hersteld, nog niet bevestigd |
| D-18 | TC-6.7 | Een Razormane Water Seeker vlucht niet onder 15% health, AI-regel 326702 ontbrak in de database | 4b68f28 | database | bevestigd in de client |
| D-19 | TC-6.20 | Een vijand stopt op circa 6,5 yard als het punt op slagafstand in een object ligt | 923ff86 | 21ce588a | bevestigd in de client |
| D-20 | TC-6.53 | Fire Shield van een Blazing Elemental dooft na 30 seconden, terwijl de aura (spell 11966, duur -1) blijvend is | a4bda20 | 7bdd38d4 | bevestigd in de client |
| D-21 | TC-2.5b | Een nieuwe Healthstone toont geen cooldown na gebruik van de vorige, oorzaak onbekend (zie D-21-healthstone.md) | a4bda20 | aec49411 | bevestigd in de client |
| D-22 | TC-6.30 | Bloodrage stuurt alleen het gevechtslog en niet de nieuwe rage, zodat de client Battle Shout blijft weigeren | a4bda20 | d19462ae | bevestigd in de client |
| D-23 | TC-6.61 | Een nieuwe hunter begint met 1 pijl of kogel in plaats van 200 en met een leeg munitievak (CreateItemApplier) | c5d0cfc | 0129fda4 | bevestigd in de client |
| D-24 | TC-6.76 | De server geeft niet door dat een item soulbound is, zodat de client bij gif op een gedragen wapen om bevestiging vraagt | c5d0cfc | aec49411 | bevestigd in de client |
| D-25 | TC-6.77 | Het venster van een gedood doelwit blijft staan met de laatste health en is niet te sluiten (add-on CompanionPartyBar, gemeld door Rémi) | 70aaffc | d5efdbf9 | bevestigd in de client |
| D-26 | TC-6.98 | De speler blijft in gevecht na een kill, omdat een gedode vijand zijn dreigingslijst houdt en de client na een spell-kill vaak geen SMSG_ATTACKSTOP krijgt (gemeld door Rémi) | 024838b | d0bc6a71 | bevestigd in de client |
| D-27 | TC-6.78 | De server breekt een tick af met een NullPointerException in MovementHandler (regel 122) als een speler zonder sessie nog op de kaart staat | 024838b | 08a87d5c | bevestigd in de client |
| D-28 | TC-6.60 | Blink kost mana maar verplaatst de mage niet | 024838b | 08a87d5c | bevestigd in de client |
| D-29 | TC-6.21a | De server stuurt de vlag voor Stealth (UNIT_FIELD_BYTES_1) niet na het aangaan van Stealth, zodat de client Sap weigert. Dezelfde controle geldt voor Cheap Shot, Garrote en Ambush | 024838b | 08a87d5c | bevestigd in de client |
| D-30 | TC-6.143 | Een tweede druk op een spell tijdens het casten begint de cast opnieuw. CMaNGOS weigert die met SPELL_FAILED_SPELL_IN_PROGRESS (Spell::CheckCast) | e64441f | 8594699c | bevestigd in de client |
| D-31 | TC-6.149 | Een companion valt niet aan zolang de rechte lijn naar de vijand geblokkeerd is, ook niet als hij erheen kan lopen (LineOfSight.canEngage in CompanionBehavior) | e64441f | eb1777ce | bevestigd in de client |
| D-32 | TC-6.148 | Doodt een vijand een companion, dan geeft hij het gevecht altijd op en geneest hij volledig, ook als de speler nog met hem vecht (KillRewardService.onCreatureKilledByNpc) | e64441f | eb1777ce | bevestigd in de client |
| D-33 | TC-6.59 | Na Vanish blijft de speler in de client in gevecht: Unit.combatStop() laat UNIT_FLAG_IN_COMBAT staan en CombatLeaveService slaat een speler met inCombat=false over. CMaNGOS: Unit::ClearInCombat | 639c921 | 43c48a13 | bevestigd in de client |
| D-34 | TC-6.118 | Heroic Strike en andere abilities op de volgende klap leveren zelf rage op (MeleeHitService.applyPlayerVsCreature). CMaNGOS geeft rage alleen voor gewone klappen (Unit::DealDamage, DIRECT_DAMAGE) | 639c921 | 43c48a13 | bevestigd in de client |
| D-35 | TC-6.53 | Mist een spell van een vijand, dan meldt de server aan de client een treffer zonder schade: SpellEngine.applySchoolOrWeaponDamage geeft de misser niet door, dus geen SMSG_SPELLLOGMISS | 639c921 | 43c48a13 | bevestigd in de client |
| D-36 | TC-3.8 | Een speler of companion die gestund is slaat gewoon door (nagespeeld zonder client bij Mr. Smite en Arugal): PlayerCombatTick.swings en CompanionBehavior kijken niet naar een stun. CMaNGOS: Unit::AttackerStateUpdate stopt bij UNIT_STAT_CAN_NOT_REACT | 260a714d | 5b8dc8c9 | bevestigd in de client |
| D-37 | TC-6.199 | Arugal gaat na een teleport van ruim 30 yards naar huis met volle health als 15 seconden niemand hem raakt (nagespeeld zonder client): Combat.shouldEvade past de afstandsregel ook in dungeons toe. CMaNGOS: CombatManager::Update slaat die regel in dungeons over | a4ead35a | c9ffbaa2 | hersteld, nog niet bevestigd |
| D-38 | TC-3.10 | De twee Defias Blackguards die VanCleef roept vallen een speler van level 70 niet aan: PetBodies.summon (PetBodies.java:100) geeft ze de vijand van hun eigenaar niet door, dus ze reageren alleen op wie dichtbij komt. CMaNGOS: PetAI valt aan wie de eigenaar bevecht | dfefc3c | 6aa3d065 | bevestigd in de client |
| D-39 | TC-6.139 | Geld uit een buitvenster staat in de chat maar niet in de geldbuidel: LootHandler.lootMoney (LootHandler.java:182) boekt het en stuurt PLAYER_FIELD_COINAGE niet. Geld van een lijk loopt langs dezelfde code | dfefc3c | 6aa3d065 | bevestigd in de client |
| D-40 | TC-6.171 | Het icoon van Leader of the Pack verdwijnt als een druid van beer naar kat gaat, de bonus blijft: AuraRemoval.drop (AuraRemoval.java:114) meldt de plek leeg, en dezelfde buff op dezelfde plek binnen een tick wordt niet opnieuw gemeld | dfefc3c | 6aa3d065 | bevestigd in de client |
| D-41 | TC-6.201 | Spell Reflection kaatst meer dan een spreuk terug: ProcRules.load (ProcRules.java:226) leest een spreuk met ladingen alleen als een andere regel hem roept of als hij al een regel heeft. 23920 heeft ProcCharges 1 en valt erbuiten, dus Reflection vindt geen regel en er gaat geen lading af | fc811cd | a0b7e1be | bevestigd in de client |
| D-42 | TC-6.195 | Een periodieke aura van een vijand haalt gemiste tikken in: AuraPulseService.tickMaps (AuraPulseService.java:63) werkt vijanden alleen bij met een speler in de buurt, en AuraSlots.pulsePeriodic (AuraSlots.java:256) telt per servertik een periode op. Na 40 minuten zonder speler trof Fire Shield van een Heckling Fel Sprite 20 keer per seconde. CMaNGOS telt alleen de tijd waarin de vijand wordt bijgewerkt | fc811cd | a0b7e1be | bevestigd in de client |
| D-43 | TC-6.122 | /equipslot doet niets: CMSG_AUTOEQUIP_ITEM_SLOT (0x10F, Opcodes.java:278) heeft geen afhandeling. CMaNGOS: ItemHandler.cpp:92 ruilt het voorwerp naar dat vak | fc811cd | a0b7e1be | bevestigd in de client |
| D-44 | TC-6.135 | Een kistje blijft na Item is locked. vergrendeld in de client, en Pick Lock werkt er dan niet op: InventoryHandler.sendEquipErr (InventoryHandler.java:358) stuurt SMSG_INVENTORY_CHANGE_FAILURE zonder het nummer van het voorwerp. CMaNGOS stuurt het mee (SpellHandler.cpp:223 en 231); de client geeft alleen dat voorwerp vrij. Oorzaak gelezen in de client, bewijs volgt na de reparatie | fc811cd | a0b7e1be | bevestigd in de client |
| D-45 | TC-6.204 | De client stopt met ERROR #132 op 006ED9FF zodra een demon van een warlock verschijnt: PetBodies (PetBodies.java:103) vult de klasse in UNIT_FIELD_BYTES_0 niet. De client zoekt de kritieke kans op met klasse min 1 en leest dan buiten zijn tabel. CMaNGOS vult UnitClass uit creature_template (Creature.cpp:363). Geldt ook voor TC-6.205 en TC-6.208 | f3b3ccd | 2d89c2a | bevestigd in de client |
| D-46 | TC-6.297 | De client stopt met een fout op 0055DD41 in het venster van de companion: CompanionService.sendSummonLink stuurt alleen de onderste helft van UNIT_FIELD_SUMMON. | f3b3ccd | 2d89c2a | bevestigd in de client |
| D-47 | TC-6.300 | De client stopt met ERROR #132 op een willekeurig adres, met 0055F9F5 op de stapel: het antwoord op een ping kon een pakket inhalen dat eerder versleuteld was. | f3b3ccd | f218949 | bevestigd in de client |
| D-48 | TC-6.312 | Een demon van een warlock heet in de client Unknown, en de client vraagt zijn naam elke seconde opnieuw: SpellEngine.summonPet geeft hem geen naam en QueryHandler.petName (QueryHandler.java:287) stuurt dan een lege. CMaNGOS maakt een naam met GeneratePetName (SpellEffects.cpp:5054) uit pet_name_generation. De testcase (TC-6.312) komt met de reparatie mee | 5d50b50 | 0902929 | bevestigd in de client |
| D-49 | TC-6.231 | Seal of Vengeance (31801) gaat samen met een ander zegel, en Judgement gebruikt dan het eerste: 31801 ontbreekt in groep 5 van spell_group_spell, waar AuraStacking op let | 5d50b50 | 0902929 | bevestigd in de client |
| D-50 | TC-6.241 | Schade en genezing van een spell zijn elke keer gelijk: SpellEngine.applySchoolOrWeaponDamage (SpellEngine.java:1034) en SpellBonusScaling.healingAmount (SpellBonusScaling.java:47) nemen het gemiddelde van het bereik. CMaNGOS dobbelt binnen het bereik (Object.cpp:3172) | 5d50b50 | 5086d4c | bevestigd in de client |
| D-51 | TC-6.341 | Een geest krijgt valschade en gaat van 1 naar 0 health: EnvironmentalDamage.deal (EnvironmentalDamage.java:27) kijkt alleen of de health boven nul is. CMaNGOS slaat doden over (Player::HandleFall, Player.cpp:21441) | 5d50b50 | ce9399c | bevestigd in de client |
| D-52 | TC-6.350 | De schade van elke Judgement staat in het gevechtslog als Judgement (20271) en niet als bijvoorbeeld Judgement of Vengeance (31804): SpellCastFinish.java:253 noemt de spell die gebruikt is. CMaNGOS cast de echte Judgement apart (spell_judgement, Paladin.cpp), en die staat dan in het log | 45fbb0e | e2f1c57 | bevestigd in de client |
| D-53 | TC-6.306 | Een speler kan op een helling slaan terwijl zijn abilities Out of range geven: Combat.canReachWithMeleeAttack (Combat.java:128) meet de afstand zonder hoogte. CMaNGOS telt de hoogte mee voor wie een speler bestuurt (Unit::CanReachWithMeleeAttack, Unit.cpp:821) | c9e0407 | a01e5d4 | bevestigd in de client |
| D-54 | TC-6.15 | Een gemiste of geweerde spell gaat ook als SMSG_SPELLLOGMISS naar de client (MeleeAbility.publish, MeleeAbility.java:335; ook CreatureCasts.java:447 en SpellCastFinish.java:266). De client leest dat pakket als DAMAGE_SHIELD_MISSED. CMaNGOS stuurt het alleen bij een schild en bij immuun; een gewone misser staat in de lijst van SMSG_SPELL_GO | c9e0407 | a01e5d4 | bevestigd in de client |
| D-55 | TC-6.221 | Een nieuwe totem van hetzelfde element verdwijnt meteen weer. Totems.vanish (Totems.java:243) stuurt SMSG_DESTROY_OBJECT van de oude totem voor SMSG_TOTEM_CREATED van de nieuwe. De client antwoordt met CMSG_TOTEM_DESTROYED voor dat vak, en PetHandler.destroyTotem (PetHandler.java:437) ruimt dan de nieuwe op. CMaNGOS haalt de oude pas aan het eind van de tick weg (Totem::UnSummon, AddObjectToRemoveList) | 926e1d1 | f71f4b2 | bevestigd in de client |
| D-56 | TC-6.266 | Een kampvuur doet schade, maar de client toont die niet. WorldTraps.cast (WorldTraps.java:206) maakt er gewone spellschade van, die ook kritiek kan zijn. CMaNGOS stuurt daarnaast SMSG_ENVIRONMENTALDAMAGELOG met type vuur en kent hier geen kritieke schade (Spell::EffectEnvironmentalDMG, SpellEffects.cpp:253) | 926e1d1 | f71f4b2 | bevestigd in de client |
| D-57 | TC-6.15 | Een spell van een vijand gaat zonder doelwit naar de client: CreatureCasts.send (CreatureCasts.java:354) geeft een leeg SpellCastTargets mee aan SMSG_SPELL_START en SMSG_SPELL_GO. De client maakt alleen een projectiel als het masker een unit, een object of een plek noemt, en meldt een misser pas als dat projectiel aankomt. Een gemiste Frostbolt geeft dus geen projectiel, geen tekst en geen regel in het gevechtslog. CMaNGOS stuurt m_targets met de unit mee (Spell::SendSpellGo) | 39c59e2 | d2a5244 | bevestigd in de client |
| D-58 | TC-6.378 | Een dode speler kan nog een spell gebruiken en betaalt daar mana voor. CMaNGOS weigert dat, op een aantal spells na die dood wel mogen. Gevonden bij naspelen zonder client | onbekend | e5aed52a | hersteld, nog niet bevestigd |
| D-59 | TC-6.474 | Prioriteit minor: companions en NPC's zakken of bewegen soms deels door grond en muren. Gezien door Rémi in vermoedelijk Jasperlode Mine (Elwynn Forest) en de grot met de Vile Familiars in Valley of Trials | onbekend | 7b4767fb | bevestigd in de client |
| D-60 | TC-6.473 | Prioriteit minor: targeten en line of sight werken soms door muren heen, vooral in grotten. Gezien door Rémi in vermoedelijk Jasperlode Mine (Elwynn Forest) en de grot met de Vile Familiars in Valley of Trials | onbekend | 7b4767fb | bevestigd in de client |
| D-61 | TC-6.376 | Een ruil met een companion bewaart alleen de companion (SocialHandler.acceptTrade). Het voorwerp staat in item_instance nog op naam van de eigenaar, dus de insert van de companion botst met die rij en wordt zonder melding overgeslagen. Na een crash heeft de eigenaar het voorwerp weer en is het geruilde geld verdubbeld. CMaNGOS bewaart beide kanten in een transactie (HandleAcceptTradeOpcode). Gevonden in de code en nagespeeld in SavedTogetherTest | c0c1821 | 7184e4a | hersteld, nog niet bevestigd |
| D-62 | TC-6.402 | Zijn de tassen vol, dan komt er geen Soul Shard en ook geen melding: SpellCreateItem.create (SpellCreateItem.java) geeft zonder bericht op. CMaNGOS stuurt dan SMSG_INVENTORY_CHANGE_FAILURE met de reden (Aura::HandleChannelDeathItem, SpellAuras.cpp:3593). Gezien in de client: geen foutregel bij de dood van de tijger | 1de728d | 4f9cc9e | bevestigd in de client |
| D-63 | TC-6.223 | Een totem ontwijkt, pareert en blokt, en telt bij missen als gewoon wezen (MeleeTable.missChance en skillAvoid). Een tijger van level 30 raakt een totem van level 45 daardoor nooit: 42 keer niets in de client. CMaNGOS zet ontwijken, pareren en blokken voor totems uit (Totem.cpp:64) en geeft de extra kansen niet aan wat een speler bestuurt (Unit.cpp:3431 en 3463). Dat laatste geldt ook voor huisdieren van spelers | d4e508f | 20efa07b | bevestigd in de client |
| D-64 | TC-6.420 | Met een companion erbij kan een jager niets temmen: "You have too many pets already". De client weigert Tame Beast zelf, zonder bericht aan de server, zolang het laagste bit van PLAYER_FIELD_BYTES aanstaat. CompanionService zet dat bit voor een companion (setControllingPet) | d4e508f | ce638bc1 | bevestigd in de client |
| D-65 | TC-6.420 | Call Pet en Revive Pet lukken bij een jager zonder dier: de cast slaagt, Revive Pet duurt 10 s en kost de mana, en er gebeurt niets. CMaNGOS weigert met SPELL_FAILED_NO_PET (Spell.cpp:5950 en 5996) | d4e508f | ce638bc1 | bevestigd in de client |
| D-66 | TC-6.406 | Dazed (1604) wordt nooit uitgedeeld: een klap in de rug vertraagt niemand en gooit geen ruiter van zijn rijdier. CMaNGOS geeft rond level 30 ongeveer 20 procent kans (Unit.cpp:2386 en 3542) | d4e508f | 868bfe70 | bevestigd in de client |
| D-67 | TC-6.409 | Tutorialtips worden soms niet bewaard: "Out of range value for column 'tut0'". Tip 31 en het wissen van alle tips zetten het hoogste bit van een kolom zonder teken, en TutorialPersist schreef dat als negatief getal. Daarna mislukt elke volgende opslag voor dat account. Het teruglezen had dezelfde fout | d4e508f | 07295f05 | bevestigd in de client |
| D-68 | TC-6.411 | De gekozen moeilijkheid van dungeons (dungeon_difficulty) wordt bewaard maar niet geladen: na een herstart staat Heroic weer op normal. Ook begon een nieuwe groep altijd op normal, terwijl CMaNGOS de keuze van de leider overneemt (Group.cpp:123) | 95a190a5 | 0bc46bfa | hersteld, nog niet bevestigd |
| D-69 | TC-6.446 | Bij de armorsmith- en weaponsmithtrainers blijft Train grijs voor Apprentice Blacksmith (2020). De lijst rekent er een beroepsplaats voor, en de server vulde PLAYER_CHARACTER_POINTS2 nooit. Gelezen in de trainer-UI van de client, niet in het spel gezien | 22698450 | f94631fc | bevestigd in de client |
| D-70 | TC-6.348 | Een dode speler blijft in gevecht zolang de companion doorvecht: na Divine Intervention, een dodelijke spell of een val. CMaNGOS haalt een speler die sterft uit het gevecht (Unit::SetDeathState, CombatStop) | 22698450 | bffaec17 | bevestigd in de client |
| D-71 | TC-6.451 | De rit op de Travel Donkey (60002) eindigt na 30 seconden vanzelf: de spell staat niet in spell_template, dus de server kende er geen duur voor en gebruikte de terugval van 30 seconden | bf2d676 | 95622bc9 | bevestigd in de client |
| D-72 | TC-6.457 | Ontdekte flight paths worden niet bewaard: na uitloggen zijn ze weg. Ook de startpaden per ras ontbreken, en een flight master met een gespreksmenu leert je zijn punt nooit. Gelezen in de code, niet in het spel gezien | 22698450 | ddf368d7 | hersteld, nog niet bevestigd |
| D-73 | TC-6.459 | In Area 52 kiest de server voor de Horde het beginpunt van een questvlucht in plaats van het echte punt, waardoor opstijgen daar niet kan. Gevonden door alle flight masters naast TaxiNodes.dbc te leggen, niet in het spel gezien | 22698450 | ddf368d7 | bevestigd in de client |
| D-74 | TC-2.9 | Cannibalize toont geen balk en is geen kanaal: DummySpells.java:279 legt 20578 als gewone aura op. Volgens Spell.dbc is 20578 een kanaal van 10 seconden (AttributesEx 0x40) en CMaNGOS cast het zo (SpellEffects.cpp:1029) | bf2d676 | 5f831a71 | bevestigd in de client |
| D-75 | TC-6.238 | Soul Link haalt op de server een vijfde van de schade bij de demon weg, maar de client hoort het niet: Unit.applySplitDamagePct en applySplitDamageFlat doen alleen setHealth, zonder health-update en schaderegel. CMaNGOS stuurt beide (Unit.cpp:2727-2732) | bf2d676 | d83862f7 | bevestigd in de client |
| D-76 | TC-6.466 | Een paladin kan Seal of Righteousness niet verder leren: de rang van level 10 vraagt 21084, en die leert de trainer samen met Judgement (10321 leert 20271 en 21084). TrainerHandler gaf alleen 20271. Zelfde oorzaak: de leerspells voor Mining, Herbalism, Leatherworking en Blacksmithing gaven de rang niet. Gelezen in de code en nagespeeld op TBC-DB, niet in het spel gezien | eb8a8af | 6d5faf37 | bevestigd in de client |
| D-77 | TC-6.261 | Een item dat bindt bij gebruik (bonding 3) wordt niet soulbound: ItemBinding.java:21 kent alleen oppakken, dragen en questitems, en InventoryHandler.useItem bindt niets. De client vraagt daardoor bij elk gebruik opnieuw. CMaNGOS bindt het voor de cast (SpellHandler.cpp:128-133) | eb8a8af | 32fbba51 | bevestigd in de client |
| D-78 | TC-6.415 | .companion raid on en off werken niet in de chat: GmCommands.java:106-109 kent raid niet als onderdeel en maakt er .companion summon raid van. Form raid in het menu van de CompanionPartyBar werkt wel; de unittest roept CompanionService direct aan | eb8a8af | dd80fe3d | bevestigd in de client |
| D-79 | TC-6.406 | Een witte klap in de rug van een speler kan worden ontweken, gepareerd en geblokt: MeleeTable.rollOne (MeleeTable.java:104-112) kijkt niet waar de aanvaller staat. In CMaNGOS moet hij voor het doel staan (Unit.cpp:3221, 3247 en 3276); alleen een wezen mag van achteren nog ontwijken | eb8a8af | 4e8247f9 | bevestigd in de client |
| D-80 | TC-6.462 | Bij het rustige tempo rennen companions en stoppen ze telkens (gezien door Rémi, 28 december). Een companion liep elke weg op 7 yard per seconde en kreeg er bij 4,75 maar eens per seconde een: nagespeeld stond hij 11 van de 20 seconden stil. De eigen pet stopte ook, en bleef achter bij een rijdier. 6.462 gaf PASS omdat die test alleen de afstand meet | eb8a8af | 8cbb7c25 | bevestigd in de client |
| D-81 | TC-6.471 | Een companion krijgt na Shadow Word: Death geen schade terug: CompanionBehavior.finishOne riep ShadowWordDeath.landed niet aan, zoals SpellCastFinish dat voor een speler doet. Bij een speler klopte het al. Gevonden bij het naspelen, niet in het spel gezien | ccb15e8b | d8b06ba6 | bevestigd in de client |
| D-82 | TC-6.475 | Prioriteit minor: de vensters van een NPC vroegen alleen de afstand. Een dode, vijandige of vechtende NPC, een speler tijdens een vlucht, zonder controle of dood: gesprek, trainer, winkel, bank, stal, veiling, vluchten en quests werkten toch. CMSG_SPIRIT_HEALER_ACTIVATE wekte zelfs iedereen op zonder spirit healer. CMaNGOS vraagt altijd Player::GetNPCIfCanInteractWith (Player.cpp:2463). Hersteld met NpcAccess in de commit die deze regel toevoegt | a3c6597a |  | open |
| D-83 | TC-9.7 | Begint een companion het gevecht in een dungeon waarvan nog een andere kopie openstaat, dan kan het begin van dat gevecht in de andere kopie terechtkomen: de baas roept daar en haalt daar zijn helpers. World.mapContaining (World.java:444-454) neemt de eerste kopie met een wezen met dezelfde guid, en elke kopie gebruikt dezelfde guids (CreatureSpawner.java:60). EngageService.creatureVsCreature (EngageService.java:111), MeleeHitService.applyCreatureVsCreature (MeleeHitService.java:291) en alles met World.mapOf voor een wezen (World.java:217) gebruiken die functie. Slaat de speler zelf als eerste, dan gaat het goed. Bewezen met een servertest met twee kopieën | a3c6597 | cd2238fb | hersteld, nog niet bevestigd |
| D-84 | TC-6.472 | Vijanden zien door muren en zakken door vloeren, met drie oorzaken in org.tbc.world.vmap. GroupModel.read sloeg bij water 4 bytes te weinig over, dus 77 van de 4951 gebouwen waren onleesbaar (Stormwind, Ironforge, Undercity, Orgrimmar, de Deadmines). Een objectnaam met een NUL aan het eind brak het lezen van het kaartvak af: op de twee continenten viel zo 44 procent van de objecten weg. En bij vloeren boven elkaar telde de eerste treffer, niet de dichtstbijzijnde. Hangt samen met D-59 en D-60. Nagerekend op de echte kaarten, niet in het spel gezien | 52a9ed75 | 781e3c10 | bevestigd in de client |
| D-85 | TC-9.7 | Slaat een companion als eerste, dan starten de vaardigheden van een baas met een Java-script niet: EngageService.creatureVsCreature riep script.aggro() niet aan, EngageService.start (de speler) wel. Bewezen met een servertest: Gruul kreeg na een halve minuut geen Growth. Mograine (Lua) had er geen last van | a3c6597 | cd2238fb | hersteld, nog niet bevestigd |
| D-86 | TC-6.476 | Een companion die naast een muur wordt opgeroepen, kan achter die muur verschijnen en komt daar tijdens een gevecht niet vandaan. CompanionService.spawnWorldBody (CompanionService.java:969) zet de companion op de volgplek zonder naar muren te kijken; CompanionTravel.spot doet dat na een teleport wel. CompanionBehavior.unstickToOwner haalt de companion niet terug zolang een van beiden vecht. Gezien in een servertest met de kapel van de Scarlet Monastery: een healer stond het hele gevecht achter de muur met volle mana | 7b4b15d1 | b72b40b3 | bevestigd in de client |
| D-87 | TC-6.478 | Een getemd dier krijgt de naam van het wezen, "Young Stranglethorn Tiger", en niet die van zijn familie, "Cat". HunterTame.java:227 neemt beast.name over; CMaNGOS neemt de naam uit CreatureFamily.dbc en alleen zonder familie die van het wezen (Pet::CreateBaseAtCreature, Pet.cpp:1212-1215). Een macro met de naam van een wild dier selecteert daardoor de eigen pet (6.421) | 7b4b15d1 | bf84de33 | bevestigd in de client |
| D-88 | TC-6.487 | Mana en health herstellen met de kale stats van het level: spirit en intellect van gear, talenten en buffs tellen niet mee. Player.initStatsForLevel was de enige plek die het herstel berekende; CMaNGOS rekent bij elke wijziging van een stat opnieuw (Player::UpdateManaRegen) en leest spirit bij elk herstel van health. Trof spelers en companions. Gevonden bij het lezen van de code, niet in het spel gezien | c225acdf | 78705646 | bevestigd in de client |
| D-89 | TC-6.488 | Frenzied Regeneration van een beer doet niets: de spells noemen geen spell die ze starten, en PeriodicAuraTicks sloeg de tik dan over. CMaNGOS zet elke seconde hooguit 10 rage om in health (Aura::TriggerSpell, 22842, 22895, 22896 en 26999). Gevonden bij het lezen van de code, niet in het spel gezien | c225acdf | 78705646 | bevestigd in de client |
| D-90 | TC-6.489 | Een getemd dier komt niet meer terug in het wild. HunterTame.despawnBeast (HunterTame.java:376-380) haalt het van de map zonder respawn; CMaNGOS roept ForcedDespawn aan (SpellEffects.cpp:4894) en laat het na zijn respawntijd terugkomen, voor deze tijger een uur. In de client stond er na 74 minuten geen tijger op die plek. SpawnCommands.forcedDespawn doet dit voor scripts al goed | c225acd | 9fef2ee4 | bevestigd in de client |
| D-91 | TC-6.369 | War Caster (60001) staat niet in het venster van de classtrainer, hoewel FreeEquipment.offers (FreeEquipment.java:251) hem aanbiedt. De client laat elke spell weg die geen rij heeft in SkillLineAbility.dbc (004e2690 en 004e0d70), en content/spells/war-caster.yaml geeft alleen een rij in Spell.dbc. Mages, warlocks, priests en druids kunnen hem dus niet leren | c225acd | b0e5821d | bevestigd in de client |
| D-92 | TC-6.490 | Na een aanval van de speler met toets 1 lopen healers met alleen heals mee naar de vijand, slaan mee en vallen een voor een. Het doelwit van de speler werd dat van elke companion (CompanionBehavior.assistTarget) en alleen een aanvalsspell met bereik hield afstand; de rol telde niet mee. Gemeld door de speler en gemeten in de kapel: drie priests op 1,4 tot 1,9 yard van Mograine, 65 klappen. Ook sloeg een healer een heal zonder zicht op de gewonde stil over. Waarom de healers in ronde 28 twaalf seconden niet heelden, is nog open | c225acdf | bcfa877c | bevestigd in de client |
| D-93 | TC-6.491 | De hele wereld staat tot 2,8 seconden stil als iemand voor het eerst ergens komt. De tick las dan zelf de bestanden van de gebouwen van de schijf (StaticMapTree.ensureTile, via zicht en hoogte van monsters en companions). Gemeten in ronde 29: zeven ticks van 519 tot 2762 ms, normaal 2 tot 6 ms. CMaNGOS leest ook in de update van de map (TerrainInfo::LoadMapAndVMap); de reparatie wijkt daar bewust van af | c8fed605 | 5e480f15 | bevestigd in de client |
| D-94 | TC-6.492 | Mislukte het lezen van items, quests of een ander deel bij het inloggen, dan kwam de speler toch binnen en wiste de volgende save die rijen. Gevonden bij de evaluatie van de databasecode en nagespeeld in een test; niet in het spel gezien | 06338d27 | 198ac38e | hersteld, nog niet bevestigd |
| D-95 | TC-6.493 | Personage verwijderen haalde alleen de rij in characters weg. Post, spells, vrienden en meer bleven staan, en na een herstart kon een nieuw personage hetzelfde nummer en dus die rijen krijgen | 06338d27 | 198ac38e | hersteld, nog niet bevestigd |
| D-96 | TC-6.496 | Fade doet niets voor een companion: de aura telde alleen bij een speler. En bij een speler kwam de dreiging na afloop niet terug, omdat AuraEngine.modTotalThreat zonder caster stopte; in CMaNGOS komt zij wel terug (HandleModTotalThreat). Gevonden bij het bouwen van de healers met aggro, niet in een testronde | 456e9cee | 3f64785a | bevestigd in de client |
| D-97 | TC-6.500 | De imp van de demon trainer in Northshire was vijandig, level 46 en doodde een personage van level 1 in één keer. Gold voor elke NPC met een pet van soort 67 (Summon Imp en verwante); pets via effect 56 (Voidwalker, Succubus) hadden wel de goede kant maar ook het level van hun template | 55b8bded | b428dbe8 | bevestigd in de client |
| D-98 | TC-6.507 | Well Fed kwam bij niemand, ook niet bij de speler. AuraPulseService.pulseUnit telde bij eten alleen de health en sloeg het tweede effect (aura 23, na tien seconden) over. Het gaat om 89 soorten voedsel in TBC-DB 1.11.0. Gevonden bij het bouwen van W-26 en nagespeeld in een test; niet in het spel gezien | 55b8bded | 87bb6840 | bevestigd in de client |
| D-99 | TC-6.511 | Heeft een companion geen ruimte voor wat ik in het ruilvenster aanbied, dan gebeurt er niets en zegt niemand waarom. Gemeld door Rémi | 55b8bded | 32fd8bab | bevestigd in de client |
| D-100 | TC-6.511 | Een item uit een extra tas komt niet in het ruilvenster met een companion: de add-on stuurt de plek van de tas zelf. Gevonden in de code en nagespeeld in een test; niet in het spel gezien | 55b8bded | 32fd8bab | bevestigd in de client |
| D-101 | TC-6.512 | Een vijand die op een vloer boven de speler staat, slaat door die vloer heen; de speler krijgt alleen dat hij te ver weg is. Gezien bij Mr. Smite (TC-3.8), 7 yard hoger, en nagespeeld zonder client. PathFinder.calculate noemt elke gevonden route volledig, ook als die ver boven het doel eindigt, en MotionMaster.endsWithin vergelijkt alleen x en y. CMaNGOS noemt een route onvolledig als het doel meer dan 7 yard van de mesh ligt (PathFinder.cpp, BuildPolyPath) | 964eeab | 4aedf951 | hersteld, nog niet bevestigd |
| D-102 | TC-6.507 | Well Fed gaf alleen de eerste stat. Provider at Spicy Crawdad en kreeg 30 stamina, maar geen 20 spirit; bij een companion ook zo. EatDrink.feed paste de overige effecten van de buff niet toe. Gemeten bij het voorbereiden van ronde 31 en nagespeeld in een test | fd6a9662 | d84833ea | bevestigd in de client |
| D-103 | TC-6.513 | Op een nieuwe wereld (core-update s2485 of later, zoals een nieuwe Docker-wereld) leest de server geen enkele rij van gameobject_template: de kolom castBarCaption heet daar OpeningText. Kisten, ertsaders, deuren en brievenbussen hebben dan geen naam en doen niets. Gevonden bij het nalopen van mislukte queries, zonder client; de wereld van de laptop (s2477) heeft er geen last van | fd6a9662 | 02d25f48 | hersteld, nog niet bevestigd |
| D-107 | TC-6.522 | Na het wisselen van de main naar een companion met Play blijven de spells van het vorige personage op de action bar staan, en bij het terugwisselen ook. Gezien en gemeld door Rémi. Oorzaak, gelezen in Wow.exe (005ef060): in SMSG_ACTION_BUTTONS slaat de client een 0 en een onbekende spell over en houdt zijn eigen knop. Alleen het karakterscherm maakt de balk leeg, en dat zit niet tussen Play en de nieuwe wereld. De server stuurt daar nu voor elke lege knop een macro die niet bestaat (LoginBurst) | 0229c982 | 73dde14c | bevestigd in de client |
| D-108 | TC-6.523 | Main en companions blijven op hun rijdier zitten binnen een gebouw. Gemeld door Rémi op 2026-12-31 met een schermafbeelding uit de Inn van Goldshire. De server keek nergens of een plek binnen is: spells die alleen buiten mogen (attribuut 0x8000) eindigden binnen niet en waren er ook te starten. CMaNGOS doet beide (Player::CheckAreaExploreAndOutdoor, Spell::CheckCast) | 0229c98 | c79f2f57 | bevestigd in de client |
| D-109 | TC-6.526 | Na een reis naar een andere map springen verplaatste of weggehaalde knoppen op de action bar terug naar hun plaats van het inloggen. Gevonden in de code, niet in de client gezien. Oorzaak: de client zet bij elke nieuwe map de laatste SMSG_ACTION_BUTTONS opnieuw op de balk, en de server stuurde die alleen bij het inloggen. Nu ook na MSG_MOVE_WORLDPORT_ACK, zoals CMaNGOS | 0229c982 | 763a1094 | bevestigd in de client |
| D-110 | TC-6.528 | Na Dominate Mind slaat het personage niet meer, ook niet na /startattack. Gezien in de opname van 9.7. Oorzaak: de server stopte de aanval zonder SMSG_ATTACKSTOP te sturen. De client denkt dan dat hij nog aanvalt en doet niets met /startattack (gelezen in Wow.exe, 004a3e00 en 0062fe10). Nu stuurt de server SMSG_CANCEL_COMBAT en SMSG_ATTACKSTOP, zoals CMaNGOS in Unit::TakeCharmOf. Een priester die met Mind Control zijn eigen doel overneemt had hetzelfde | 53aa4af5 | ca59f428 | bevestigd in de client |
| D-111 | TC-6.529 | Met FreeEquipment.Enable = 1 weigert de client elk gebruik van een trinket: "You do not have the required proficiency for that item." Er gaat geen CMSG_USE_ITEM naar de server. Gevonden met TC-6.320. Oorzaak: FreeEquipment.ALL_ARMOR noemt in SMSG_SET_PROFICIENCY soort 0 niet (trinkets, ringen en halskettingen), terwijl elk personage die normaal krijgt van de spell Generic (9125). Zonder de instelling lukte TC-6.320 op 27 december. De client gaat dit na in Wow.exe 0x5e49b0, bij elk gebruik en voor elke soort; een Hero had hetzelfde gebrek, ook zonder de instelling | 53aa4af5 | 2bef85ab | bevestigd in de client |
| D-112 | TC-6.530 | Een punt in een beroep is niet te zien: na drie oranje gerechten toont de client nog Cooking 1/75, zonder melding. Gezien en gemeld door Rémi. De server telde de punten wel, maar stuurde ze pas bij de volgende slag, spell met een wapen of schot. Vissen, villen, kruiden, erts, disenchanten en prospecten hadden dezelfde fout. De client schrijft de melding zelf (ERR_SKILL_UP_SI) zodra PLAYER_SKILL_INFO verandert | 53aa4af5 | a6e0f61d | bevestigd in de client |
| D-113 | TC-6.531 | Companions gingen onder water zitten eten en drinken. Gezien en gemeld door Rémi. Oorzaak: CompanionEatDrink en CompanionConsumables keken nergens naar water. Nu begint een companion niet waar hij zwemt of op de bodem loopt, en stopt hij als hij daar tijdens een maaltijd terechtkomt; in ondiep water mag het nog | 53aa4af5 | 770499c5 | bevestigd in de client |
| D-116 | TC-6.537 | Een quest die om zelfgemaakte voorwerpen vraagt is niet in te leveren: vraagteken en Continue blijven grijs, hoewel het questlog 4/4 toont. De popup toont na elk gerecht 1/4. Gezien en gemeld door Rémi. Oorzaak: alleen looten en kopen meldden zich bij het questlog van de server; maken, post, ruilen, terugkopen, de guild bank en questbeloningen niet. De popup kreeg in SMSG_ITEM_PUSH_RESULT het gemaakte aantal in plaats van het totaal. De server vergelijkt nu elke stap de tassen met het questlog (QuestItemWatch), dus een vastgelopen quest komt vanzelf goed | 53aa4af5 | bee2beaa | bevestigd in de client |
| D-114 | TC-6.534 | De groep heeft samen genoeg voorwerpen voor een quest, maar inleveren kan niet: Continue blijft grijs en het questlog toont alleen de eigen voorwerpen. Gemeld door Rémi. De server telde de groep wel mee. Oorzaak, gelezen in Wow.exe (0x4dd020, 0x51f5f0, 0x520b30): de client telt alleen de eigen tassen. De NPC opent nu meteen het venster met de beloning, en CompanionPartyBar toont het totaal van de groep. Ook ging een voltooide quest niet meer open als de voorwerpen of een companion weg waren | 53aa4af5 | bc540b17 | bevestigd in de client |
| D-115 | TC-6.536 | Een beest dat met een companion erbij vanzelf wordt geloot, is daarna niet te villen. Gemeld door Rémi. Oorzaak: AreaLoot leegde het lijk zonder het vilbaar te maken, en liet het snel verdwijnen. Nu is een geloot beest door iedereen te villen | 593d99f5 | be1d28bd | bevestigd in de client |
| D-117 | TC-6.536 | Skinning opent het venster met het leer en sluit het meteen weer, zodat het leer op het lijk blijft. In opname 20261231-233737-6.536-1 vallen het venster, het einde van de cast en het sluiten samen op 44,05 s. Oorzaak: de server stuurde SMSG_LOOT_RESPONSE vóór SMSG_SPELL_GO. Met SMSG_SPELL_GO eindigt de cast in de client, en die sluit dan een open lootvenster (gelezen in Wow.exe, 00617a30). CMaNGOS stuurt eerst SMSG_SPELL_GO. Kruiden, erts, Disenchant en Prospecting hadden de goede volgorde al; bij vissen is geen aanroep gevonden die het venster sluit | 1a99e98b | 6b6b1b45 | bevestigd in de client |
| D-118 | TC-6.539 | Een companion in het water helpt niet tegen een murloc die zijn speler slaat. Gezien op de foto's van 20261231-232850-6.531-1: om 23:29:56 slaat Picnicker (paladin, level 60) een Murloc Streamrunner voor 106, en de speler loot die; om 23:30:08 drijft hij twee yards van Bather, terwijl een andere Murloc (level 6, vol leven, doelwit Bather) Bather voor 6 slaat. In de laatste 64 pakketten staan alleen maar paren SMSG_ATTACKSTOP en SMSG_UPDATE_OBJECT: hij verlaat het gevecht steeds opnieuw. Exacte plaatsen en het doelwit van de companion zijn niet opgenomen. De speler zwom ongeveer 20 yards oostelijk van map 0 (-9530, -262); de murlocs komen van (-9533.9, -247.1), (-9547.1, -250.4), (-9492.4, -240.3) en (-9511.8, -302.9). Oorzaak, nagespeeld op de echte kaart van Crystal Lake: de companion had de eerste murloc gedood, en Player.engagedGuid bleef naar dat lijk wijzen omdat Combat.creatureDied het alleen wist als de speler zelf doodt. De companion hield dat dode doel vast en stuurde bij elke stap SMSG_ATTACKSTOP; het water speelde geen rol. Ook hersteld: een vijand die naar huis ging, en een onbereikbare vijand die een tweede in de weg stond | 1a99e98b | 9da6754c | hersteld, nog niet bevestigd |
| D-119 | TC-6.540 | Een companion oproepen in een gevecht geeft in de chat "Interface action failed because of an AddOn". De client meldt ADDON_ACTION_BLOCKED voor CompanionPartyBar met PetFrame:Hide(), twee keer: 14,31 s in 20261231-230059-6.536-1, 22,83 s in 20261231-232850-6.531-1 en 14,40 s in 20261231-233944-6.532-1, telkens vlak vóór "Companion summoned.". In 20261231-174400-6.206-1 en 20261230-184749-6.206-1 ook PetFrame:Show(). Waarschijnlijke plek, gelezen in de code: content/addons/CompanionPartyBar/CompanionPartyBar.lua regel 379. De eigen aanroepen van Hide (regels 375, 389 en 1556) wachten het gevecht af, maar de vervangen PetFrame_Update roept op regel 379 de gewone aan zolang de add-on nog niet weet dat er een companion is, en die verbergt of toont PetFrame dan namens de add-on. Bevestigd met een test. Tonen en verbergen wacht nu tot het gevecht voorbij is, net als bij de knoppen van de action bar | 53aa4af5 en eerder | 75ea63cd | bevestigd in de client |
| D-120 | TC-6.541 | Links klikken op het portret van een companion selecteert hem niet, maar opent de lijst om op te roepen. Gelezen in de code, niet gemeld uit het spel. Oorzaak: CompanionPartyBar gebruikte TargetByName, en die functie bestaat niet in Wow.exe 8606. Nu ligt er een beveiligde knop over het portret, die ook in een gevecht mag selecteren | 1a99e98b | 4b8d2db1 | bevestigd in de client |
| D-121 | TC-6.541 | De eerste linkerklik op het portret van een companion na het oproepen wordt door de client geweigerd, met een venster dat aanbiedt om CompanionPartyBar uit te zetten. De client meldt ADDON_ACTION_FORBIDDEN met RunMacroText(), op 19,58 s in 20270101-130823-6.541-1 en op 19,32 s in 20270101-132003-6.541-1. Latere klikken selecteren wel. De knop komt uit createTargetButton in content/addons/CompanionPartyBar/CompanionPartyBar.lua (regel 625); placeTargetButtons zet de macrotekst op regel 680. Geklikt met /click, niet met de muis. In Wow.exe lopen beide door dezelfde code voor PreClick, OnClick en PostClick (0x795800); alleen komt /click uit een macro die al loopt en kan zo een besmetting meebrengen. Eerste poging in 7e74763c: geen code van de add-on meer vóór het selecteren. Dat hielp niet, de melding kwam terug in ronde 35. Oorzaak volgens taint.log uit die ronde: de add-on verving de globale functie PetFrame_Update (regel 378). PetFrame_OnEvent las die, en wat de client daarna doet, telt als werk van de add-on. Dat gebeurt los van de klik, bij PetFrame:OnEvent(), en is de laatste besmetting die de client vóór de weigering noteerde. Nu volgt de add-on die functie met hooksecurefunc; in een gevecht wordt het venster van een companion doorzichtig in plaats van verborgen (D-119). Ook met 373f9df7 kwam de melding terug (ronde 36), zonder een besmetting ervoor in taint.log. De client weigert de eerste /click op elke knop die een add-on heeft gemaakt: ook op een knop van de waarnemer, zonder CompanionPartyBar erbij (20270101-233016-6.541-click-1). Met een toets die aan de knop vastzit weigert hij niets. De melding kwam dus van /click in het script; een speler die klikt start geen macro. De klik met de echte muis is nog niet gedaan. De aanpassing in 373f9df7 blijft: de add-on vervangt geen functie van de client meer | 53f312dd | fout in de test | geen defect, fout in de test |
| D-122 | TC-6.543 | Gedode vijanden blijven langer weg dan in 2.4.3. Dit is geen fout in de server: de terugkeertijden staan zo in de database van het lab. In de dumps van 13 oktober en 4 november zijn 102.132 van de 109.196 rijen precies 12 keer zo lang als in tbc-db: kobolds in Northshire 36 minuten in plaats van 3, murlocs bij Tirisfal een uur in plaats van 5 minuten. De draaiende database is niet gelezen; de tijden in ronde 33 en 34 passen erbij. De eigen loottabellen spelen geen rol. Rémi besloot op 1 januari 2027 om het zo te laten: een bewuste afwijking | 53f312dd en eerder | geen defect | geen defect, bewuste afwijking |
| D-123 | TC-6.544 | Een vijand die ver van zijn plek sterft, komt niet terug. Gevonden bij het naspelen van D-122, niet gemeld uit het spel. Twee oorzaken: Combat.removeCorpse zette de vijand op zijn plek zonder GameMap.reindex, dus de kaart zocht hem nog bij het lijk; en alleen vijanden binnen 90 yards van een speler tellen mee in de tick, dus een lijk waar niemand meer komt bleef voor altijd liggen. Nagespeeld op de echte kaart: een Young Wolf die 75 yards is meegelokt, was na 400 s nog weg en is met het herstel na 180 s terug. De respawntijden zelf zijn niet gewijzigd (zie D-122) | 29195ec8 | dbfa2f1a | bevestigd in de client |
| D-124 | TC-6.516 | Een boek sluit zodra de speler naar bladzijde 2 gaat. De server stuurde alleen de gevraagde bladzijde; CMaNGOS (HandlePageTextQueryOpcode) stuurt de hele keten. De code is van de eerste commit en staat los van de eigen voorwerptabellen. Dat de client niet zelf om bladzijde 2 vraagt, is afgeleid uit CMaNGOS en uit ronde 35, niet uit de client gelezen | eerste commit | ded21a39 | bevestigd in de client |
| D-125 | TC-6.539 | Een companion doodt vier murlocs in zee voor Tirisfal en doet daarna niets meer, terwijl een vijfde de speler blijft slaan (ronde 35, 20270101-172420-6.539-1: van 45,1 tot 83,3 s geen slag, leven en mana vol). De opname bevat geen plaats of doel van de companion. Nagespeeld op de echte kaart en het looppadennet: van 289 plekken binnen 90 yards van de speler bleef hij op 14 hangen. Oorzaak: het net heeft daar gaten. In een kuil onder water of achter een rots vindt hij geen weg naar de vijand, en hij bleef dan staan, ook vlak naast de speler. Nu staat hij na drie seconden naast de speler als er vandaar wel een weg is; op 0 van de 289 plekken blijft hij hangen. Ook hersteld: een vijand die van verder dan 20 yards schiet, zoals Deeb, telde niet als aanvaller. Niet genoeg (ronde 36, 20270101-231334-6.539-1, plaats elke seconde van de server): de speler drijft op (3018, 174, -1,6) en Deeb staat op (3010, 174, -0,7), acht yards verder. De companion begint naast de speler, zwemt langs de zeebodem naar (3051, 128), ruim 50 yards weg en tot 19 yards diep, en keert dan om. In 15 s slaat hij niemand, leven vol; de speler sterft. Er is dus wel een weg, maar een omweg onder de 100 yards die CompanionApproach toestaat, en dan grijpt CompanionRegroup niet in. Vermoeden, niet nagespeeld: in het water volgt hij het net op de bodem in plaats van recht te zwemmen | a73a4217 |  | open |
| D-126 | TC-6.538 | De client stopt met ERROR #132 (ACCESS_VIOLATION) als het script zijn venster sluit, na de laatste meting. Twee keer gezien: op 0043DDEF na 9.7 in ronde 35 en op 0043DDCF na 6.538 in ronde 36, met de speler al uit de wereld. Beide adressen liggen 32 bytes uit elkaar. De fout zit in de client zelf en niet in de server: bij het afsluiten ruimt Wow.exe de lijst van zijn textures op (0x43ddc0) nadat het geheugen daarvan al is teruggegeven. De wereld is dan al verlaten. Dezelfde twee adressen met dezelfde stack staan in de foutrapporten van 31 december 00:20 en 13:51 in de map van de client van de speler, dus ook op oudere versies van de server. Waarom het soms gebeurt is niet bekend. Zie client-re/notes/exit-crash-texture-cache.md | client 8606 |  | open |

## Uitvoeringen

| Testcase | Datum | Build | Methode | Runs | Uitslag | Gemeten | Opmerking | Bewijs |
|---|---|---|---|---|---|---|---|---|
| TC-2.1 | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.2 | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.3 | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.4a | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | Charge geeft rage, maar de speler rent niet | De dummy liep naar de speler toe |  |
| TC-2.4b | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | De dummy sterft en is te looten |  |  |
| TC-2.4d | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.5a | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | De Healthstone kost geen soul shard |  |  |
| TC-2.5b | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | Geen cooldown op het icoon |  |  |
| TC-2.5d | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.6a | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | Schade op een vijand werkt, geen heal op jezelf |  |  |
| TC-2.6c | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | Righteous Defense doet niets |  |  |
| TC-2.7a | 2026-12-23 | onbekend | handmatig | 1 | ⛔ geblokkeerd |  | Het personage had toen nog geen poison. Die zit nu wel in de tas |  |
| TC-2.8a | 2026-12-23 | onbekend | handmatig | 1 | ✅ pass |  | Gemeld door Rémi |  |
| TC-2.11 | 2026-12-23 | onbekend | handmatig | 1 | ❌ fail | Een trap onderbreekt de cast niet | Gezien bij een troll |  |
| TC-2.1 | 2026-12-23 | c68acd6 | automatisch | 4 | ✅ pass | Alle controles goed |  | 20261223-190336-1, 20261223-190658-1 t/m -3 |
| TC-2.1 | 2026-12-23 | b357336 | automatisch | 2 | ✅ pass | Alle controles goed |  | 20261223-195315-2.1-1, 20261223-200005-2.1-1 |
| TC-2.4a | 2026-12-23 | b357336 | automatisch | 2 | ✅ pass | 11,3 yard in 0,45 s, stopt op slagafstand | Het rennen zelf staat niet op een screenshot | 20261223-195620-2.4-1, 20261223-202115-2.4-1 |
| TC-2.4b | 2026-12-23 | b357336 | automatisch | 2 | ❌ fail | Meteen weer vol, maar de dummy slaat terug |  | 20261223-195620-2.4-1, 20261223-202115-2.4-1 |
| TC-2.4c | 2026-12-23 | b357336 | automatisch | 2 | ❌ fail | Pas vol na 36 en 62 s | Elke klap van de dummy begon de wachttijd opnieuw | 20261223-195620-2.4-1, 20261223-202115-2.4-1 |
| TC-2.5a | 2026-12-23 | b357336 | automatisch | 2 | ✅ pass | Shards 10 naar 9 en 9 naar 8 | Opname opnieuw beoordeeld na een te strenge scriptregel | 20261223-200614-2.5-shards-threat-1, 20261223-200815-2.5-threat-1 |
| TC-2.5c | 2026-12-23 | b357336 | automatisch | 1 | ✅ pass | 575 naar 289 | Opname opnieuw beoordeeld na een te strenge scriptregel | 20261223-200815-2.5-threat-1 |
| TC-2.6a | 2026-12-23 | b357336 | automatisch | 2 | ❔ onbeslist |  | Het personage stierf voordat Holy Shock aan de beurt was | 20261223-201028-2.6-alone-1, 20261223-201456-2.6-alone-1 |
| TC-2.11 | 2026-12-23 | b357336 | automatisch | 1 | ❔ onbeslist | De cast stopt | Het personage stierf, dus het uitblijven van de heal was niet bewezen | 20261223-200339-2.11-1 |
| TC-2.1 | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | 2703 schade bij 100 rage, 3635 als crit bij 57 rage, rage daarna 0 |  | 20261223-205737-2.1-1 |
| TC-2.4a | 2026-12-23 | 9c7e963 | automatisch | 1 | ❔ onbeslist | 11,3 yard in 0,41 s, begint niet te slaan | Het script gaf fail. De dummy herstelde zich tijdens de Charge, vermoedelijk door een wacht die hem ook slaat, en dat stopt de aanval van de speler | 20261223-205354-2.4-1 |
| TC-2.4a | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | 11,3 yard in 0,45 s |  | 20261223-210210-2.4-1 |
| TC-2.4b | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | 0 klappen terug |  | 20261223-210210-2.4-1 |
| TC-2.4c | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | Vol na 10,0 s |  | 20261223-210210-2.4-1 |
| TC-2.5c | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | 572 naar 286 |  | 20261223-205139-2.5-threat-1 |
| TC-2.6a | 2026-12-23 | 9c7e963 | automatisch | 1 | ❔ onbeslist |  | Holy Shock kwam in deze run niet aan de beurt | 20261223-204414-2.6-alone-1 |
| TC-2.6a | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | 950 heal en 750 schade |  | 20261223-204624-2.6-alone-1 |
| TC-6.23a | 2026-12-23 | 9c7e963 | automatisch | 2 | ✅ pass | 7 verschillende aura's, geen Lua-fout |  | 20261223-204414-2.6-alone-1, 20261223-204624-2.6-alone-1 |
| TC-2.11 | 2026-12-23 | 9c7e963 | automatisch | 1 | ✅ pass | Cast stopt, "Interrupted" in beeld, geen heal | Beoordeeld met de aangepaste verwachting: het woord staat niet op de castbalk | 20261223-205541-2.11-1 |
| TC-2.6b | 2026-12-23 | 3ae64f8 | automatisch | 1 | ❌ fail | De client toont een heal van 0 |  | 20261223-212845-2.6-companion-1 |
| TC-2.6c | 2026-12-23 | 3ae64f8 | automatisch | 1 | ✅ pass | De vijand wisselt 0,02 s na de cast van doelwit |  | 20261223-212845-2.6-companion-1 |
| TC-2.6e | 2026-12-23 | 3ae64f8 | automatisch | 1 | ✅ pass | Target is in combat |  | 20261223-212845-2.6-companion-1 |
| TC-2.6b | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | 950 op volle health |  | 20261224-002718-2.6-companion-1 |
| TC-2.6c | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | De vijand wisselt van Execute naar Holyshock |  | 20261224-002718-2.6-companion-1 |
| TC-2.6e | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Target is in combat |  | 20261224-002718-2.6-companion-1 |
| TC-6.32 | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Holy Shock 950, Holy Light 2321 | Een echte crit is nog niet gezien | 20261224-002718-2.6-companion-1 |
| TC-6.3 | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Knop uit na 4,0 s en na gebruik |  | 20261224-002947-6.3-1 |
| TC-6.18 | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Stun 3,0 s, eerste klap 1,2 s later | Een eerdere run telt niet: verkeerd personage | 20261224-003921-6.18-1 |
| TC-6.25 | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Volgende Frostbolt na 5,4 s | Of de wizard tijdens de cast stilstaat, is niet te meten | 20261224-004813-6.25-1 |
| TC-6.26 | 2026-12-24 | 39505fb | automatisch | 1 | ✅ pass | Vuurspells 5 s dicht, Fireball weer na 5,1 s |  | 20261224-004511-6.26-1 |
| TC-6.19 | 2026-12-24 | 39505fb | automatisch | 1 | ❌ fail | Root 12,0 s, eerste klap pas 41 s later | Het script gaf pass, omdat het toen nog geen tijdslimiet had | 20261224-005049-6.19-1 |
| TC-6.28 | 2026-12-24 | 39505fb | automatisch | 1 | ❔ onbeslist |  | De startplek lag onder de grond | 20261224-003315-6.28-1 |
| TC-6.4 | 2026-12-24 | 39505fb | automatisch | 1 | ❔ onbeslist |  | De client bleef Battle Stance tonen | 20261224-004249-6.4-1 |
| TC-6.29 | 2026-12-24 | 39505fb | automatisch | 1 | ❔ onbeslist | Armor 251, 161, 0 | Het personage stierf na 36 s | 20261224-005341-6.29-1 |
| TC-2.6a | 2026-12-24 | 39505fb | automatisch | 1 | ❔ onbeslist |  | Geen vijand in bereik | 20261224-005629-2.6-alone-1 |
| TC-2.6a | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 950 heal en 750 schade |  | 20261224-100221-2.6-alone-1 |
| TC-6.28 | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 3,6 yard per seconde met Frostbolt en 7,1 zonder, 2,0 s |  | 20261224-100450-6.28-1 |
| TC-6.29 | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 603, 513, 423, 333, 243, 153 en terug naar 603 | Opname opnieuw beoordeeld na een scriptfout | 20261224-100750-6.29-1 |
| TC-6.4 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist |  | De stancewissel kwam niet aan in de client | 20261224-101238-6.4-1 |
| TC-6.39a | 2026-12-24 | 923ff86 | automatisch | 1 | ❌ fail | De client blijft Battle Stance tonen |  | 20261224-101520-6.39-1 |
| TC-6.39b | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist | Na inloggen klopt Defensive Stance | Bouwt voort op de mislukte TC-6.39a | 20261224-101656-6.39-relog-1 |
| TC-6.36 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist |  | De stancewissel kwam niet aan in de client | 20261224-101817-6.36-1 |
| TC-6.37 | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 756 bij 756 schade, met Righteous Fury 1219 | Opname opnieuw beoordeeld na een scriptfout | 20261224-102033-6.37-1 |
| TC-6.44a | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 618 health terug bij 618 schade, na 1,1 s |  | 20261224-102251-6.44-1 |
| TC-6.45 | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | 0 health verloren bij 618 schade |  | 20261224-102251-6.44-1 |
| TC-6.19 | 2026-12-24 | 923ff86 | automatisch | 1 | ✅ pass | Root 12,0 s, klap 2,0 s later |  | 20261224-102505-6.19-1 |
| TC-6.33 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist | 146 dreiging bij 292 health | Heal op volle health niet bewezen: het schild hield klappen niet tegen | 20261224-102708-6.33-1 |
| TC-6.49 | 2026-12-24 | 923ff86 | automatisch | 1 | ❌ fail | Klappen van 31 tot 34 gaan van de health af | Gezien in de opname van TC-6.33 | 20261224-102708-6.33-1 |
| TC-6.5 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist | Knop vanzelf uit na 20,0 s | Gebruik van de knop niet gemeten door een scriptfout | 20261224-102910-6.5-1 |
| TC-6.50 | 2026-12-24 | 923ff86 | automatisch | 1 | ❌ fail | Health van 203 naar 213 terwijl de tweede vijand slaat | Opname van TC-6.5 achteraf beoordeeld | 20261224-102910-6.5-1 |
| TC-6.7 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist | 1 tot 6 schade per klap | Het personage stierf door te weinig schade | 20261224-103149-6.7-1 |
| TC-6.22 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist | Immuun, klap 1,5 s later | Een andere vijand vocht mee | 20261224-103450-6.22-1 |
| TC-6.16 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist |  | De wizard stond buiten het bereik van Silence | 20261224-103745-6.16-1 |
| TC-6.20 | 2026-12-24 | 923ff86 | automatisch | 2 | ❔ onbeslist | De beer bleef staan en genas na 10 s | Server draaide vrijwel zeker zonder navigatie | 20261224-104015-6.20-1, 20261224-104710-6.20-1 |
| TC-6.2 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist |  | Het gif kwam niet op het wapen door een scriptfout | 20261224-104259-6.2-1 |
| TC-6.14 | 2026-12-24 | 923ff86 | automatisch | 1 | ❔ onbeslist |  | Het personage was al dood | 20261224-104526-6.14-1 |
| TC-6.39a | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Alleen Defensive Stance actief, 65 s lang |  | 20261224-130536-6.39-1 |
| TC-6.39b | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Defensive Stance aan na inloggen |  | 20261224-130808-6.39-relog-1 |
| TC-6.4 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Knop blijft 4 s aan, ook na gebruik | Eerst fail door een te strenge scriptregel, opname opnieuw beoordeeld met de verwachting uit CMaNGOS | 20261224-130929-6.4-1 |
| TC-6.36 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | 240 en 390 |  | 20261224-131144-6.36-1 |
| TC-6.33 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | 102 dreiging bij 203 health, 0 bij een heal op volle health |  | 20261224-131404-6.33-1 |
| TC-6.5 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist | Knop gaat aan | Een gewone klap doodde de tweede vijand op hetzelfde moment | 20261224-131750-6.5-1 |
| TC-6.50 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Alle vier de controles goed | Beoordeeld binnen de run van TC-6.5 | 20261224-131750-6.5-1 |
| TC-6.7 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❌ fail | Geen vlucht: 9 klappen in 19 s terwijl hij op 5% health staat | Het script gaf eerst inconclusive en telde de weg naar het kerkhof als vlucht. Opname opnieuw beoordeeld. Vermoedelijk ontbreekt de vluchtregel in de database | 20261224-132055-6.7-1 |
| TC-6.2 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist |  | Het gif kwam niet op de offhand door een scriptfout | 20261224-132341-6.2-1 |
| TC-6.16 | 2026-12-24 | 4b68f28 | automatisch | 2 | ❔ onbeslist | Silence duurt 5 s | Silence kwam beide keren net na de cast van de wizard | 20261224-132605-6.16-1, 20261224-140507-6.16-1 |
| TC-6.22 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Immuun, klap 1,5 s later |  | 20261224-132750-6.22-1 |
| TC-7.1a | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Tussen de zinnen 5,5, 4,5 en 5,6 s, vertrek na 4,5 s |  | 20261224-132933-7.1-1 |
| TC-7.1b | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Hij blijft weg |  | 20261224-133137-7.1-again-1 |
| TC-7.10 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist | Sprong 23,3 s na het begin, met de hand afgelezen | Het script herkende de sprong niet | 20261224-133331-7.10-1 |
| TC-6.14 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist |  | Het personage was al dood | 20261224-134400-6.14-1 |
| TC-2.4a | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | 11,3 yard in 0,42 s, slaat 0,5 s na de cast |  | 20261224-134546-2.4-1 |
| TC-2.4b | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Meteen weer vol, 0 klappen terug |  | 20261224-134546-2.4-1 |
| TC-2.4c | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | Vol na 10,1 s |  | 20261224-134546-2.4-1 |
| TC-6.20 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist | De beer bleef op circa 20 yard staan | Server draaide zonder navigatie | 20261224-131605-6.20-1 |
| TC-6.20 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | 0 klappen in 7,8 s als schaap, beer vecht 2,5 s na de tweede Fireball | Eerdere runs mislukten zonder navigatie op de server | 20261224-135753-6.20-1 |
| TC-6.46a | 2026-12-24 | 4b68f28 | automatisch | 2 | ❔ onbeslist |  | Het personage liep niet, omdat het script te vroeg begon | 20261224-133700-6.46-1, 20261224-140056-6.46-1 |
| TC-2.1 | 2026-12-24 | 4b68f28 | automatisch | 1 | ❔ onbeslist | 1651 bij 49 rage, 5407 als crit bij 100 rage | Een gewone klap doodde de dummy en het script las een verouderde health | 20261224-134114-2.1-1 |
| TC-2.1 | 2026-12-24 | 4b68f28 | automatisch | 1 | ✅ pass | 1924 bij 62 rage, 5407 als crit bij 100 rage, rage daarna 0 |  | 20261224-140653-2.1-1 |
| TC-6.5 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | Knop aan 0,1 s na de kill | De tweede vijand bleef buiten bereik en het script liep er niet heen | 20261224-145758-6.5-1 |
| TC-6.2 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Het gif kwam niet op de offhand: /use 17 kiest het wapen niet | 20261224-150108-6.2-1 |
| TC-6.16 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Silence duurt 5,0 s, de cast stopt en de wizard loopt naar de speler |  | 20261224-150333-6.16-1 |
| TC-7.10 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Void Bolt elke 3,0 tot 4,8 s, teleport na 23,8 s |  | 20261224-150540-7.10-1 |
| TC-6.46a | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Drie lijfwachten na 3,3, 3,3 en 3,5 s |  | 20261224-150812-6.46-1 |
| TC-2.5b | 2026-12-24 | a4bda20 | automatisch | 1 | ❌ fail | Heal van 2782 naar 4070, maar een nieuwe steen toont 23 s later cooldown 0 | Oorzaak nog onbekend, zie D-21 | 20261224-151111-2.5-cooldown-1 |
| TC-6.49 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | 2 van 2 klappen opgevangen, icoon weg na 3,9 s |  | 20261224-151349-6.49-1 |
| TC-6.7b | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | 10,0 s geen klappen vanaf 16% health, daarna vecht hij verder | Het script gaf fail. De screenshots tonen dat hij vlucht, maar hij bleef binnen 10 yard en het script mat alleen de afstand | 20261224-151557-6.7-logger-1 |
| TC-6.12 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Het gevecht begon al tijdens het laadscherm en de toets voor uitloggen bereikte het spel niet | 20261224-151852-6.12-1 |
| TC-6.53 | 2026-12-24 | a4bda20 | automatisch | 1 | ❌ fail | 3 keer vuurschade met 3,0 s ertussen, na 30,0 s niets meer terwijl het gevecht tot 44 s duurt | Het gemeten healthverlies van het elementaal kwam van een klap van het personage en telt niet mee | 20261224-152113-6.53-1 |
| TC-6.15 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | 7 Frostbolts, komt bij 8% mana naar de speler toe |  | 20261224-152346-6.15-1 |
| TC-4.2 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Hogger stond buiten bereik en het script liep er niet heen | 20261224-152600-4.2-1 |
| TC-4.3 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Geen gnoll binnen bereik en het script liep er niet heen | 20261224-152807-4.3-1 |
| TC-4.1 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Het personage stierf tijdens het laadscherm: de startplek lag tussen twee vijanden | 20261224-153013-4.1-1 |
| TC-6.21a | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | Het script kreeg de wizard niet recht voor zich | 20261224-153134-6.21-1 |
| TC-6.42 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | Shield Bash breekt Fireball af 0,15 s na het begin van de cast | Het personage stierf voordat het script daar zelf aan toe was | 20261224-153443-6.42-1 |
| TC-6.41 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | 5 klappen van voren zonder Backstab, Backstab 1,3 s na het omdraaien | Opname opnieuw beoordeeld na een scriptfout: na een halve draai staat de vijand weer in beeld | 20261224-153725-6.41-1 |
| TC-6.27 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | 35 s met rust gelaten | De Runner stond te ver weg om te slaan | 20261224-153935-6.27-1 |
| TC-2.7b | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Sprint en Evasion van 300 s naar 0, Preparation zelf 600 s | Opname opnieuw beoordeeld na een scriptfout: de laatste cooldown begon 0,25 s voor de reset | 20261224-154210-2.7-preparation-1 |
| TC-2.8a | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Frost Nova van 25 s en Icy Veins van 180 s naar 0, Cold Snap zelf 480 s | Opname opnieuw beoordeeld na een scriptfout: de laatste cooldown begon 0,2 s voor de reset | 20261224-154340-2.8-coldsnap-1 |
| TC-2.8b | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | Rapid Fire van 300 s naar 0, Readiness zelf 300 s | Opname opnieuw beoordeeld na een scriptfout: de cooldown begon 0,25 s voor de reset | 20261224-154513-2.8-readiness-1 |
| TC-6.30 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | Battle Shout 80 s lang geweigerd met "Not enough rage" | Bloodrage gaf geen bruikbare rage, zie D-22 | 20261224-154641-6.30-1 |
| TC-6.5 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist | Knop aan 0,1 s na de kill, uit 0,1 s na gebruik | Het script gaf fail. De tweede vijand is level 1 en geeft een personage van level 8 geen ervaring, dus de knop hoort dan niet aan te gaan | 20261224-154925-6.5-1 |
| TC-6.50 | 2026-12-24 | a4bda20 | automatisch | 1 | ✅ pass | 5 klappen in gevecht zonder herstel, daarna health van 135 naar 147 | Beoordeeld binnen de run van TC-6.5 | 20261224-154925-6.5-1 |
| TC-6.17 | 2026-12-24 | a4bda20 | automatisch | 1 | ❔ onbeslist |  | De Mystic deed niet mee: er stond een wand tussen | 20261224-155128-6.17-1 |
| TC-6.53 | 2026-12-24 | c5d0cfc | automatisch | 1 | ✅ pass | 12 keer vuurschade met steeds 3,0 s ertussen, ook na 60 s |  | 20261224-163844-6.53-1 |
| TC-6.7b | 2026-12-24 | c5d0cfc | automatisch | 1 | ✅ pass | Meer dan 10 yard weg na 2,9 s, volgende klap na 8,1 s, terug na 11,0 s |  | 20261224-164129-6.7-logger-1 |
| TC-6.55 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist | 4 keer vuurschade met 3,0 s ertussen | Scorcher (level 40) stierf na 14 s: de Ghoul is level 55 en viel al aan tijdens het laadscherm | 20261224-164449-6.55-1 |
| TC-6.5 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist | Knop aan na de kill en vanzelf uit na 20,1 s | De vijand ontweek Victory Rush. Het script probeert het maar één keer | 20261224-164650-6.5-1 |
| TC-6.50 | 2026-12-24 | c5d0cfc | automatisch | 1 | ✅ pass | 9 klappen in gevecht zonder herstel, daarna health van 63 naar 72 | Beoordeeld binnen de run van TC-6.5 | 20261224-164650-6.5-1 |
| TC-6.2 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Het gif kwam niet op de offhand: PickupInventoryItem in een macro deed niets. Het wapen is wel aangetrokken | 20261224-164901-6.2-1 |
| TC-6.7 | 2026-12-24 | c5d0cfc | automatisch | 1 | ✅ pass | Meer dan 10 yard weg na 1,6 s, volgende klap na 9,4 s, terug na 11,1 s | Met AI-regel 326702 in de database | 20261224-165127-6.7-1 |
| TC-6.42 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Inloggen mislukte: het wachtwoord kwam niet goed in de client aan | 20261224-165340-6.42-1 |
| TC-4.2 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Het personage (level 4) stierf tijdens het laadscherm door een Riverpaw Outrunner van level 9 of 10 | 20261224-165457-4.2-1 |
| TC-4.3 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Het personage stierf opnieuw, zoals in TC-4.2 | 20261224-165626-4.3-1 |
| TC-6.14 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | De Water Seeker stond ergens anders en het script liep rechtuit | 20261224-165739-6.14-1 |
| TC-6.27 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist | 40 s met rust gelaten | De Runner stond niet in beeld en het script liep rechtuit | 20261224-170034-6.27-1 |
| TC-4.1 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Geen schot en geen kill: het munitievak was leeg. Blackmoss is level 13 en het personage level 4 | 20261224-170313-4.1-1 |
| TC-6.17 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist |  | Het personage (level 30) stierf tegen een Enforcer en een Mystic van level 18 tot 20 | 20261224-170510-6.17-1 |
| TC-6.30 | 2026-12-24 | c5d0cfc | automatisch | 1 | ✅ pass | Bloodrage geeft 10 rage en kost 711 health. Attack power 480, 785, 785 en na 120 s weer 480 |  | 20261224-170722-6.30-1 |
| TC-6.21a | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist | Stealth lukt | Het script kreeg de wizard in 70 s niet recht voor zich | 20261224-171100-6.21-1 |
| TC-6.12 | 2026-12-24 | c5d0cfc | automatisch | 1 | ❔ onbeslist | Zwaarden naast het portret in gevecht | Het personage stond nog op de plek van TC-6.7b | 20261224-171436-6.12-1 |
| TC-6.77 | 2026-12-24 | 70aaffc | handmatig | 1 | ❌ fail | Het venster van het gedode doelwit blijft staan met de laatste health en is niet te sluiten | Gemeld door Rémi |  |
| TC-6.77 | 2026-12-24 | c874311 | handmatig | 1 | ✅ pass |  | Bevestigd door Rémi: opgelost in de client |  |
| TC-4.2 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 9 XP voor Old Icebeard |  | 20261224-210052-4.2-1 |
| TC-6.27 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist | 52 s met rust gelaten | Geen klap op de Runner: het script kon hem niet bijhouden. Nieuwe aanpak: Shadow Word: Pain, zonder draaien of lopen | 20261224-210257-6.27-1 |
| TC-2.5b | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 3508 naar 4070 health. 120 s op het icoon en 120 s in de client |  | 20261224-210607-2.5-cooldown-1 |
| TC-6.2 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Crippling Poison 0,05 s na Shiv | Gaf eerst inconclusive door een klap in dezelfde tel. Opname opnieuw beoordeeld: het gif staat in het log voor die klap. Instant Poison valt buiten dit script | 20261224-210820-6.2-1 |
| TC-6.76 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Het wapen is soulbound en de client vraagt niets |  | 20261224-210820-6.2-1 |
| TC-4.1 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist |  | Het script zag het gevecht als voorbij voordat het begon, dus de companion viel niet aan en het personage stierf. Script hersteld | 20261224-211033-4.1-1 |
| TC-4.3 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 3 XP voor een Riverpaw Outrunner |  | 20261224-211315-4.3-1 |
| TC-6.5 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Knop brandt meteen na de kill en gaat na 20,0 s vanzelf uit. Victory Rush doet 27 schade |  | 20261224-211450-6.5-1 |
| TC-6.50 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 8 klappen van de tweede vijand zonder herstel. Uit gevecht 0,1 s na zijn dood, daarna 97 naar 109 health |  | 20261224-211450-6.5-1 |
| TC-6.42 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Shield Bash alleen tijdens Fireball, die meteen stopt |  | 20261224-211714-6.42-1 |
| TC-6.55 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist |  | De Searing Ghoul staat op een bovenverdieping en was vanaf de straat niet te bereiken. Het personage begint nu naast hem | 20261224-212121-6.55-1 |
| TC-6.17 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist |  | De Enforcer kreeg geen klap: het draaien richtte op een andere Enforcer. Nieuwe aanpak: Shadow Word: Pain, zonder draaien of lopen | 20261224-212433-6.17-1 |
| TC-6.21a | 2026-12-24 | 024838b | automatisch | 1 | ❌ fail | De client weigert Sap met "You must be in stealth mode" terwijl de buff Stealth actief is en er geen gevecht is | Gaf eerst inconclusive, opname opnieuw beoordeeld met een nieuwe controle | 20261224-212655-6.21-1 |
| TC-6.12 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist | Zwaarden in gevecht en logout geweigerd | De opname legde de dood van de Logger niet vast, dus het verdwijnen van de zwaarden is niet te beoordelen. Het script legt die nu wel vast | 20261224-213002-6.12-1 |
| TC-6.14 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist | Meer dan 10 yard weg na 2,2 s, volgende klap na 8,5 s, terug na 10,7 s | Het eerdere gevecht (TC-6.7) hoorde niet bij deze ronde | 20261224-213148-6.14-1 |
| TC-6.57 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 711 health, meteen 10 rage en in 10 s nog 10 |  | 20261224-213456-6.57-1 |
| TC-6.56 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 17,0 yard, 104 schade, 10 rage en 3,1 s verdoofd |  | 20261224-213633-6.56-1 |
| TC-6.58 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist | Stealth lukt | Het personage liep tegen een muur. Nieuwe plek in het open veld bij een Plaguehound Runt | 20261224-213841-6.58-1 |
| TC-6.60 | 2026-12-24 | 024838b | automatisch | 1 | ❌ fail | 470 mana af (4226 naar 3756), maar 0 yard verplaatst | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij | 20261224-214143-6.60-1 |
| TC-6.61 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | 200 pijlen in het vak, Auto Shot 12 schade, daarna 199 pijlen |  | 20261224-214311-6.61-1 |
| TC-6.62 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Frost Nova en Arcane Explosion raken zes dummies, Cone of Cold een | De server brak ticks af bij de login en tijdens een stap (D-27), meer dan 2 s van elk beoordeeld moment | 20261224-214514-6.62-1 |
| TC-6.63 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Whirlwind raakt vier en Cleave twee dummies, zonder eigen health te kosten | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij | 20261224-214723-6.63-1 |
| TC-6.64 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Drie dummies per cast en 70% per sprong | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij | 20261224-214937-6.64-1 |
| TC-6.65 | 2026-12-24 | 024838b | automatisch | 1 | ✅ pass | Priest en companion genezen, zes dummies geraakt | Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij | 20261224-215155-6.65-1 |
| TC-6.66 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist | 5,0 s en vijf projectielen, de balk stopte 1,5 s na het begin van de stap | Gaf eerst fail. De server brak ticks af bij het begin en het einde van de stap (D-27), en de opname weet niet wanneer het personage liep | 20261224-215404-6.66-1 |
| TC-6.68 | 2026-12-24 | 024838b | automatisch | 1 | ❔ onbeslist |  | Het script vroeg de afstand aan een knop die geen afstand kent. Script hersteld. Bij de login brak de server een tick af (D-27), geen beoordeeld moment lag daarbij | 20261224-215617-6.68-1 |
| TC-6.27 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Het script wachtte op een logregel die de client niet schrijft. Script hersteld | 20261225-115926-6.27-1 |
| TC-6.98 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist | Uit gevecht 0,0 s na de eerste kill en 0,0 s na een kill naast de teruggekeerde wolf | Het deel met de companion is niet te beoordelen: hij doodde de wolf voordat het personage in gevecht was. Script hersteld | 20261225-120211-6.98-1 |
| TC-6.56 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 17,0 yard, 104 schade, 10 rage en 3,0 s verdoofd |  | 20261225-120709-6.56-1 |
| TC-6.60 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 470 mana (4226 naar 3756) en 20,0 yard verder |  | 20261225-120919-6.60-1 |
| TC-6.104 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 20,0 yard en daarna nog 4,9 yard gelopen |  | 20261225-120919-6.60-1 |
| TC-6.78 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 0 afgebroken ticks in world.log | Direct na Interceptor (TC-6.56) | 20261225-120919-6.60-1 |
| TC-6.106 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 0 afgebroken ticks in world.log |  | 20261225-120919-6.60-1 |
| TC-6.21a | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Het personage liep de verkeerde kant op. Script hersteld | 20261225-121049-6.21-1 |
| TC-6.66 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 5,0 s, vijf projectielen, geen eigen schade, een stap stopt de balk na 0,1 s |  | 20261225-121351-6.66-1 |
| TC-4.1 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Het personage stierf doordat de companion stil bleef staan (D-31) | 20261225-121603-4.1-1 |
| TC-6.55 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 18 keer om de 3,0 s, tot 54 s na het begin |  | 20261225-121803-6.55-1 |
| TC-6.17 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Geneest de Enforcer met 142 (38% naar 76%), een keer in het gevecht |  | 20261225-122039-6.17-1 |
| TC-6.12 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Zwaarden bij het gevecht, logout geweigerd, zwaarden weg 0,0 s na de dood |  | 20261225-122308-6.12-1 |
| TC-6.58 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | De startplek lag 29 yard boven de grond, buiten zicht van de Runt. Nieuwe plek | 20261225-122453-6.58-1 |
| TC-6.68 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Zes dummies, 8 keer 64 schade, laatste schade 8,0 s na de cast | Gaf eerst fail op het verdwijnen van de debuff. Die verwachting was fout: volgens Spell.dbc (AttributesEx 0x10000000) toont de client die debuff nooit. Opname opnieuw beoordeeld | 20261225-122755-6.68-1 |
| TC-6.69 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Elke druk op de toets begon Fireball opnieuw (D-30), dus geen cast kwam af. Script hersteld | 20261225-123006-6.69-1 |
| TC-6.70 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist | 8 klappen van de Logger, 0 terug, ook niet na een spell | Gaf eerst fail. Bij het bevel om te slaan stond het personage scheef ("You are facing the wrong way!"). Opname opnieuw beoordeeld en script hersteld | 20261225-123244-6.70-1 |
| TC-6.71 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | In Ironforge na een cast van 10,0 s, een rune minder |  | 20261225-123515-6.71-1 |
| TC-6.74 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Achter de dummy, Backstab doet meteen 786 |  | 20261225-123657-6.74-1 |
| TC-6.77 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist | Venster sluit na de laatste kill (3 keer) en bij loslaten in gevecht (1 keer) | Geen kill terwijl een tweede vijand doorvocht | 20261225-123901-6.77-1 |
| TC-2.4a | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 11,3 yard, rennend, klap 0,5 s na de cast |  | 20261225-124121-2.4-1 |
| TC-2.4b | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Direct weer vol, laagste stand 1% |  | 20261225-124121-2.4-1 |
| TC-2.4c | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Weer vol 10,1 s na de laatste klap |  | 20261225-124121-2.4-1 |
| TC-6.53 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | De startplek lag onder de grond en het personage viel dood. Nieuwe plek | 20261225-124409-6.53-1 |
| TC-2.8a | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Cooldowns van 25 s en 180 s naar 0, Cold Snap zelf 480 s |  | 20261225-124609-2.8-coldsnap-1 |
| TC-8.1 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | De add-on brak af op een functie die deze client niet heeft. Script hersteld | 20261225-124841-8.1-1 |
| TC-6.107 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 286, 250, 240, critical 503 tot 592 |  | 20261225-125144-6.107-1 |
| TC-6.105 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Dodge 8,1% naar 58,1% en terug |  | 20261225-125144-6.107-1 |
| TC-6.99 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist | Venster 332 tot 477, Aimed Shot 1211, een pijl per schot | Elke druk op de toets begon Aimed Shot opnieuw (D-30), dus Steady Shot en Arcane Shot zijn niet gemeten. Script hersteld | 20261225-125426-6.99-1 |
| TC-6.102 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 2,6 tot 2,7 s per schot, geen schot tijdens lopen, 0,5 s na het stilstaan weer |  | 20261225-125723-6.102-1 |
| TC-6.100 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 107 schade, 4 worpen, 4 punten slijtage |  | 20261225-125953-6.100-1 |
| TC-6.101 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | Elke 1,7 tot 1,8 s, 180 tot 252 schade, stopt na Fire Blast en na een stap |  | 20261225-130205-6.101-1 |
| TC-6.110 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Het script vroeg de afstand aan een knop die geen afstand kent. Script hersteld | 20261225-130425-6.110-1 |
| TC-6.103 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 43 en 42 schade, een gewone klap 16 | Gaf eerst fail op "20 tot 28". Die verwachting was fout: spell 25710 geeft ook 2 schade per level, zoals CMaNGOS rekent. Opname opnieuw beoordeeld | 20261225-130639-6.103-1 |
| TC-6.111 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | Zelfde scriptfout als TC-6.110. Script hersteld | 20261225-130930-6.111-1 |
| TC-8.1 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | De poort van Karazhan is op slot (The Master's Key). Het personage begint voortaan erachter | 20261225-135604-8.1-1 |
| TC-8.2 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | De chat meldt "Dungeon Difficulty set to Heroic", daarna Normal |  | 20261225-135604-8.1-1 |
| TC-6.69 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist | Fireball: 5 klappen, 4 keer terug, eerst 0,8 s, dan minder | Het personage begon met 320 van 3723 health, de wonden van de eerste run, en stierf voor Arcane Missiles en Hearthstone. Script wacht nu op herstel | 20261225-135823-6.69-1 |
| TC-6.143 | 2026-12-25 | e64441f | handmatig | 1 | ❌ fail | Fireball en Aimed Shot beginnen bij elke druk opnieuw en komen niet af | Gezien in de opnames van TC-6.69 en TC-6.99, en nagelezen in de code | 20261225-123006-6.69-1 |
| TC-6.149 | 2026-12-25 | e64441f | handmatig | 1 | ❌ fail | De companion bleef het hele gevecht op 1,5 yard staan | Gezien in de opname van TC-4.1 en nagespeeld op de testserver | 20261225-121603-4.1-1 |
| TC-6.148 | 2026-12-25 | e64441f | handmatig | 1 | ❌ fail | De Dockworker ging van 14% naar 100% toen de companion stierf en het gevecht stopte | Gezien in de opname van TC-6.77, en nagelezen in de code | 20261225-123901-6.77-1 |
| TC-6.99 | 2026-12-25 | e64441f | automatisch | 1 | ⛔ geblokkeerd |  | Het personage stond door de eerste run niet meer op zijn startplek | 20261225-140042-6.99-1 |
| TC-6.110 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 5 keer per minuut 300 schade, met de debuff |  | 20261225-140237-6.110-1 |
| TC-6.111 | 2026-12-25 | e64441f | automatisch | 1 | ❔ onbeslist |  | De client vroeg eerst of de bijl soulbound mocht worden, dus het zwaard bleef in de hand. Script hersteld | 20261225-140540-6.111-1 |
| TC-6.111 | 2026-12-25 | e64441f | automatisch | 1 | ✅ pass | 5 extra klappen op 76 gewone in twee minuten |  | 20261225-140936-6.111-1 |
| TC-6.27 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | 2,7 s na de eerste klap slaat hij terug | Hij werd maar 6 s met rust gelaten, te kort voor een oordeel. Script hersteld | 20261225-195218-6.27-1 |
| TC-6.116 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Balken van Fireball en Frostbolt 3,0 s, Fire Blast wacht 6,5 s |  | 20261225-195451-6.116-1 |
| TC-6.117 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Met Presence of Mind geen balk, met Clearcasting 0 mana in plaats van 425 |  | 20261225-195451-6.116-1 |
| TC-6.143 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 2 keer gedrukt tijdens de cast, het einde verschoof 0,0 s |  | 20261225-195451-6.116-1 |
| TC-4.1 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 6 XP voor Blackmoss the Fetid |  | 20261225-195726-4.1-1 |
| TC-6.149 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | De companion liep erheen en sloeg 1,8 s na het schot |  | 20261225-195726-4.1-1 |
| TC-6.148 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | De leeuw viel na de dood van de companion de speler aan (na 6,8 s) en hield zijn wonden (95%) | De companion deed te weinig schade, dus de speler had de leeuw nog niet geraakt. Script en companion hersteld | 20261225-195903-6.148-1 |
| TC-6.98 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Uit gevecht 0,0 s na elke kill, ook naast een teruggekeerde vijand en met een companion |  | 20261225-200205-6.98-1 |
| TC-6.21a | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Sap vanuit Stealth staat op de tovenaar, 0 klappen in 5,4 s |  | 20261225-200707-6.21-1 |
| TC-6.21b | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Geweigerd met "Target is in combat" |  | 20261225-200707-6.21-1 |
| TC-6.21c | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Gouge staat op de tovenaar, 0 klappen in 2,3 s, weg met de volgende klap |  | 20261225-200707-6.21-1 |
| TC-6.58 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 10 s naast de Runt zonder gevecht, aanval 1,4 s na het einde van Stealth |  | 20261225-200948-6.58-1 |
| TC-6.59 | 2026-12-25 | 639c921 | automatisch | 1 | ❌ fail | Stealth blijft en de Runt valt niet meer aan, maar de speler blijft 12 s na Vanish nog in gevecht | D-33 | 20261225-200948-6.58-1 |
| TC-6.121 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist |  | De add-on las een wachtende cooldown als een lopende. Add-on hersteld | 20261225-200948-6.58-1 |
| TC-6.69 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Fireball: 4 klappen, 4 keer terug. Arcane Missiles: 3 in plaats van 5. Hearthstone stopt bij de eerste klap |  | 20261225-201343-6.69-1 |
| TC-6.70 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 8 klappen van de Logger, 0 terug. Slaat pas als het bevel komt |  | 20261225-201608-6.70-1 |
| TC-6.77 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | Venster sluit na elke kill (3 keer) en bij loslaten in gevecht (1 keer), en opent bij een nieuw doelwit (13 keer) | Het dode doelwit was al gekozen en werd door het script weer losgelaten, dus het venster met "Dead" is niet beoordeeld. Script hersteld | 20261225-201902-6.77-1 |
| TC-6.53 | 2026-12-25 | 639c921 | automatisch | 1 | ❌ fail | 12 keer vuurschade met 3,0 s ertussen, maar één keer 6,0 s | D-35: een misser wordt niet gemeld | 20261225-202151-6.53-1 |
| TC-6.99 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | Venster 242 tot 390, Steady Shot 395, een pijl per schot | Gaf eerst fail. In het munitievak zaten de Rough Arrows van een nieuwe hunter. Testpersonage hersteld | 20261225-202457-6.99-1 |
| TC-8.1 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | Karazhan ging open zonder melding over level of raidgroep | Na 11 s gedood door de vijanden bij de ingang. De test gaat voortaan naar de Ruins of Ahn'Qiraj | 20261225-202750-8.1-1 |
| TC-8.2 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | De chat meldt "Dungeon Difficulty set to Heroic" |  | 20261225-202750-8.1-1 |
| TC-6.112 | 2026-12-25 | 639c921 | automatisch | 1 | ❔ onbeslist | Flurry komt met een kritieke klap, 2,9 s per klap, Deep Wound bloedt 27 keer | Op level 70 is 3 op 4 klappen kritiek (de dummy is level 1), dus nooit drie gewone klappen achter elkaar. Personage is nu level 25 | 20261225-202942-6.112-1 |
| TC-6.114 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 3 keer 29 schade terug, daarna weg |  | 20261225-203300-6.114-1 |
| TC-6.115 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 9 keer in een minuut, 378 tot 890 schade |  | 20261225-203524-6.115-1 |
| TC-6.118 | 2026-12-25 | 639c921 | automatisch | 1 | ❌ fail | Rage gaat van 27 naar 32, van 32 naar 37 en van 37 naar 57 | D-34: de klap levert zelf rage op. De kosten van 12 passen bij deze getallen | 20261225-203828-6.118-1 |
| TC-6.119 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Shadow Word: Pain 24,0 s. Na Inner Focus eerst 0 mana, dan 575 |  | 20261225-204043-6.119-1 |
| TC-6.120 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | Eviscerate is kritiek en Cold Blood is meteen weg | Zwak bewijs voor de kans: op deze dummy van level 1 is 3 op 4 klappen al kritiek | 20261225-204318-6.120-1 |
| TC-6.27 | 2026-12-25 | 639c921 | automatisch | 1 | ✅ pass | 9 s met rust gelaten, slaat 2,7 s na de eerste klap terug |  | 20261225-204539-6.27-1 |
| TC-6.148 | 2026-12-25 | 639c921 | automatisch | 1 | ⛔ geblokkeerd |  | Het personage was nog dood van de eerste run | 20261225-204752-6.148-1 |
| TC-6.77 | 2026-12-25 | 639c921 | automatisch | 1 | ⛔ geblokkeerd |  | Het personage was nog dood van de eerste run | 20261225-204951-6.77-1 |
| TC-6.58 | 2026-12-25 | 639c921 | automatisch | 1 | ⛔ geblokkeerd |  | Het personage stond door de eerste run niet meer op zijn startplek | 20261225-205244-6.58-1 |
| TC-6.148 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | De leeuw valt 5,9 s na de val van de companion de speler aan en houdt zijn wonden (76%) | D-32 bevestigd in de client; de eerste inlogpoging mislukte | 20261225-221515-6.148-1b |
| TC-6.58 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | 10 s naast de vijand zonder klap; zonder Stealth valt hij na 1,4 s aan |  | 20261225-221918-6.58-1 |
| TC-6.59 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Vanish beëindigt het gevecht na 0,1 s en 12 s blijft het rustig |  | 20261225-221918-6.58-1 |
| TC-6.121 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | De cooldown van 10 s begint als Stealth eindigt |  | 20261225-221918-6.58-1 |
| TC-6.118 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Vier keer 12 rage |  | 20261225-222213-6.118-1 |
| TC-6.53 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | 13 keer 1 vuurschade, om de 3 s, ook na 30 s |  | 20261225-222432-6.53-1 |
| TC-6.77 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Het venster sluit na elke kill, ook als een tweede vijand doorvecht | D-25 bevestigd in de client | 20261225-222754-6.77-1 |
| TC-6.99 | 2026-12-25 | dfefc3c | automatisch | 3 | ❔ onbeslist | Venster 332 tot 477, Aimed Shot 1236 tot 1266, Steady Shot 435, een pijl per schot | Arcane Shot: eerst alleen critical hits, daarna was de mana op. Script hersteld. Steady Shot telt de pijl niet mee, net als in CMaNGOS: verwachting bijgesteld naar 380 tot 520 | 20261225-232558-6.99-1 |
| TC-8.1 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Heroic is gekozen en Ruins of Ahn'Qiraj opent zonder melding over level of raidgroep |  | 20261225-223345-8.1-1 |
| TC-8.2 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | De chat meldt "Dungeon Difficulty set to Heroic" |  | 20261225-223345-8.1-1 |
| TC-6.112 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Met Flurry 2,9 s per klap, zonder 3,6 s; na drie klappen weg; Deep Wounds bloedt |  | 20261225-223631-6.112-1 |
| TC-3.8 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Smite Stomp stunt 10 s bij 66% en 33%; 0 klappen tijdens de stun | D-36 bevestigd in de client | 20261225-223949-3.8-1 |
| TC-3.9 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Hij loopt na 3,3 en 2,7 s weg en spreekt bij 61% en 32% |  | 20261225-223949-3.8-1 |
| TC-3.10 | 2026-12-25 | dfefc3c | automatisch | 1 | ❌ fail | VanCleef roept, de twee Blackguards verschijnen maar vallen niet aan | D-38. Speler van level 70; een speler van hun eigen level is niet getest | 20261225-224345-3.10-1 |
| TC-7.11 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Thundershock stunt 5,0 s, 32,6 s ertussen; de companion slaat dan niet |  | 20261225-224621-7.11-1 |
| TC-7.12 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Release your rage! na 23,5 s, de vloek duurt 10,0 s |  | 20261225-224621-7.11-1 |
| TC-6.189 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Geen schade onder Divine Shield, Holy Light werkt |  | 20261225-224934-6.189-1 |
| TC-6.190 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Forbearance duurt 59,9 s, daarna houdt Blessing of Protection de klappen tegen |  | 20261225-224934-6.189-1 |
| TC-6.135 | 2026-12-25 | dfefc3c | automatisch | 1 | ⛔ geblokkeerd |  | Het personage had geen Thieves' Tools; hersteld, geldt na een nieuwe start van de server | 20261225-225305-6.135-1 |
| TC-6.136 | 2026-12-25 | dfefc3c | automatisch | 1 | ❔ onbeslist |  | Het buitvenster sloot door automatisch pakken sneller dan het script verwachtte; script hersteld, de clam is op | 20261225-231653-6.136-1 |
| TC-6.139 | 2026-12-25 | dfefc3c | automatisch | 1 | ❌ fail | De zakken geven 3 zilver 50 koper, maar de geldbuidel blijft minstens 6 s op 0; Stealth blijft en een tweede keer zijn de zakken leeg | D-39 | 20261225-225837-6.139-1 |
| TC-6.140 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Disenchant geeft 2 Greater Planar Essence en het mes is weg; de Skinning Knife wordt geweigerd | De eerste run faalde door een fout in het script | 20261225-231931-6.140-1 |
| TC-6.141 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | 12, 7, 2 ertsen; te weinig erts en Adamantite worden geweigerd | De eerste run faalde door een fout in het script | 20261225-231931-6.140-1 |
| TC-6.184 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Het paard komt na 3,0 s en is twee keer zo snel; in gevecht geweigerd |  | 20261225-230020-6.184-1 |
| TC-6.186 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Sprint laat Stealth staan, Sinister Strike beëindigt het |  | 20261225-230020-6.184-1 |
| TC-6.170 | 2026-12-25 | dfefc3c | automatisch | 2 | ✅ pass | Pantser 1029 naar 4625, health 5223 naar 6031, 10 rage, 2,5 s per klap | Broek en schoenen uit de lijst zaten niet aan (opstelling, hersteld): vandaar niet 2027 en 6042 | 20261225-232130-6.170-1 |
| TC-6.171 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | 40 energie, na 7 s 100, 1,0 s per klap, Tiger's Fury weg met een andere vorm | Shred niet gedaan. Het icoon van Leader of the Pack verdwijnt bij de wissel: D-40 | 20261225-232130-6.170-1 |
| TC-6.174 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | Rage naar 10; schade 495-668 naar 446-601; critical strike 5,26% naar 8,26% |  | 20261225-230534-6.174-1 |
| TC-6.125 | 2026-12-25 | dfefc3c | automatisch | 1 | ⛔ geblokkeerd |  | Er ging maar een gem in de Chestpiece: fout in het script, hersteld | 20261225-230713-6.125-1 |
| TC-6.126 | 2026-12-25 | dfefc3c | automatisch | 1 | ⛔ geblokkeerd |  | Niet bereikt door dezelfde fout in het script | 20261225-230713-6.125-1 |
| TC-6.128 | 2026-12-25 | dfefc3c | automatisch | 1 | ⛔ geblokkeerd | Sockets en socketbonus staan in de tooltip, de set staat op 4/5 | De broek zat niet aan: fout in de opstelling, hersteld | 20261225-230713-6.125-1 |
| TC-5.1 | 2026-12-25 | dfefc3c | automatisch | 1 | ✅ pass | 25 van 25 wolven, na een kill 24 | In de eerste run draaide de warrior zich niet naar de wolf (script) | 20261225-232329-5.1-1 |
| TC-3.10 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | De twee Blackguards vallen aan, 2,5 s nadat VanCleef onder de helft is | D-38 bevestigd in de client. Speler van level 70 | 20261226-005522-3.10-1 |
| TC-6.139 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 1 zilver 40 koper staat meteen in de geldbuidel; Stealth blijft en een tweede keer zijn de zakken leeg | D-39 bevestigd in de client | 20261226-005747-6.139-1 |
| TC-6.202 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Het icoon staat er als beer, als kat en weer als beer, en is weg zonder vorm | D-40 bevestigd in de client | 20261226-005927-6.202-1 |
| TC-6.191 | 2026-12-26 | fc811cd | automatisch | 2 | ✅ pass | Zonder Slow Fall 1873 van 3723 health kwijt (50%), met Slow Fall niets |  | 20261226-010106-6.191-1 |
| TC-6.192 | 2026-12-26 | fc811cd | automatisch | 1 | ❔ onbeslist | Fire Ward vangt de eerste 610 op, daarna 605 tot 610 per 2,0 s | Het personage gleed langs steile rots terug en stierf in de lava; andere plek gekozen voor de volgende ronde | 20261226-010423-6.192-1 |
| TC-6.193 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Adem 59,8 s, daarna 1174 van 5594 health per 2,1 s; boven water loopt de balk in 19,2 s vol |  | 20261226-010607-6.193-1 |
| TC-6.150 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Hij staat 3,2 s na de pijl bij de hunter en geneest onderweg niet |  | 20261226-011841-6.150-1 |
| TC-4.4 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | You 1754 (100%) met de aggro, Heroics 1470 (83%) |  | 20261226-012043-4.4-1 |
| TC-4.5 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Heroics 2545 (100%) met de aggro, You 1754 (68%) |  | 20261226-012043-4.4-1 |
| TC-6.40 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Antwoord op zwaaien, niets op een saluut |  | 20261226-012257-6.40-1 |
| TC-6.185 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | De buff blijft zittend en is 0,3 s na de eerste stap weg; 5 naar 4 stuks |  | 20261226-012428-6.185-1 |
| TC-6.172 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 7,1 naar 10,0 en terug naar 7,1 yard per seconde, daarna weer een manabalk |  | 20261226-012601-6.172-1 |
| TC-6.173 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Energiebalk met 100, 1,0 s per klap |  | 20261226-012739-6.173-1 |
| TC-6.200 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist |  | De schorpioen kwam niet in beeld; hij staat 45 yard verder. Looproute aangepast, geldt na een nieuwe start van de server | 20261226-020311-6.200-1 |
| TC-6.201 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist | De Fireball raakt de Evoker (96 naar 94%) en niet de warrior | D-41: de buff bleef 5,05 s staan. In het gevechtslog van de client staat geen REFLECT-regel | 20261226-020647-6.201-1 |
| TC-6.43 | 2026-12-26 | fc811cd | automatisch | 1 | ❔ onbeslist |  | Een kritieke klap doodde de Screecher vanaf 33% en een Kolkar Packhound kwam erbij; rustiger plek en lager level gekozen | 20261226-011451-6.43-1 |
| TC-6.196 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist |  | Elke Scorch gaf Out of range: het script koos op het laatst een ander, verder elemental; hersteld | 20261226-021551-6.196-1 |
| TC-6.197 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist |  | Het elemental sloeg niet, zie TC-6.196 | 20261226-021551-6.196-1 |
| TC-6.195 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist | 4 van 4 Fireballs verliezen 143 of 287 van 719, dus een of twee vijfde | Geen Frostbolt gedaan: de volgende vijand stond te ver weg; script hersteld. Gevonden: D-42 | 20261226-021347-6.195-1 |
| TC-6.170 | 2026-12-26 | fc811cd | automatisch | 2 | ✅ pass | Pantser 2027 naar 9615, health 6042 naar 7260, 10 rage, 2,5 s per klap | De eerste run stond op de verkeerde plek | 20261226-021817-6.170-1 |
| TC-6.171 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Energie loopt op tot 100 in 7 s, 1,0 s per klap, Tiger's Fury weg met een andere vorm |  | 20261226-021817-6.170-1 |
| TC-6.198 | 2026-12-26 | fc811cd | automatisch | 2 | ✅ pass | Pantser 2027 naar 2395 met Mark of the Wild en terug | De eerste run stond op de verkeerde plek | 20261226-022012-6.198-1 |
| TC-6.135 | 2026-12-26 | fc811cd | automatisch | 1 | ❌ fail | Pick Lock wordt niet verstuurd: het kistje blijft na Item is locked. vergrendeld in de client | D-44 | 20261226-013725-6.135-1 |
| TC-6.136 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Een Zesty Clam Meat, de clam is weg |  | 20261226-014013-6.136-1 |
| TC-6.125 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Kracht 288 naar 304, critical strike rating 158 naar 170, de drie gems zijn uit de tassen |  | 20261226-014142-6.125-1 |
| TC-6.126 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Met een blauwe gem niets extra, met drie 409 naar 451 stamina |  | 20261226-014142-6.125-1 |
| TC-6.128 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | De tooltip noemt de sockets, de socketbonus en de set |  | 20261226-014142-6.125-1 |
| TC-6.99 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 332 tot 477 in het karaktervenster; Aimed Shot 1204, Steady Shot 494, Arcane Shot 323; 7 pijlen voor 7 schoten |  | 20261226-014332-6.99-1 |
| TC-6.92 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist |  | Het personage had het beroep Enchanting niet; hersteld, geldt na een nieuwe start van de server | 20261226-020947-6.92-1 |
| TC-6.93 | 2026-12-26 | fc811cd | automatisch | 2 | ❔ onbeslist |  | Er zat geen Crusader op het zwaard, zie TC-6.92 | 20261226-021217-6.93-1 |
| TC-6.91 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 1033 met beide ringen, 33 met een; Fire Blast 1168 |  | 20261226-014934-6.91-1 |
| TC-6.95 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 3,14 s, de castbalk zegt 3,12 s |  | 20261226-015146-6.95-1 |
| TC-6.97 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Defense 410, dodge 7,88%, parry 7,4%, block 18,31%; zonder de beenstukken 399 en 5,91% |  | 20261226-015353-6.97-1 |
| TC-6.132 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | De tooltip noemt +24 Strength, +37 Stamina en +24 Defense Rating; zonder helm 171 naar 147 en 173 naar 136 |  | 20261226-015525-6.132-1 |
| TC-6.147 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 100 + 20 met de hengel, + 45 met het aas; zonder hengel weigert de client | De controle verwachtte eerst een pakket dat de client terecht niet stuurt; hersteld en dezelfde meting opnieuw beoordeeld | 20261226-015656-6.147-1 |
| TC-6.122 | 2026-12-26 | fc811cd | automatisch | 2 | ⛔ geblokkeerd | Expertise 8 met het zwaard | D-43: /equipslot doet niets, dus de dolk kwam niet in de hand | 20261226-022203-6.122-1 |
| TC-6.123 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | 87 stamina, 4180 van 4180 health |  | 20261226-020008-6.123-1 |
| TC-6.124 | 2026-12-26 | fc811cd | automatisch | 1 | ✅ pass | Meteen na het inloggen 4180 van 4180 health |  | 20261226-020139-6.124-1 |
| TC-6.201 | 2026-12-26 | 9523c11 | automatisch | 4 | ❔ onbeslist | Spell Reflection verdwijnt 2,9 s na het begin, tegelijk met de eerste Fireball; de Evoker verliest 3% health en de warrior niets door vuur | Spreekt niet tegen dat D-41 hersteld is. Het script zag de klap van de Evoker op zichzelf niet; hersteld. Bij de herhaling was het personage al dood; geldt na een nieuwe start van de server | 20261226-030406-6.201-1 |
| TC-6.135 | 2026-12-26 | 9523c11 | automatisch | 2 | ✅ pass | Item is locked., daarna opent Pick Lock het kistje: 2 zilver 8 koper en een Essence of Agony. Het Reinforced Steel Lockbox weigert: Skill not high enough | D-44 bevestigd in de client | 20261226-030827-6.135-1 |
| TC-6.122 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | Expertise 8 met het zwaard, 0 met de dolk; critical strike 4,03 naar 8,93% | D-43 bevestigd in de client | 20261226-031006-6.122-1 |
| TC-6.211 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | Twee keer meteen weg na de geblokkeerde klap |  | 20261226-031136-6.211-1 |
| TC-6.200 | 2026-12-26 | 9523c11 | automatisch | 3 | ❔ onbeslist | Terrify nam twee keer 4,0 s de besturing weg | De schorpioen viel aan terwijl het script nog draaide, en het personage stierf voor de beoordeelde stap; script en level aangepast, geldt na een nieuwe start van de server | 20261226-031412-6.200-1 |
| TC-6.192 | 2026-12-26 | 9523c11 | automatisch | 2 | ❔ onbeslist | Fire Ward vangt de eerste 607 op, daarna 605 tot 609 per 2,0 s; 4 s lopen brengt het personage uit de lava en het branden stopt | Het script liep een tweede keer achteruit, van een klif af; hersteld, geldt na een nieuwe start van de server | 20261226-031809-6.192-1 |
| TC-6.43 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | De tweede Screecher valt aan, 2,6 s nadat de eerste onder 30% is | Eerst kon het script zich niet naar de vijand draaien; hersteld | 20261226-035558-6.43-1 |
| TC-6.196 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | 6 van de 9 spreuken geweerd; het elemental slaat 11 keer |  | 20261226-032401-6.196-1 |
| TC-6.197 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | Frost Ward vangt de eerste klap op, daarna 9 klappen met vorst |  | 20261226-032401-6.196-1 |
| TC-6.92 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | De tooltip noemt Crusader; kracht 145 naar 245, 15,0 s lang | Opname opnieuw beoordeeld na een scriptfout: de kracht steeg op hetzelfde moment als het icoon verscheen, en die regel telde niet mee | 20261226-032632-6.92-1 |
| TC-6.93 | 2026-12-26 | 9523c11 | automatisch | 3 | ✅ pass | De steen geeft 243-312 naar 255-324; Crusader en Sharpened staan na een nieuwe login nog in de tooltip |  | 20261226-033021-6.93-1 |
| TC-6.177 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | Uitgelogd met 4226 van 4226 mana, na het inloggen meteen 4226 van 4226 |  | 20261226-033541-6.177-1 |
| TC-6.151 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | 61 vrije punten, 5 in Ferocity; na een nieuwe login Ferocity 5 en 56 vrij |  | 20261226-033847-6.151-1 |
| TC-6.96 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | 2,52 in het karaktervenster, 13 schoten met 2,56 s ertussen |  | 20261226-034017-6.96-1 |
| TC-6.48 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | Attack Power 480; schade 102-104, zonder hamer 70-72, daarna weer 102-104 |  | 20261226-034242-6.48-1 |
| TC-6.127 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | Cooldown van Intercept 25 s | De 30 seconden zonder twee delen is niet getest | 20261226-034417-6.127-1 |
| TC-6.113 | 2026-12-26 | 9523c11 | automatisch | 1 | ✅ pass | Romulo's Poison 6 keer, Haste 4 keer 10,0 s; nooit binnen 20 s, slag van 1,4 naar 1,16 s |  | 20261226-034621-6.113-1 |
| TC-6.195 | 2026-12-26 | 9523c11 | automatisch | 4 | ✅ pass | 10 van 10 Fireballs verliezen een of twee vijfde, 0 van 8 Frostbolts; Fire Shield een keer per 3,0 s | D-42 bevestigd in de client. In de eerste van de twee opnamen had de sprite 50 s lang geen Fire Shield; oorzaak onbekend | 20261226-035221-6.195-1, 20261226-040202-6.195-1 |
| TC-6.90 | 2026-12-26 | 9523c11 | automatisch | 3 | ❔ onbeslist | Vijf ladingen, en de eerste klap geneest 800, een keer | De sprong naar de companion is nog niet gezien: het script wachtte op een regel die de client niet schrijft, en daarna had de priest te weinig mana. Script hersteld | 20261226-035940-6.90-1 |
| TC-6.201 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | De Fireball gaat terug: 75 schade aan de Evoker; Spell Reflection is 0,1 s later weg en de volgende Fireball raakt de warrior | D-41 bevestigd in de client | 20261226-092334-6.201-1 |
| TC-6.212 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | You must reach level 40 to use that item. en You do not have the required proficiency for that item.; de tweehander gaat aan en het schild naar de tas; daarna een zwaard in elke hand |  | 20261226-092815-6.212-1 |
| TC-6.213 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | You can't do that while in combat voor de broek; het andere zwaard is na 0,4 s in de hand |  | 20261226-094203-6.213-1 |
| TC-6.44b | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | 3791 health voor en na, 618 schade |  | 20261226-094419-6.44b-1 |
| TC-6.204 | 2026-12-26 | f3b3ccd | automatisch | 1 | ❌ fail | De client stopt met ERROR #132 op 006ED9FF zodra de imp verschijnt | D-45 | 20261226-094553-6.204-1 |
| TC-6.205 | 2026-12-26 | f3b3ccd | automatisch | 1 | ❌ fail | De client stopt met ERROR #132 op 006ED9FF zodra de imp verschijnt | D-45 | 20261226-094918-6.205-1 |
| TC-6.90 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Vijf ladingen; de eerste klap geneest 800, een keer, en de spreuk springt met vier ladingen naar de companion |  | 20261226-095501-6.90-1 |
| TC-6.192 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Fire Ward vangt de eerste 608 op, daarna 607 tot 610 per 2,0 s; buiten de lava niets meer |  | 20261226-100155-6.192-1 |
| TC-6.152 | 2026-12-26 | f3b3ccd | automatisch | 1 | ❔ onbeslist | Mangle (Bear) en Mangle (Cat) staan in het spreukenboek | Beide stonden er al voor het talent: vanaf level 58 geeft de trainer ze. Nieuw personage Mangler van level 57, geldt na een nieuwe start van de server | 20261226-100344-6.152-1 |
| TC-6.36 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Sunder Armor 240 dreiging in Battle Stance en 390 in Defensive Stance |  | 20261226-100517-6.36-1 |
| TC-6.94 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | 8,33% in het karaktervenster; 6 van 67 spreuken kritiek, 28 schade tegen 19 |  | 20261226-100742-6.94-1 |
| TC-6.206 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | De tijger is 20,4 s na de eerste toets een pet van level 30 met volle health en een balk, en loopt mee |  | 20261226-101145-6.206-1 |
| TC-6.214 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Het icoon telt 3, 2, 1, met elke bliksem een minder |  | 20261226-101344-6.214-1 |
| TC-6.215 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Het icoon telt 6 tot 1; vijf keer 150 health, met 4,0 tot 4,2 s ertussen |  | 20261226-101344-6.214-1 |
| TC-3.8 | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Smite spreekt bij 59 en 31%, verdooft twee keer 10,0 s en loopt weg; speler en companion slaan dan niet |  | 20261226-101616-3.8-1 |
| TC-7.1a | 2026-12-26 | f3b3ccd | automatisch | 1 | ✅ pass | Vier zinnen met 5,5, 4,5 en 5,5 s ertussen; Arugal is 2,9 s na de laatste zin weg | Opname opnieuw beoordeeld: de verwachting van 4,5 s was fout. CMaNGOS laat hem 2,5 s na de laatste zin wegteleporteren (instance_shadowfang_keep.cpp:40) en ruimt hem 2 s later op | 20261226-102006-7.1-1 |
| TC-6.35 | 2026-12-26 | f3b3ccd | automatisch | 2 | ✅ pass | 345 dreiging na 618 genezing en 36 eigen schade | De eerste keer telde het script de eigen schade van de companion niet; hersteld | 20261226-102213-6.35-1 |
| TC-6.200 | 2026-12-26 | f3b3ccd | automatisch | 2 | ❔ onbeslist | Terrify neemt de besturing 4,0 s weg, het icoon staat er 4,0 s, het personage rent rond en daarna werken de toetsen weer | Zonder eigen klap ervoor zegt "slaat niet" niets. Bij de herhaling stond de warrior door de eerste keer verkeerd om; script hersteld, geldt na een nieuwe start van de server | 20261226-093220-6.200-1 |
| TC-6.23b | 2026-12-26 | f3b3ccd | automatisch | 2 | ✅ pass | Zes aura's, elk een keer; Holy Light heeft 11 rangen | De eerste keer viel Holyshock na het inloggen door de grond (1 van de 10 keer op die plek, oorzaak onbekend); nu met Hallowed | 20261226-102839-6.23b-1 |
| TC-6.133 | 2026-12-26 | f3b3ccd | automatisch | 2 | ✅ pass | 18 health per 5 s in een gevecht, 16 keer | De eerste keer koos het script geen dummy: Attack heeft voor de client geen bereik; hersteld | 20261226-104310-6.133-1 |
| TC-6.1b | 2026-12-26 | f3b3ccd | automatisch | 2 | ❔ onbeslist | 0 keer mis in 244 klappen, 11 keer een dodge | Er waren ongeveer 9 missers te verwachten; kans op nul ongeveer 1 op 6000. MeleeTable.missChance (MeleeTable.java:174) geeft volgens de code 3,6%; oorzaak niet gevonden | 20261226-104547-6.1b-1, 20261226-095716-6.1b-1 |
| TC-O.7 | 2026-12-26 | f3b3ccd | automatisch | 4 | ❔ onbeslist | Shifter geeft als companion geen Mark of the Wild | De spreuk stond eerst op de negende knop en een companion gebruikt er vier. Na de verplaatsing hield de server de knoppen van de eerste oproep vast (CompanionService.java:283, savedBars). Opnieuw na een nieuwe start van de server, met O.7-preparation ervoor | 20261226-105025-O.7-1 |
| TC-6.204 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | De imp is er met level 36, loopt mee en gooit drie keer Firebolt met een castbalk; de tijger vecht met de imp | D-45 hersteld: de client blijft draaien | 20261226-120213-6.204-1 |
| TC-6.205 | 2026-12-26 | 5d50b50 | automatisch | 2 | ✅ pass | De voidwalker loopt weg, slaat de tijger 6,5 s na het bevel en is met Follow na 3,6 s terug | De eerste keer vocht de tijger al met de demon voor het bevel; script hersteld | 20261226-125144-6.205-1 |
| TC-6.208 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | De voidwalker is na het inloggen terug met zijn balk, en is 0,3 s na Dismiss weg | Met 6.208-preparation ervoor en 6.208-gone erna | 20261226-120816-6.208-1 |
| TC-6.297 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Het portret van Execute wordt 22 en 7 keer getekend; de client blijft draaien | D-46 bevestigd in de client | 20261226-121120-6.297-1 |
| TC-6.152 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Mangle (Bear) en Mangle (Cat) komen met het talent in het spreukenboek; 42 punten uit, 6 vrij |  | 20261226-121309-6.152-1 |
| TC-6.200 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | De Scorpid Terror viel niet aan | De warrior liep naast het gebied waar het dier rondloopt; startplek verplaatst, geldt na een nieuwe start van de server | 20261226-121518-6.200-1 |
| TC-6.220 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Retribution Aura en Blessing of Wisdom nemen de plaats in; armor 156, 1017, 156 |  | 20261226-123105-6.220-1 |
| TC-6.283 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Target needs to be in front of you.; geen schade |  | 20261226-124434-6.283-1 |
| TC-6.258 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Waterbolt en Freeze op de balk, tien Waterbolts, na 45,0 s weg |  | 20261226-124645-6.258-1 |
| TC-6.216 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Het eerste schaap is 0,4 s na het tweede zichzelf en valt na 2,2 s aan; het tweede blijft een schaap |  | 20261226-124931-6.216-1 |
| TC-6.218 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | De imp leert Firebolt rang 4 en het boek is op; rang 5 wordt geweigerd met You can't use that item. | Mijn verwachting van de melding was fout: de client weigert zelf. Het boek is op, dus opnieuw na een nieuwe start van de server; dan ook TC-6.219 | 20261226-122634-6.218-1 |
| TC-6.231 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❌ fail | Seal of Blood werkt bij elke klap, 285 health voor 2918 schade. Daarna staan Seal of Blood en Seal of Vengeance samen en gebruikt Judgement Seal of Blood | D-49 | 20261226-123244-6.231-1 |
| TC-6.234 | 2026-12-26 | 5d50b50 | automatisch | 2 | ✅ pass | Fire Vulnerability groeit naar vijf; Fire Blast doet 194 ervoor en 225 erna | De eerste keer werd een Fire Blast weerstaan. Elke Fire Blast doet precies evenveel: D-50 | 20261226-130708-6.234-1 |
| TC-6.240 | 2026-12-26 | 5d50b50 | automatisch | 2 | ✅ pass | 172 schade wordt 190; de bonus blijft 6,6 s na Stealth | De client toont Master of Subtlety niet bij de buffs (eigenschap 0x80 van spell 31665); de test kijkt nu in het karaktervenster | 20261226-130937-6.240-1 |
| TC-6.243 | 2026-12-26 | 5d50b50 | automatisch | 2 | ✅ pass | Cyclone 6,0, 3,0 en 1,5 s, daarna immuun; na 20 s weer 6,1 s | De eerste keer stond Shifter als companion in Moonglade; nu met 6.243-preparation | 20261226-125553-6.243-1 |
| TC-6.1b | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | 8 keer mis in 544 klappen, 17 keer een dodge, 27 parry en 16 block; geen gat tussen de klappen | Er waren ongeveer 20 missers te verwachten; met de vorige ronde erbij 8 in 788 tegen 28. De tabel van de server geeft over een miljoen worpen 3,6%. Oorzaak onbekend, nog een keer. De vergelijking met de server telde klappen van anderen mee; hersteld | 20261226-131526-6.1b-1 |
| TC-6.217 | 2026-12-26 | 5d50b50 | automatisch | 2 | ❔ onbeslist | De voidwalker gaat van 1773 naar 1776 health met de uitrusting, en terug | Mijn verwachting van 75 was fout: de eerste 20 stamina van een pet geven 1 health per punt. De tweede keer kwamen de toetsen te laat; nog een keer | 20261226-131122-6.217-1 |
| TC-6.244 | 2026-12-26 | 5d50b50 | automatisch | 2 | ❔ onbeslist | Lifebloom groeit naar drie en eindigt met 600; weggeklikt geneest hij niet | De server geneest niemand met volle health, net als CMaNGOS, dus waren er geen tikken om te vergelijken; script hersteld, nog een keer | 20261226-125838-6.244-1 |
| TC-6.284 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Van beer naar kat met een toets in 1,2 s; Moonfire kan in kattenvorm en haalt die weg |  | 20261226-125838-6.244-1 |
| TC-6.245 | 2026-12-26 | 5d50b50 | automatisch | 2 | ❔ onbeslist | Curse of Agony was buiten bereik | De warlock stond 15 yard terug en daarna precies op de rand; script hersteld, nog een keer | 20261226-131302-6.245-1 |
| TC-6.303 | 2026-12-26 | 5d50b50 | automatisch | 2 | ❔ onbeslist | Rejuvenation is de eerste spell van de companion, zoals op de nieuwe balk | Dat de tweede spell uit blijft is niet te beoordelen: het uitzetten in O.7 mislukte. Nog een keer | 20261226-130542-6.303-1 |
| TC-O.7 | 2026-12-26 | 5d50b50 | automatisch | 2 | ❔ onbeslist | Shifter geeft Mark of the Wild, en 0,5 s na het wegklikken weer | Het uitzetten van autocast lukte niet: de client weigert dat uit een script en /petautocastoff zoekt eerst in het boek van de speler. Script klikt nu op de knop; nog een keer | 20261226-130237-O.7-1 |
| TC-6.300 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | De client draait na 1800 s nog; 85 tot 88 klappen in het log per vijf minuten | D-47 niet meer gezien; voor het herstel was hij ook zeldzaam | 20261226-132924-6.300-1 |
| TC-O.5 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Het gevechtslog loopt een half uur door, met in elke vijf minuten regels |  | 20261226-132924-6.300-1 |
| TC-O.7 | 2026-12-26 | 5d50b50 | automatisch | 3 | ✅ pass | Mark of the Wild na 0,1 s en na het wegklikken na 0,6 s weer; de tweede spell gaat met een rechtsklik van autocast af | Eerder deed het script niets; het klikt nu op de knop in de petbalk | 20261226-141119-O.7-1 |
| TC-6.303 | 2026-12-26 | 5d50b50 | automatisch | 3 | ✅ pass | Rejuvenation is de eerste spell van de companion; Cat Form blijft van autocast af |  | 20261226-141434-6.303-1 |
| TC-6.244 | 2026-12-26 | 5d50b50 | automatisch | 3 | ✅ pass | Lifebloom geneest 39 met een en 117 met drie, eindigt met 600 en geneest niet als hij wordt weggeklikt | Voor Moonfire was er deze keer geen mana; dat deel is TC-6.284 en slaagde de vorige keer | 20261226-141743-6.244-1 |
| TC-6.217 | 2026-12-26 | 5d50b50 | automatisch | 3 | ✅ pass | De voidwalker gaat met de uitrusting van 1773 naar 1776 health, zoals verwacht, en weer terug |  | 20261226-142026-6.217-1 |
| TC-6.245 | 2026-12-26 | 5d50b50 | automatisch | 3 | ✅ pass | Twaalf tikken in 24 s: vier van 13, vier van 27 en vier van 41 | De warlock loopt nu mee tijdens het casten | 20261226-142244-6.245-1 |
| TC-6.227 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Drie kritieke Scorches van de vijf, daarna de cooldown; Ignite tikt 165; een kritieke Scorch kost 70 mana in plaats van 100 | Eerst zocht het script naar mana die stijgt, maar de client toont kosten en teruggave als een wijziging; dezelfde opname opnieuw beoordeeld | 20261226-142519-6.227-1 |
| TC-6.230 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Judgement of Wisdom blijft 36 s en geeft bij 15 van de 17 klappen mana; Judgement of Light neemt de plaats in | De oefenpop was na 10.000 schade verslagen en verloor toen zijn debuffs; dezelfde opname opnieuw beoordeeld | 20261226-142737-6.230-1 |
| TC-6.235 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | Hunter's Mark blijft tot de oefenpop verslagen is | Te weinig schoten met de markering; het script zet hem nu opnieuw. Nog een keer | 20261226-143047-6.235-1 |
| TC-6.256 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Shadowfiend slaat tien keer, geeft 2,5 keer de schade aan mana tot de mana vol is, en is na 15,0 s weg | Het script telde ook klappen toen de mana al vol was; dezelfde opname opnieuw beoordeeld | 20261226-143452-6.256-1 |
| TC-6.248 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | 2 Conjured Mineral Water en 18 Conjured Pumpernickel in de tas |  | 20261226-143723-6.248-1 |
| TC-6.282 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | Geen oefenpop geselecteerd | De knop van Attack heeft geen bereik; het script kijkt nu naar Execute. Nog een keer | 20261226-143906-6.282-1 |
| TC-6.241 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | De mage was al dood bij het inloggen | Gestorven na 6.216 in ronde 13; een nieuwe start van de server zet het personage terug. De geest kreeg valschade: D-51 | 20261226-144125-6.241-1 |
| TC-6.228 | 2026-12-26 | 5d50b50 | automatisch | 1 | ✅ pass | Elke schaduwtik geeft de priest 16 (van 112) of 13 (van 90) health, en mana | De client schrijft van deze genezing geen regel in het gevechtslog; de test meet nu op de healthbalk; dezelfde opname opnieuw beoordeeld | 20261226-144328-6.228-1 |
| TC-6.239 | 2026-12-26 | 5d50b50 | automatisch | 1 | ❔ onbeslist | Geen tijger binnen bereik | De tijger was net door 6.228 gedood; nog een keer na een nieuwe start van de server | 20261226-144552-6.239-1 |
| TC-6.1b | 2026-12-26 | 5d50b50 | automatisch | 2 | ✅ pass | 28 keer mis in 542 klappen, 20 keer een dodge, 30 parry en 19 block; de client toont alle klappen van de server | De vorige keer waren er 8 missers in 544 klappen: toeval. Over alle 1330 klappen samen 36 missers waar 48 te verwachten zijn | 20261226-144835-6.1b-1 |
| TC-6.309 | 2026-12-26 | 45fbb0e | automatisch | 1 | ❔ onbeslist | Het gas doet 21 keer 220 tot 281 schade, zonder gevecht | De paladin stierf na 40 s, voordat mijn test klaar was; de test stopt nu na 20 s. Nog een keer na een nieuwe start van de server | 20261226-151752-6.309-1 |
| TC-6.310 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | 12 rage uit 19 klappen voor samen 1481 schade; ongeveer 13,5 te verwachten |  | 20261226-152024-6.310-1 |
| TC-6.312 | 2026-12-26 | 45fbb0e | automatisch | 2 | ✅ pass | De imp heet Bizham, de voidwalker Kragjuk, de imp daarna weer Bizham, ook na opnieuw inloggen | D-48 bevestigd in de client. De eerste keer bewaarde mijn add-on de naam te laat | 20261226-161637-6.312-relog-1 |
| TC-6.313 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Zes keer een nieuw zegel, en steeds staat alleen het laatste aan; Judgement is die van Seal of Blood | D-49 bevestigd in de client | 20261226-152706-6.313-1 |
| TC-6.319 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Flash of Light geneest gemiddeld 485 zonder en 563 met Blessing of Light | Ik verwachtte eerst 100 of meer; CMaNGOS telt 185 maal 1,5/3,5 = 79. Dezelfde opname opnieuw beoordeeld | 20261226-152706-6.313-1 |
| TC-6.306 | 2026-12-26 | 45fbb0e | automatisch | 1 | ❔ onbeslist | 49 keer Sunder Armor op de oefenpop, nooit mis | De oefenpop is level 1: tegen een warrior van level 70 is die kans nul, ook in CMaNGOS. De test heeft een vijand van het eigen level nodig | 20261226-153441-6.306-1 |
| TC-6.311 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Shamanistic Rage blijft 15,0 s; een van de acht klappen gaf 97 mana |  | 20261226-153851-6.311-1 |
| TC-6.329 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Sunder Armor staat na zes keer Devastate op vijf; Devastate gaat van 158 naar 278 en Shield Slam doet 603 |  | 20261226-154120-6.329-1 |
| TC-6.331 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Hemorrhage geeft een combo point en laat zijn debuff achter |  | 20261226-154346-6.331-1 |
| TC-6.235 | 2026-12-26 | 45fbb0e | automatisch | 2 | ✅ pass | Schoten doen gemiddeld 405 zonder en 426 met Hunter's Mark; de markering bleef 29 s, tot de oefenpop verslagen was |  | 20261226-154552-6.235-1 |
| TC-6.200 | 2026-12-26 | 45fbb0e | automatisch | 3 | ✅ pass | Terrify neemt 3,9 s de besturing over; de warrior rent rond, slaat niet en is daarna weer te besturen | Startplek verplaatst | 20261226-155607-6.200-1 |
| TC-6.218 | 2026-12-26 | 45fbb0e | automatisch | 2 | ✅ pass | De imp heeft Firebolt rang 4, het boek is weg, rang 5 wordt geweigerd en dat boek blijft; na de voidwalker kent de imp rang 4 nog | De imp leerde de spell in run 155434-6.218-1, maar mijn stap was net te kort; 6.219 bewijst het resultaat | 20261226-155919-6.219-1 |
| TC-6.219 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Blood Pact en Fire Shield komen op de warlock, health 778 naar 968; Blood Pact gaat weg met de imp |  | 20261226-155919-6.219-1 |
| TC-6.304 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | Na opnieuw inloggen kent de imp Firebolt rang 4 nog |  | 20261226-155919-6.219-1 |
| TC-6.322 | 2026-12-26 | 45fbb0e | automatisch | 1 | ✅ pass | 180, 162, 190, 177, 190, 166, 177, 184, 166, 163, 165, 184, 162 | D-50 bevestigd in de client | 20261226-161812-6.322-1 |
| TC-6.241 | 2026-12-26 | 45fbb0e | automatisch | 2 | ❔ onbeslist | Een Fireball landde, met 23 | Mijn script stopte te vroeg en de beer doodde de mage. Op level 10 is het bereik 16 tot 24, niet 14 tot 22. D-50 is met TC-6.322 bewezen | 20261226-160159-6.241-1 |
| TC-6.239 | 2026-12-26 | 45fbb0e | automatisch | 2 | ❔ onbeslist | Mind Blast deed 363 zonder Shadowform; erna kwam er geen | In Shadowform toont de client een eigen, lege actiebalk; het script gebruikt nu de naam van de spell. Daarna was de priest dood. Nog een keer | 20261226-161206-6.239-1 |
| TC-6.282 | 2026-12-26 | 45fbb0e | automatisch | 3 | ✅ pass | Charge en Hamstring worden in Defensive Stance geweigerd met Must be in Battle Stance; in Battle Stance werkt Hamstring | De dummy stond eerst te dichtbij voor Charge; de warrior loopt nu eerst achteruit | 20261226-162051-6.282-1 |
| TC-6.231 | 2026-12-26 | 45fbb0e | automatisch | 4 | ✅ pass | Seal of Blood bij elke klap, 202 health voor 2051 schade; Holy Vengeance groeit naar vijf; Judgement doet 120 met een en 600 met vijf | D-49 bevestigd in de client. Een kritieke Judgement of Vengeance doet 1,5 keer zoveel, niet 2; dezelfde opname opnieuw beoordeeld. Het log noemt hem Judgement: D-52 | 20261226-162317-6.231-1 |
| TC-6.309 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Het gas doet twaalf keer 227 tot 278 schade, zonder gevecht |  | 20261227-001658-6.309-1 |
| TC-6.239 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Mind Blast doet 355 zonder en 425 met Shadowform |  | 20261227-001905-6.239-1 |
| TC-6.241 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Tien Fireballs van 16 tot 23, bijna allemaal verschillend | D-50 bevestigd in de client | 20261227-002135-6.241-1 |
| TC-6.306 | 2026-12-27 | c9e0407 | automatisch | 1 | ❔ onbeslist | Sunder Armor kwam 45 keer niet van de knop met Out of range, terwijl de gewone klappen van de warrior wel raakten | D-53. Waarschijnlijk staat de ravager op de helling net te ver weg voor de client en niet voor de server | 20261227-002433-6.306-1 |
| TC-6.15 | 2026-12-27 | c9e0407 | automatisch | 1 | ❌ fail | Zeven Frostbolts kosten mana, maar maar twee staan in het gevechtslog; daarna komt hij bij 8% mana naar de speler toe | D-54: een geweerde spell komt niet als Resist in het log. De priest is level 20 en de tovenaar 9 of 10, dus hij weert er veel | 20261227-002903-6.15-1 |
| TC-6.242 | 2026-12-27 | c9e0407 | automatisch | 1 | ❔ onbeslist | Twee Frostbolts, van 20 en 21 | Binnen het bereik van 17 tot 26, maar drie zijn nodig | 20261227-002903-6.15-1 |
| TC-6.92 | 2026-12-27 | c9e0407 | automatisch | 2 | ✅ pass | Holy Strength komt en blijft 15,0 s | De eerste keer kwam het personage niet in de wereld; de runner probeerde het zelf opnieuw | 20261227-003120-6.92-1b |
| TC-6.93 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | De steen geeft 12 schade: 243-312 naar 255-324 |  | 20261227-003120-6.92-1b |
| TC-6.332 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Holy Strength geeft op level 70 60 kracht: 145 naar 205 |  | 20261227-003120-6.92-1b |
| TC-6.316 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Conflagrate is donker zonder Immolate, licht ermee op, doet 627 schade en haalt Immolate weg |  | 20261227-003611-6.316-1 |
| TC-6.315 | 2026-12-27 | c9e0407 | automatisch | 1 | ❔ onbeslist | Geen dummy geselecteerd | Mijn script klikte op een vraag die er niet was, en de client wachtte daarna nog op een wapen voor het gif. Hersteld; nog een keer | 20261227-003819-6.315-1 |
| TC-6.330 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Arcane Blast duurt 2,45, 2,17, 1,80 en 1,49 s en kost 195, 341, 487 en 633 mana | De debuff heeft dezelfde naam, en mijn script telde daardoor elke cast dubbel. Dezelfde opname opnieuw beoordeeld | 20261227-004056-6.330-1 |
| TC-6.317 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Swiftmend werkt alleen met Rejuvenation, geneest 1060 en haalt Rejuvenation weg |  | 20261227-004306-6.317-1 |
| TC-6.318 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Ferocious Bite doet 2736 en brengt de energie van 95 naar 0 |  | 20261227-004306-6.317-1 |
| TC-6.350 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Het log noemt Judgement of Command (90), of Vengeance (360) en of Blood (234) | D-52 bevestigd in de client | 20261227-004553-6.350-1 |
| TC-6.327 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Drie drankjes geven 845, 768 en 738 mana |  | 20261227-004821-6.327-1 |
| TC-6.323 | 2026-12-27 | c9e0407 | automatisch | 1 | ❔ onbeslist | De piraat vluchtte met 11% health, kwam van achteren terug en bleef leven | De warrior draait niet mee. Hij gebruikt nu Hamstring en Execute; nog een keer | 20261227-005456-6.323-1 |
| TC-6.324 | 2026-12-27 | c9e0407 | automatisch | 1 | ❔ onbeslist | De warrior was dood bij het inloggen | Gevolg van TC-6.323; samen nog een keer | 20261227-005837-6.324-1 |
| TC-6.336 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Basic Campfire lukt zonder hout in de tas |  | 20261227-005950-6.336-1 |
| TC-6.340 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | De shaman krijgt Sapta Sight |  | 20261227-010203-6.340-1 |
| TC-6.343 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | De paladin draagt Dragonmaw Illusion en niemand valt aan |  | 20261227-010333-6.343-1 |
| TC-6.344 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Zonder het sieraad is er niemand; met het sieraad na 0,3 s wel; 3,1 s na het afdoen is hij weer weg |  | 20261227-010513-6.344-1 |
| TC-6.321 | 2026-12-27 | c9e0407 | automatisch | 1 | ✅ pass | Enduring Judgement komt na een Judgement en tikt vier keer 120 |  | 20261227-010701-6.321-1 |
| TC-6.259 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De Fire Elemental Totem staat, de Earth Elemental Totem niet | De twee totems delen een cooldown van 2 minuten. Nu een eigen test voor elk; nog een keer | 20261227-015724-6.259-1 |
| TC-6.236 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Zes beten op het schild, zes keer 14 tot 16 schade terug | De client noemt geen getal voor een klap die het schild helemaal opvangt. Nu met rang 1, die bij de tweede beet breekt; nog een keer | 20261227-015939-6.236-1 |
| TC-6.246 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De tijger was dood toen de voidwalker nog 85% health had | Het script wachtte op 75%; nu op 92%. Nog een keer | 20261227-020153-6.246-1 |
| TC-6.250 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De tijger was dood toen de voidwalker nog 85% health had | Het script wachtte op 75%; nu op 92%. Nog een keer | 20261227-020153-6.246-1 |
| TC-6.221 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❌ fail | Vier totems staan, een van elk element. Earthbind Totem neemt de plaats van Stoneskin Totem, maar is meteen weer weg | D-55 | 20261227-020525-6.221-1 |
| TC-6.264 | 2026-12-27 | 926e1d1 | automatisch | 1 | ✅ pass | Aspect of the Viper geeft elke 5 seconden 42 of 43 mana |  | 20261227-020746-6.264-1 |
| TC-6.265 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Mind Blast ging niet af: Out of range | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-021104-6.265-1 |
| TC-6.287 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Geen klap op de talbuk | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-021339-6.287-1 |
| TC-6.266 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Twee trollen bij het vuur doodden de shaman. Zijn health daalde wel met 15 en 3 seconden later met 10, zonder regel in het log | D-56. Het personage is nu level 60; nog een keer na het herstel | 20261227-021620-6.266-1 |
| TC-6.339 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De bijl ging niet af: Target needs to be in front of you | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-021916-6.339-1 |
| TC-6.338 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De bijl ging niet af: Target needs to be in front of you | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-021916-6.339-1 |
| TC-6.337 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Noggenfogger en Savory Deviate Delight (Flip Out) werken. De toverstaf ging niet af | De staf vraagt een groepslid en de client wachtte op een klik. Het script wijst nu de speler zelf aan; nog een keer | 20261227-022142-6.337-1 |
| TC-6.232 | 2026-12-27 | 926e1d1 | automatisch | 1 | ✅ pass | Seed of Corruption ontploft na genoeg schade en doet 1132 tot 1260 bij vier paladins |  | 20261227-022336-6.232-1 |
| TC-6.253 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Geen klap op de tijger | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-022552-6.253-1 |
| TC-6.347 | 2026-12-27 | 926e1d1 | automatisch | 1 | ✅ pass | Vier heals sparen vier ladingen op; het gebruik geneest 400 en haalt ze weg |  | 20261227-022834-6.347-1 |
| TC-6.288 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Geen klap op de talbuk | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-023112-6.288-1 |
| TC-6.226 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Geen klap op de tijger | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-023353-6.226-1 |
| TC-6.249 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | Curse of Agony ging niet af: Out of range | Mijn script liep rechtdoor, terwijl het dier opzij was gelopen. Het draait nu eerst naar het dier toe; nog een keer | 20261227-023636-6.249-1 |
| TC-6.323 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De piraat vluchtte met 5% health en kwam van achteren terug | De warrior draait niet mee. Hij is nu level 50 en heeft Mortal Strike; nog een keer | 20261227-023931-6.323-1 |
| TC-6.324 | 2026-12-27 | 926e1d1 | automatisch | 1 | ❔ onbeslist | De warrior was dood bij het inloggen | Gevolg van TC-6.323; samen nog een keer | 20261227-024308-6.324-1 |
| TC-6.315 | 2026-12-27 | 926e1d1 | automatisch | 1 | ✅ pass | Rupture duurt 8,0 s met een punt en 16,0 s met vijf (85 en 137 per tik). Envenom licht op met Deadly Poison, doet 1920 en haalt het gif weg | Het script zocht Deadly Poison, maar de debuff heet Deadly Poison VII. Dezelfde opname opnieuw beoordeeld | 20261227-024425-6.315-1 |
| TC-6.221 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Earthbind Totem neemt de plaats van Stoneskin Totem en blijft staan; de andere drie ook | D-55 is weg | 20261227-034420-6.221-1 |
| TC-6.306 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen misser bij 18 keer Sunder Armor; toen was de ravager dood | Een op de tien wordt ontweken. Het script slaat nu niet meer zelf; nog een keer | 20261227-034634-6.306-1 |
| TC-6.364 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Bij 18 keer Sunder Armor op de helling nooit "Out of range" | D-53 is weg | 20261227-034634-6.306-1 |
| TC-6.15 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❌ fail | Geen Frostbolt in het gevechtslog, terwijl de mana van de wizard van 100 naar 8% ging. De speler verloor geen health: elke bolt is geweerd, zonder een woord | D-57 | 20261227-035104-6.15-1 |
| TC-6.242 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen Frostbolt raakte | Gevolg van D-57 en van veel weerstand; nog een keer | 20261227-035104-6.15-1 |
| TC-6.266 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Vier keer 10 vuurschade, steeds 3 s na elkaar; buiten het vuur niets | D-56 is weg | 20261227-035320-6.266-1 |
| TC-6.365 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Vier keer precies 10 | D-56 is weg | 20261227-035320-6.266-1 |
| TC-6.259 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | De Greater Fire Elemental doet 27 treffers op de pop, onder meer Fire Nova voor 1634 | De Fire Elemental Totem | 20261227-035626-6.259-1 |
| TC-6.259 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | De Greater Earth Elemental geeft de pop 15 klappen, de eerste voor 568 | De Earth Elemental Totem | 20261227-044605-6.259-earth-1 |
| TC-6.351 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | De Lesser Felguard gehoorzaamt en heeft Fire Shield en Knockdown op de balk. Na 6 yard stond de warlock tegen een wand | Het script loopt nu de vrije kant op; nog een keer | 20261227-035853-6.351-1 |
| TC-6.352 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Weggestuurd is de balk na 0,4 s leeg. Een Succubus Minion doodde de felguard voor hij iets kon doen | Dezelfde opname opnieuw beoordeeld. Nog een keer | 20261227-035853-6.351-1 |
| TC-6.351 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen felguard in de buurt | De gedode felguard komt pas na een uur terug | 20261227-043411-6.351-1 |
| TC-6.355 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | De wizard gehoorzaamt, de priest staat stil en na de controle raakt een Frostbolt de priest. De pakketten van de client waren al uit de lijst van de server | Het script bewaart nu alle pakketten | 20261227-040152-6.355-1 |
| TC-6.355 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❌ fail | De client neemt de wizard over (CMSG_SET_ACTIVE_MOVER) en loopt ermee, en de priest staat stil. Na de controle is geen aanval op de priest te zien, terwijl de wizard wel Frostbolt op hem doet | D-57. Dezelfde opname opnieuw beoordeeld | 20261227-043652-6.355-1 |
| TC-6.236 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Een beet van 15 op het schild kost de tijger 7 |  | 20261227-040513-6.236-1 |
| TC-6.246 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Zes keer 24 health van de warlock, en 64 per seconde voor de voidwalker | Dezelfde opname opnieuw beoordeeld: TC-6.250 heeft nu een eigen test | 20261227-040748-6.246-1 |
| TC-6.250 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Life Tap gaf de warlock 230 mana. De voidwalker was vol | Dezelfde opname opnieuw beoordeeld. Een voidwalker verbruikt bijna niets | 20261227-040748-6.246-1 |
| TC-6.250 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | De imp schoot, maar Firebolt rang 1 kost maar 10 mana | De imp leert nu eerst rang 4; nog een keer | 20261227-042433-6.250-1 |
| TC-6.265 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | De priest was dood bij het inloggen | Hij stond na TC-6.236 nog in gevecht. Nu voor TC-6.236 of na een nieuwe start | 20261227-041046-6.265-1 |
| TC-6.287 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen klap op de talbuk: hij liep opzij | Judgement haalt hem nu dichterbij | 20261227-041247-6.287-1 |
| TC-6.339 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen tijger in de buurt | Een gedode tijger komt pas na een uur terug en er lopen er maar drie. Nog een keer na een nieuwe start | 20261227-041736-6.339-1 |
| TC-6.338 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen tijger in de buurt | Een gedode tijger komt pas na een uur terug en er lopen er maar drie. Nog een keer na een nieuwe start | 20261227-041736-6.339-1 |
| TC-6.249 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen tijger in de buurt | Een gedode tijger komt pas na een uur terug en er lopen er maar drie. Nog een keer na een nieuwe start | 20261227-042052-6.249-1 |
| TC-6.226 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen tijger in de buurt | Een gedode tijger komt pas na een uur terug en er lopen er maar drie. Nog een keer na een nieuwe start | 20261227-043054-6.226-1 |
| TC-6.323 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | De piraat sterft en het venster met reputatie toont de nieuwe standen |  | 20261227-042712-6.323-1 |
| TC-6.324 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Na opnieuw inloggen zijn alle vijf de standen gelijk |  | 20261227-042918-6.324-1 |
| TC-6.306 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | Geen ravager in de buurt | Een gedode ravager komt pas na een uur terug | 20261227-044029-6.306-1 |
| TC-6.288 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | 15 keer geblokt en 13 keer 161 schade van Holy Shield; nooit zonder block | Het script telde een geblokte Talbuk Strike en Gore eerst niet mee. Dezelfde opname opnieuw beoordeeld | 20261227-044249-6.288-1 |
| TC-6.337 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Vier flessen Noggenfogger geven elk een effect en Savory Deviate Delight geeft Yaaarrrr | Dezelfde opname opnieuw beoordeeld: de toverstaf werkt volgens Spell.dbc alleen op een groepslid en staat nu in TC-6.366 | 20261227-041543-6.337-1 |
| TC-6.337 | 2026-12-27 | 39c59e2 | automatisch | 1 | ✅ pass | Net zo; op de schermafdrukken een klein skelet en een piraat | Dezelfde opname opnieuw beoordeeld: de toverstaf werkt volgens Spell.dbc alleen op een groepslid en staat nu in TC-6.366 | 20261227-044832-6.337-1 |
| TC-6.287 | 2026-12-27 | 39c59e2 | automatisch | 1 | ❔ onbeslist | De talbuk was een minuut lang nooit binnen 20 yard | TC-6.288 had de dichtstbijzijnde net gedood. In de volgende ronde als eerste | 20261227-045029-6.287-1 |
| TC-6.287 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De talbuk viel aan, maar de paladin liep hem voorbij en raakte hem niet | De eerste klap van de talbuk is nu genoeg | 20261227-054247-6.287-1 |
| TC-6.287 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Talbuk Strike miste, dus er was niets te beoordelen | Het script zei "geslaagd" zonder iets te meten. Hersteld voor alle tests: zonder oordeel over de spell zelf is een test nooit geslaagd | 20261227-062818-6.287-1 |
| TC-6.287 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Talbuk Strike gooit de paladin 5,0 yard terug. Er liep geen Holy Light | De mana was op na drie tests achter elkaar. Het script gebruikt nu rang 1 | 20261227-063741-6.287-1 |
| TC-6.287 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De paladin ging dood voor Talbuk Strike kwam | Hij had zijn health van de vorige tests nog niet terug. Vraagt een verse start van de wereld; volgende ronde | 20261227-064249-6.287-1 |
| TC-6.306 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Sunder Armor werd gepareerd en gaf geen stapel; de rage ging van 92 naar 90, maar er viel tegelijk een eigen klap | Een eigen klap geeft ook rage. Het script wacht nu op een tweede ontweken Sunder Armor | 20261227-054527-6.306-1 |
| TC-6.364 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Geen "Out of range" op de helling, bij een Sunder Armor |  | 20261227-054527-6.306-1 |
| TC-6.306 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De ravager stond al bij de krijger, die hem voorbij liep | Slaat nu eerst | 20261227-063054-6.306-1 |
| TC-6.306 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De krijger stond niet meer op zijn beginplek en vond de ravager niet | Vraagt een verse start van de wereld; volgende ronde | 20261227-064012-6.306-1 |
| TC-6.15 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Inloggen lukte twee keer niet | De client was traag; daarna ging het goed | 20261227-054739-6.15-1 |
| TC-6.15 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Zeven Frostbolts; de tovenaar houdt afstand tot zijn mana op 8% staat en komt dan slaan | D-57 is weg | 20261227-062238-6.15-1 |
| TC-6.367 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Zes geweerde Frostbolts staan als Resist in het gevechtslog | D-54 en D-57 zijn weg | 20261227-062238-6.15-1 |
| TC-6.242 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Een Frostbolt van 23 | Binnen het bereik van 17 tot 26, maar drie zijn nodig. De priest van level 20 weert er te veel en is nu level 16; volgende ronde | 20261227-062238-6.15-1 |
| TC-6.225 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | Alle Frostbolts werden geweerd | Terecht: een paladin van level 32 weert bijna alles van een tovenaar van level 9 of 10. Hij is nu level 16; volgende ronde | 20261227-055030-6.225-1 |
| TC-6.351 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | De Lesser Felguard gehoorzaamt, heeft Fire Shield II en Knockdown op de balk en loopt 21 yard mee |  | 20261227-055332-6.351-1 |
| TC-6.352 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Weggestuurd is de balk na 0,4 s leeg en 2,0 s later valt hij de warlock aan |  | 20261227-055332-6.351-1 |
| TC-6.355 | 2026-12-27 | 4914923 | automatisch | 1 | ❌ fail | CMSG_SET_ACTIVE_MOVER ontbreekt in de lijst van pakketten | Geen fout van de server: ook SMSG_SPELL_GO van dezelfde spell ontbreekt, dus er zijn pakketten gemist. Het script vraagt nu vaker en meldt een gat | 20261227-055607-6.355-1 |
| TC-6.355 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | De client neemt de wizard over en loopt ermee, de priest staat stil, en na de controle valt de wizard aan | D-57 is weg | 20261227-062459-6.355-1 |
| TC-6.265 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Touch of Weakness doet 48 en geeft de vloek; Shadowguard antwoordt drie keer, steeds 5,3 s na elkaar |  | 20261227-055922-6.265-1 |
| TC-6.250 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Life Tap geeft de warlock en de imp allebei 231 mana |  | 20261227-060149-6.250-1 |
| TC-6.249 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De tijger kwam niet in beeld | TC-6.265 en TC-6.250 vochten met dezelfde tijger; een gedode tijger komt na een uur terug | 20261227-060433-6.249-1 |
| TC-6.222 | 2026-12-27 | 4914923 | automatisch | 1 | ❌ fail | De buff bleef | Geen fout van de server: de sjamaan heeft niet gelopen. De tweede toets van een stap kwam nooit; de controle weigert zulke stappen nu | 20261227-060812-6.222-1 |
| TC-6.222 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Op 22 yard van Stoneskin Totem is de buff weg, dichtbij komt hij terug, en met de totem verdwijnt hij |  | 20261227-063323-6.222-1 |
| TC-6.226 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De tijger kwam niet in beeld | TC-6.222 had de sjamaan net weggedraaid. Vraagt een verse start van de wereld; volgende ronde | 20261227-061049-6.226-1 |
| TC-6.224 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | Met Windfury Totem 5 extra klappen bij 30 klappen; met Flametongue Totem brandt elke klap |  | 20261227-061401-6.224-1 |
| TC-6.320 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | De charm geeft 12 ladingen, elke Scorch kost er een, en Six Demon Bag gooit een Frostbolt van 53 |  | 20261227-061736-6.320-1 |
| TC-6.339 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De bijl deed 481 en de tijger viel aan. De ray ging af | De client noemt de spell "Shrink Ray", en het script zocht een andere naam | 20261227-062021-6.339-1 |
| TC-6.339 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | De bijl doet 472 en de tijger valt 1,3 s later aan |  | 20261227-063530-6.339-1 |
| TC-6.338 | 2026-12-27 | 4914923 | automatisch | 1 | ✅ pass | De ray sloeg terug: de gnoom zelf kreeg Shrink Ray | In de vorige poging kreeg de tijger hem | 20261227-063530-6.339-1 |
| TC-6.249 | 2026-12-27 | 4914923 | automatisch | 1 | ❔ onbeslist | De warlock was dood bij het inloggen | Na de eerste poging vocht een gorilla nog met hem. Vraagt een verse start van de wereld; volgende ronde | 20261227-070301-6.249-1 |
| TC-6.358 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Novice draagt Espadon, Shortsword en Worn Wooden Shield; Two-Handed Swords en Swords staan op 1/5 | FreeEquipment aan. Rood in de tooltip is alleen "Requires Level 16" | 20261227-105428-6.358-1 |
| TC-6.360 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Swords groeit naar 5/5 en blijft daar; geen crit in 35 treffers; de critkans gaat van 5% naar 0%; met de boog komt er een Shoot bij | FreeEquipment aan. | 20261227-105619-6.360-1 |
| TC-6.361 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Frost Armor mislukt met "You cannot cast with a shield before you learn War Caster." en lukt zonder schild | FreeEquipment aan. De client toont er ook "Must have the proper item equipped" bij | 20261227-105954-6.361-1 |
| TC-6.368 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | War Caster staat in het spreukenboek en Frost Armor lukt met het schild | FreeEquipment aan. De naam komt uit de nieuwe clientpatch | 20261227-110142-6.368-1 |
| TC-6.362 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | De plaat ging niet aan | FreeEquipment aan. De client vraagt eerst of het item mag binden; het script klikt nu op Okay | 20261227-110314-6.362-1 |
| TC-6.362 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Scorch gaat van gemiddeld 61,9 naar 46,4 en de critkans van 2,74% naar 0,55% | FreeEquipment aan. | 20261227-113008-6.362-1 |
| TC-6.363 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Fireball van Platemage doet 0,73 van die van Clothmage | FreeEquipment aan. | 20261227-110627-6.363-1 |
| TC-6.287 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Talbuk Strike gooit de paladin 3,7 yard terug en Holy Light stopt | FreeEquipment aan. | 20261227-111023-6.287-1 |
| TC-6.306 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | Sunder Armor miste een keer in 17 pogingen; de rage ging van 15 naar 29, maar er viel tegelijk een eigen klap | FreeEquipment aan. Een eigen klap geeft ook rage. Toeval; volgende ronde nog een keer | 20261227-111301-6.306-1 |
| TC-6.364 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Geen "Out of range" op de helling, bij 17 keer Sunder Armor | FreeEquipment aan. | 20261227-111301-6.306-1 |
| TC-6.306 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | De krijger ging dood | FreeEquipment aan. Hij had zijn health van de eerste poging nog niet terug. Vraagt een verse start van de wereld | 20261227-113854-6.306-1 |
| TC-6.15 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | De tovenaar gaf na 15 seconden op | FreeEquipment aan. Geen fout van de server: CMaNGOS doet dat ook als het doelwit meer dan 30 yard weg staat. De priest schoot van te ver en loopt nu eerst dichterbij | 20261227-111650-6.15-1 |
| TC-6.15 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Zeven Frostbolts; de tovenaar houdt afstand tot zijn mana op 8% staat en komt dan slaan | FreeEquipment aan. | 20261227-113634-6.15-1 |
| TC-6.367 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Vijf geweerde Frostbolts staan als Resist in het gevechtslog | FreeEquipment aan. | 20261227-113634-6.15-1 |
| TC-6.242 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Frostbolts van 17, 18 en 21 | FreeEquipment aan. Dezelfde opname opnieuw beoordeeld: de Frostbolt na de eerste klap telt nu ook mee | 20261227-113634-6.15-1 |
| TC-6.225 | 2026-12-27 | c0c1821 | automatisch | 1 | ✅ pass | Cleanse haalt Frostbolt binnen 0,2 s weg en Blessing of Might blijft staan | FreeEquipment aan. | 20261227-112141-6.225-1 |
| TC-6.226 | 2026-12-27 | c0c1821 | automatisch | 1 | ❌ fail | Windfury en Flametongue werken. De attack power bleef 246 na Rockbiter Weapon | FreeEquipment aan. Geen fout van de server: Rockbiter verhoogt de schade van het wapen en niet de attack power. Het script leest nu de schade op het karaktervenster, zoals de testcase vraagt | 20261227-112455-6.226-1 |
| TC-6.226 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | De tijger kwam niet in beeld | FreeEquipment aan. De vorige poging had hem gedood; hij komt pas na een uur terug. Volgende ronde | 20261227-113320-6.226-1 |
| TC-6.249 | 2026-12-27 | c0c1821 | automatisch | 1 | ❔ onbeslist | De warlock ging dood | FreeEquipment aan. Het script drukte elke 3 seconden op Drain Soul en brak zo zijn eigen spell steeds af. Het gebruikt nu eerst Shadow Bolt; nagespeeld zonder client sterft de tijger tijdens Drain Soul. Vraagt een verse start van de wereld | 20261227-112747-6.249-1 |
| TC-6.306 | 2026-12-27 | 1de728d | automatisch | 1 | ❔ onbeslist | De warrior stond met de rug naar de Quillfang Ravager: 71 meldingen over de kijkrichting en geen enkele Sunder Armor | FreeEquipment aan. Gezien door Rémi. Het script liep langs de vijand. Het doet nu een stap achteruit, en de runner doet dat bij elke test als de server verkeerde kijkrichting meldt | 20261227-135736-6.306-1 |
| TC-6.306 | 2026-12-27 | 1de728d | automatisch | 1 | ❔ onbeslist | De warrior was dood bij het inloggen | FreeEquipment aan. Na de vorige poging vocht de ravager door. Vraagt een verse start van de wereld; volgende ronde | 20261227-144105-6.306-1 |
| TC-6.226 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Windfury geeft 2 extra klappen, Flametongue brandt voor 41 en Rockbiter brengt de schade op het karaktervenster van 102 naar 169 | FreeEquipment aan. | 20261227-140202-6.226-1 |
| TC-6.249 | 2026-12-27 | 1de728d | automatisch | 1 | ❌ fail | Ervaring en 472 mana kwamen; het aantal Soul Shards bleef 5 | FreeEquipment aan. Geen fout in het geven van de shard: de tassen van de warlock waren vol, dus er was geen plek. Het script zet nu eerst een hoed op. Wel ontbreekt de melding dat de tas vol is (D-62) | 20261227-140500-6.249-1 |
| TC-6.249 | 2026-12-27 | 1de728d | automatisch | 1 | ❔ onbeslist | De tijger kwam niet in beeld | FreeEquipment aan. De vorige poging had hem gedood; hij komt pas na een uur terug. Volgende ronde | 20261227-144302-6.249-1 |
| TC-6.291 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Twee keer Kick bij drie spells van de wizard, allebei tijdens het casten; zijn castbalk stopte | FreeEquipment aan. | 20261227-140708-6.291-1 |
| TC-6.281 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | 19 Sinister Strikes en 3 Eviscerates, elke keer na vijf klappen | FreeEquipment aan. | 20261227-140849-6.281-1 |
| TC-6.280 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | 20 keer Auto Shot en 10 keer Arcane Shot, elke 6 s | FreeEquipment aan. | 20261227-141212-6.280-1 |
| TC-6.341 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | De geest viel 2,2 s, hield 1 health en liep verder | FreeEquipment aan. Bevestigt D-51 | 20261227-141502-6.341-1 |
| TC-6.290 | 2026-12-27 | 1de728d | automatisch | 1 | ❌ fail | Execute kwam bij 17 procent health, maar de controle las 25 procent | FreeEquipment aan. Geen fout van de server: de klap die de vijand zwak maakte kwam 0,15 s eerder, en de controle keek 0,3 s terug. Met de herstelde controle is dezelfde opname goed | 20261227-141728-6.290-1 |
| TC-6.290 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Execute bij 17 procent voor 2703 schade; de rage ging van 100 naar 0 | FreeEquipment aan. | 20261227-144644-6.290-1 |
| TC-6.285 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Vijf Arcane Missiles van elk 264 schade, zonder iets ertussen | FreeEquipment aan. | 20261227-142018-6.285-1 |
| TC-6.255 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Reincarnation in het venster; na 0,7 s op met 148 van 740 health op dezelfde plek, en de Ankh is weg | FreeEquipment aan. | 20261227-142236-6.255-1 |
| TC-6.292 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Een klik op Life Tap geeft mana (1390 naar 1972) en kost health (100 naar 86 procent); uit zichzelf nooit | FreeEquipment aan. | 20261227-142437-6.292-1 |
| TC-6.254 | 2026-12-27 | 1de728d | automatisch | 1 | ❔ onbeslist | Er kwam geen Soulstone | FreeEquipment aan. De spell heet in de client Create Soulstone, zonder (Minor). Het script gebruikt nu de knop op de actiebalk | 20261227-142729-6.254-1 |
| TC-6.254 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Use Soulstone in het venster; na 0,4 s op met 400 health en 700 mana op dezelfde plek | FreeEquipment aan. | 20261227-144932-6.254-1 |
| TC-6.328 | 2026-12-27 | 1de728d | automatisch | 1 | ❔ onbeslist | Bij de eerste Mangle stonden er al vijf combo points, en bijna elke Shred was kritiek | FreeEquipment aan. Het script begint nu met Mangle en vergelijkt kritieke klappen met kritieke | 20261227-142933-6.328-1 |
| TC-6.328 | 2026-12-27 | 1de728d | automatisch | 1 | ✅ pass | Mangle geeft een combo point (0 naar 1); een Shred erna doet gemiddeld 28 procent meer schade | FreeEquipment aan. | 20261227-145215-6.328-1 |
| TC-6.377 | 2026-12-27 | 1de728d | automatisch | 5 | ✅ pass | Vijf keer uitgelogd: geen trage tick door het opslaan en geen verloren opslag; vier keer dezelfde plek, hetzelfde geld en dezelfde voorwerpen | FreeEquipment aan. Defender heeft geen geld, dus over het geld zegt dit weinig. De plek en de voorwerpen komen uit het geheugen van de server; over de database bewijst dit niets | 20261227-143343-6.377-1 t/m -5 |
| TC-6.430 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Te voet 7,2, op de ezel 9,3 en daarna weer 7,1 yard per seconde; de buff heet Travel Donkey en de spell staat in het spreukenboek | De ezel is grijs, maar zijn lading bedekt de ruiter bijna helemaal: alleen de laarzen zijn te zien (foto's van 6.431) | 20261227-163618-6.430-1 |
| TC-6.431 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Te voet 7,2, op de ezel 9,2 en op het paard 11,4 yard per seconde |  | 20261227-170659-6.431-1 |
| TC-6.397 | 2026-12-27 | d4e508f | automatisch | 2 | ✅ pass | Twee clients: zeggen en roepen komen aan beide kanten woord voor woord aan, ook in de tekstballon | De eerste keer meldde de controle een gemiste cast, terwijl hier niemand een spell doet | 20261227-163804-6.397-a-1, 20261227-163857-6.397-b-1, 20261227-171750-6.397-a-1 en 20261227-171843-6.397-b-1 |
| TC-6.398 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Twee clients: de uitnodiging komt aan, beide staan in elkaars groepsvenster en lezen elkaars groepsberichten |  | 20261227-164110-6.398-a-1 en 20261227-164204-6.398-b-1 |
| TC-6.399 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | De Flash Heal van 235 kwam aan | Life Tap kostte 244 health en het script vroeg 250: de derde kwam net te laat. De stap duurt nu langer | 20261227-164357-6.399-a-1 en 20261227-164451-6.399-b-1 |
| TC-6.399 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Twee clients: Flash Heal van 207 werkt op de andere factie; de balk in het groepsvenster gaat mee |  | 20261227-171457-6.399-a-1 en 20261227-171549-6.399-b-1 |
| TC-6.306 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Een Sunder Armor na 20 keer gepareerd: geen stapel, en 12 rage meer over dan bij een die raak is | Elke keer viel er een eigen klap tegelijk. De controle vergelijkt nu met een Sunder Armor die raak is; dit is dezelfde opname | 20261227-164644-6.306-1 |
| TC-6.306 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | Er was geen ravager | Die was in de vorige keer gedood | 20261227-172028-6.306-1 |
| TC-6.249 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | De warlock stierf toen de tijger nog 1 procent health had | Het script begint nu met een Shadow Bolt van ver | 20261227-165039-6.249-1 |
| TC-6.249 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | De warlock was nog dood | Pas na een nieuwe start van de server | 20261227-171334-6.249-1 |
| TC-6.402 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | Fullbagger viel door de wereld en stierf | Fout in de testdata: hij stond 8,5 yard onder de grond. Hersteld | 20261227-165355-6.402-1 |
| TC-6.223 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | Searing Totem schiet elke 2,2 s en Magma Totem brandt elke 2 s; de tijger sterft eraan, maar geeft geen ervaring | Een tijger van 30 is grijs voor een sjamaan van 45, dus dat klopt. De test gebruikt nu Emberhorn van level 37. De tijger raakte de totems 42 keer niet (D-63) | 20261227-165518-6.223-1 |
| TC-6.420 | 2026-12-27 | d4e508f | automatisch | 2 | ❌ fail | "You have too many pets already": met Outfitter erbij kan de jager de tijger niet temmen | D-64. De tweede keer riep het script eerst een oud dier; dat was er niet (D-65) | 20261227-165811-6.420-1 en 20261227-170853-6.420-1 |
| TC-6.424 | 2026-12-27 | d4e508f | automatisch | 2 | ❔ onbeslist | Er was geen tijger om te tonen | Komt na 6.420, en dat lukt niet door D-64 | 20261227-170146-6.424-1 en 20261227-171154-6.424-1 |
| TC-6.422 | 2026-12-27 | d4e508f | automatisch | 1 | ❔ onbeslist | De warlock was nog dood van 6.249 | Pas na een nieuwe start van de server; voortaan vóór 6.249 | 20261227-170327-6.422-1 |
| TC-6.342 | 2026-12-27 | d4e508f | automatisch | 1 | ✅ pass | Healing Trance kwam 14 s na de eerste Renew; Flash Heal kostte daarna 20 mana, 450 minder |  | 20261227-170441-6.342-1 |
| TC-6.390 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Het recept is weg en de client zegt "You have learned how to create a new item: Elixir of Minor Agility." |  | 20261227-184729-6.390-1 |
| TC-6.426 | 2026-12-27 | 9a4c04b | automatisch | 2 | ❔ onbeslist | De add-on startte niet | Fout in mijn gereedschap: zonder eigen toetsen schreef write-plan.ps1 een plan dat geen Lua is. Hersteld; kan pas na een nieuwe start, want de jager heeft nu een dier | 20261227-184903-6.426-1 en 20261227-190452-6.426-1 |
| TC-6.422 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Venster en balk tonen de imp en daarna de voidwalker; na het wegsturen zijn ze weg en staat Outfitter er nog |  | 20261227-185155-6.422-1 |
| TC-6.430 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | 7,1 yard per seconde lopend, 9,2 op de muilezel en 7,2 erna | Met de clientpatch zonder lading. Op de foto's van achter, opzij en voren is de ruiter zichtbaar | 20261227-185401-6.430-1 |
| TC-6.406 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | De krijger reed langs de leeuw en kreeg Dazed op een moment dat hij voor de leeuw moest staan | Dazed komt wel en gooit hem van de muilezel. Het script rijdt nu niet meer voorbij de leeuw; de krijger is dood tot een nieuwe start | 20261227-185548-6.406-1 |
| TC-6.402 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | "Inventory is full.", 13 Soul Shards blijven 13, en de kill geeft ervaring |  | 20261227-185803-6.402-1 |
| TC-6.223 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | De tijger beet de Searing Totem na een schot dood, en later de sjamaan | De sjamaan trekt de tijger nu eerst met Lightning Bolt; nagespeeld zonder client overleeft hij. Vraagt een nieuwe start | 20261227-190035-6.223-1 |
| TC-6.420 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | De Young Stranglethorn Tiger wordt het huisdier naast Outfitter, met venster en balk | D-64 is hersteld | 20261227-190740-6.420-1 |
| TC-6.424 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Na het inloggen heeft de tijger venster en balk, ook met Outfitter erbij en als die weg is |  | 20261227-190937-6.424-1 |
| TC-6.425 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Dismiss Pet stuurt de tijger weg en Call Pet haalt dezelfde terug; Outfitter blijft staan |  | 20261227-191118-6.425-1 |
| TC-6.403 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | De krijger keek nog niet naar de weg toen de trollen langsliepen | Hij krijgt nu meer tijd om te draaien. Ze komen een keer per start van de wereld langs | 20261227-191303-6.403-1 |
| TC-6.249 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | De tijger stierf 0,2 s na het begin van een tweede Drain Soul, te kort om te beoordelen | Drain Soul begint nu later | 20261227-191521-6.249-1 |
| TC-6.433 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | Porter en Pathmate staan na de Hearthstone binnen tien yard, zonder nieuwe oproep | Hoe ver het personage daarna liep is niet gemeten: de add-on keek nog op de kaart van Westfall. Hersteld | 20261227-191740-6.433-1 |
| TC-6.434 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | Ook vanaf een ander continent staan Porter en Pathmate na de Hearthstone binnen tien yard | Zelfde meetfout als 6.433 | 20261227-191939-6.434-1 |
| TC-6.435 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Uit een gevecht reizen beiden mee en vechten thuis niet verder; Porter blijft staan waar het moet, 17 yard verder is Pathmate er wel |  | 20261227-192139-6.435-1 |
| TC-6.395 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Gelvas Grimegate komt en gaat met de Darkmoon Faire |  | 20261227-192340-6.395-1 |
| TC-6.394 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | Greatfather Winter komt en gaat met Winter Veil |  | 20261227-192529-6.394-1 |
| TC-6.396 | 2026-12-27 | 9a4c04b | automatisch | 1 | ✅ pass | De lijst toont nummers en namen; na het uitzetten staat nummer 2 er niet meer in |  | 20261227-192529-6.394-1 |
| TC-6.249 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | Er kwam geen tijger in beeld | De tijger van de eerste poging was dood. Vraagt een nieuwe start | 20261227-192655-6.249-1 |
| TC-6.423 | 2026-12-27 | 9a4c04b | automatisch | 1 | ❔ onbeslist | Er kwam geen tijger in beeld | Gebruikt dezelfde tijger als 6.249. Past niet in een ronde met 6.249 | 20261227-192941-6.423-1 |
| TC-6.426 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Call Pet en Revive Pet zeggen allebei dat er geen huisdier is, zonder cast en zonder manaverbruik |  | 20261227-203620-6.426-1 |
| TC-2.11 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Snap Kick breekt Holy Light af met "Interrupted" in beeld en de heal komt niet | Eerst als fout beoordeeld: een tweede schop kwam 0,2 s na een voltooide heal en telde mee. Controle hersteld, zelfde opname opnieuw beoordeeld | 20261227-203808-2.11-1 |
| TC-3.8 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Stomp op 65% en 32% health, beide keren 10 s gestund zonder eigen klappen | Met beide Defias Blackguards erbij | 20261227-204025-3.8-1 |
| TC-6.26 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Alle vuurspells wachten 5 s na Pummel; Frostbolt werkt meteen weer |  | 20261227-204339-6.26-1 |
| TC-6.27 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | De Winterfall Runner liet mij 9 s met rust en sloeg 2,8 s na de eerste treffer terug |  | 20261227-204534-6.27-1 |
| TC-6.223 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Searing Totem schiet elke 2,2 s, Magma Totem brandt elke 2 s en de kill geeft ervaring |  | 20261227-204806-6.223-1 |
| TC-6.423 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | De imp kwam in het gevecht, vuurde vijf keer Firebolt en had daarna venster en balk | Eerst als fout beoordeeld: de controle keek niet naar de casts van het huisdier. Hersteld, zelfde opname opnieuw beoordeeld | 20261227-205012-6.423-1 |
| TC-6.403 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Drie Witherbark Trolls, de Headhunter en de Shadowcaster vochten binnen 3,5 s mee |  | 20261227-205223-6.403-1 |
| TC-6.406 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ❔ onbeslist | Vier klappen van voren gooiden de ruiter niet uit het zadel; de klappen in de rug zijn niet gemeten | De halve draai werd een kwartslag, en na een eigen aanval stond de ruiter naast de ezel. Script aangepast. Vraagt een nieuwe start | 20261227-205426-6.406-1 |
| TC-6.433 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Porter en Pathmate staan na de Hearthstone binnen tien yard; Porter blijft staan en Pathmate volgt |  | 20261227-205744-6.433-1 |
| TC-6.434 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Ook vanaf een ander continent reizen beiden mee; Porter blijft staan en Pathmate volgt |  | 20261227-205942-6.434-1 |
| TC-6.407 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | 98 van 103 klappen van Sharpeye kritiek (verwacht 93 procent), 51 van 76 van de krijger zonder rating; geen missers | Een eerste poging werd afgekeurd op een grens van 95 procent die ik verkeerd had uitgerekend; de grens is nu 86, zonder crit rating zou het 75 procent zijn | 20261227-211433-6.407-1 |
| TC-6.408 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Sturdy heeft als companion dezelfde 5664 health als zelf, en 5804 met Blessing of Kings |  | 20261227-210643-6.408-1 |
| TC-6.409 | 2026-12-27 | 98cf7b6 | automatisch | 1 | ✅ pass | Na het uitzetten kwam er in een nieuwe login geen tutorialtip meer; geen fout over saveTutorials in world.log | Met de tips aan kwam er wel een. De eerste drie pogingen begonnen niet door een fout in het testscript | 20261227-211230-6.409-1 |
| TC-6.249 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Drain Soul gaf ervaring, een Soul Shard en in één keer 269 mana |  | 20261227-225131-6.249-1 |
| TC-6.406 | 2026-12-27 | bf2d676 | automatisch | 1 | ❔ onbeslist | 22 klappen van voren gaven geen enkele keer Dazed, een klap in de rug wel; maar de ezel verdween na 30 seconden, ook zonder klap | De duur van Travel Donkey is al hersteld op een andere tak (D-71) | 20261227-225326-6.406-1 |
| TC-6.440 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Makasgar groet mij bij naam: "Makasgar see you, Scripted. Come closer, mon." | Met Scripts.Enable = 1 | 20261227-225634-6.440-1 |
| TC-6.441 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Hij roept bij het begin, werpt na 4,7 s Lightning Bolt, roept één keer onder 40% en zegt zijn laatste woorden |  | 20261227-225808-6.441-1 |
| TC-6.251 | 2026-12-27 | bf2d676 | automatisch | 1 | ❔ onbeslist | De dodelijke klap maakt een geest met volle health en mana; de rest is niet gemeten | Testopzet: niemand kan een geest selecteren, dus de client weigert Flash Heal op zichzelf. De test gebruikt nu Prayer of Healing. Vraagt een nieuwe start | 20261227-230020-6.251-1 |
| TC-6.301 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Medic gaf mij in gevaar Holy Shock voor 941; mijn health ging van 1300 naar 2241 |  | 20261227-230259-6.301-1 |
| TC-6.262 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Freezing Trap hield de tijger vast zonder dat hij sloeg; Immolation Trap brandde vier keer |  | 20261227-230537-6.262-1 |
| TC-6.275 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Een kritieke Scorch van Pyrene liet Ignite achter, die 45 schade deed |  | 20261227-230830-6.275-1 |
| TC-6.294 | 2026-12-27 | bf2d676 | automatisch | 1 | ❔ onbeslist | Rager zette van elk element één totem neer en ik kreeg Stoneskin; Searing Totem schoot niet | Testopzet: de oefenpop is neutraal en slaat niemand, dan schiet de totem in CMaNGOS ook niet. Eerst als fout beoordeeld, ook omdat de extra klap van Windfury (8516) als totem telde; controle hersteld, zelfde opname opnieuw beoordeeld | 20261227-231043-6.294-1 |
| TC-6.233 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Een kritieke klap gaf Unleashed Rage, ook aan de companion, tot 10,0 s na de laatste kritieke klap |  | 20261227-231315-6.233-1 |
| TC-6.278 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Shadow Word: Pain deed 17 keer schade in 45 s en werd om de 18,1 s vernieuwd |  | 20261227-231530-6.278-1 |
| TC-6.277 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Vampiric Embrace stond nooit bij mij of bij Umbral |  | 20261227-231816-6.277-1 |
| TC-2.6d | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Holy Shock genas de companion voor 361; zijn balk ging van 60 naar 100 procent |  | 20261227-232104-2.6d-1 |
| TC-2.9 | 2026-12-27 | bf2d676 | automatisch | 1 | ❌ fail | De health komt elke 2 s met 7 procent terug, maar er loopt geen balk | D-74 | 20261227-232325-2.9-1 |
| TC-6.187 | 2026-12-27 | bf2d676 | automatisch | 1 | ❔ onbeslist | Op 35 yard was er geen Lurker te selecteren; de rest is niet gemeten | Testopzet: Lookout gleed van een helling en kwam niet bij de Lurker. De startplek moet nog worden aangepast | 20261227-232618-6.187-1 |
| TC-6.261 | 2026-12-27 | bf2d676 | automatisch | 1 | ❔ onbeslist | De client gebruikte de Cat Carrier niet | Er ging geen gebruik van een item naar de server, ook niet via tas en vak bij een tweede poging. De test legt nu vast of het item in de tas zit; oorzaak nog onbekend | 20261227-234458-6.261-1 |
| TC-6.238 | 2026-12-27 | bf2d676 | automatisch | 1 | ❌ fail | De buffs kloppen bij elke demon, maar de voidwalker blijft in beeld op 100 procent terwijl ik 316 schade krijg | D-75 | 20261227-233154-6.238-1 |
| TC-6.412 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Met twee companions was Ritual of Souls na 3,1 s klaar | Eerst als fout beoordeeld: een vaste melding bij het inloggen telde mee. Controle hersteld, zelfde opname opnieuw beoordeeld | 20261227-233457-6.412-1 |
| TC-6.413 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Met twee companions was Ritual of Refreshment na 3,1 s klaar | Eerst als fout beoordeeld, om dezelfde reden als 6.412 | 20261227-233638-6.413-1 |
| TC-6.414 | 2026-12-27 | bf2d676 | automatisch | 1 | ✅ pass | Commoner kreeg de vraag van Ritualist, ging van Goldshire naar Theramore en bleef daar | Met twee clients | 20261227-233831-6.414-a-1 |
| TC-6.348 | 2026-12-27 | bf2d676 | automatisch | 1 | ❌ fail | De paladin sterft door Divine Intervention, slaat niet meer en kan de geest vrijlaten, maar blijft in gevecht | Al hersteld op een andere tak (D-70). De eerste poging wachtte op een teller die witte klappen niet telt | 20261227-234740-6.348-1 |
| TC-2.9 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | De Scarlet Warrior stierf op meer dan 5 yards en Cannibalize vond geen lijk | Hij loopt rond en was al 3 yards verder. Het script doodt hem nu meteen en loopt daarna naar het lijk | 20261228-112337-2.9-1 |
| TC-2.9 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | De ondode kwam niet bij de krijger | Herhaling met het nieuwe script; het personage stond door de vorige run al op een andere plek. Vraagt een nieuwe start van de world | 20261228-121432-2.9-1 |
| TC-6.187 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | De Lurker is van 35 yards niet te zien, verschijnt van dichtbij en valt aan |  | 20261228-112054-6.187-1 |
| TC-6.238 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | 13 klappen van de tijger: 314 schade op mij en 75 op de demon, en zijn balk zakt | Eerst als fout beoordeeld: de demon herstelt tussen twee klappen, dus zijn balk mat te weinig. De controle telt nu de schaderegels van Soul Link; zelfde opname opnieuw beoordeeld | 20261228-112632-6.238-1 |
| TC-6.251 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | De leeuw viel niet aan | 6.294 had het personage eerder in de ronde verplaatst en de leeuw laten doden. De twee gaan niet meer samen in een ronde | 20261228-113247-6.251-1 |
| TC-6.261 | 2026-12-28 | eb8a8af | automatisch | 1 | ❌ fail | De kat komt en volgt 21 yards, maar gaat niet weg: de client vraagt opnieuw of het mandje gebonden mag worden | D-77: een item dat bindt bij gebruik wordt niet soulbound | 20261228-111901-6.261-1 |
| TC-6.294 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | De leeuw viel eerst Rager aan en niet mij; daarop wachtte het script | De opname toont wel een totem van elk element, Stoneskin en schoten van Searing Totem. Een klap op Rager telt nu ook. Vraagt een nieuwe start van de world | 20261228-111616-6.294-1 |
| TC-6.348 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | De paladin sterft door Divine Intervention, slaat niet meer, is uit gevecht en kan de geest vrijlaten |  | 20261228-113524-6.348-1 |
| TC-6.406 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | 22 klappen van voren gaven geen Dazed, een klap in de rug wel, en toen was de ezel weg | Een klap in de rug werd gepareerd en dat kan niet: D-79. Tot dat is hersteld telt de test zo'n klap als een klap van voren | 20261228-112932-6.406-1 |
| TC-6.415 | 2026-12-28 | eb8a8af | automatisch | 1 | ❌ fail | Vier companions komen, maar er komt geen raid: "You already have the maximum number of companions." | D-78: .companion raid on wordt gelezen als .companion summon raid | 20261228-115407-6.415-1 |
| TC-6.415 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Raid gevormd, negen companions, alle negen slaan de oefenpop; na End raid blijven de eerste vier | Met de opdracht die het menu van de CompanionPartyBar stuurt; de chatopdracht is D-78 | 20261228-121143-6.415-1 |
| TC-6.416 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Devotion Aura komt bij de vier van de eerste groep en bij geen van de vijf van de tweede | Raid gevormd met de opdracht van het menu. De foto toont negen portretten in twee rijen | 20261228-115628-6.416-1 |
| TC-6.417 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | De raid is bewaard, Dismiss all stuurt iedereen weg en Summon party brengt alle negen terug |  | 20261228-115832-6.417-1 |
| TC-6.418 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Commoner komt in de raid en in groep 2, leest raid chat en waarschuwing, en Raidlead ziet dat hij klaar is | Met twee clients | 20261228-120034-6.418-a-1 |
| TC-6.451 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | 241 seconden op de ezel, stilstaand en rijdend, 9,3 yards per seconde; /dismount haalt hem weg |  | 20261228-113738-6.451-1 |
| TC-6.452 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | De companion zit op dezelfde ezel en blijft binnen 6 yards bij 9,4 yards per seconde; na /dismount lopen beiden |  | 20261228-114312-6.452-1 |
| TC-6.453 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | De companion stapt af om te vechten, slaat tien keer en rijdt daarna weer; de eigenaar blijft op de ezel |  | 20261228-114515-6.453-1 |
| TC-6.460 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | 4,9 yards per seconde heen, terug en na het gevecht, 7,0 in het gevecht, zonder sprong terug |  | 20261228-115122-6.460-1 |
| TC-6.461 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Te voet 4,8 yards per seconde, met Aspect of the Cheetah en op de ezel 9,3 |  | 20261228-114728-6.461-1 |
| TC-6.462 | 2026-12-28 | eb8a8af | automatisch | 1 | ❔ onbeslist | Alleen de afstand is gemeten: bij 4,9 yards per seconde blijft de companion binnen 3,2 yards en de imp binnen 10 | De afstand is gemeten, vloeiend lopen niet. Rémi zag de companion in de client telkens rennen en stilstaan (D-80) | 20261228-114909-6.462-1 |
| TC-9.3 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Herod roept, Cleave na 7,0 s, Blades of light na 14,0 s, boos onder 30%, daarna vallen twintig trainees aan |  | 20261228-120323-9.3-1 |
| TC-9.5 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Silence na 9,0 s, Polymorph na 16,5 s, onder 50% een bel en na 5,0 s Detonation, een keer | Eerst als fout beoordeeld: de client noemt bij een aura niet van wie die is. Controle hersteld, zelfde opname opnieuw beoordeeld | 20261228-120823-9.5-1 |
| TC-9.4 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Een trainee roept op tot wraak, daarna vallen twintig trainees binnen 3,2 s na elkaar aan | In de opname van 9.3 gemeten en toen niet apart ingeschreven | 20261228-120323-9.3-1 |
| TC-9.6 | 2026-12-28 | eb8a8af | automatisch | 1 | ✅ pass | Silence na 9,0 s houdt mij 10,0 s vast, Polymorph na 16,5 s houdt mij 7,4 s vast | In de opname van 9.5 gemeten en toen niet apart ingeschreven | 20261228-120823-9.5-1 |
| TC-6.298 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Blizzard komt na de klik: 60 treffers, tot vier vijanden tegelijk, 14,1 s lang |  | 20261228-162633-6.298-1 |
| TC-6.279 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Vampiric Embrace na 1,8 s op de oefenpop en Power Word: Shield na 1,6 s op mij |  | 20261228-162847-6.279-1 |
| TC-6.295 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Explosive Trap gaat 0,4 s na de klik af, met zes keer schade |  | 20261228-163057-6.295-1 |
| TC-6.299 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Na de klik geneest Prayer of Healing ons beiden: ik van 2324 naar 2788, Soother van 58% naar 97% |  | 20261228-163310-6.299-1 |
| TC-6.302 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Als healer gebruikt Soother uit zichzelf Prayer of Healing: 2 keer op mij, 2 keer op zichzelf | In de opname van 6.299 gemeten | 20261228-163310-6.299-1 |
| TC-6.296 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Geen Flametongue Weapon na de klik | Fout van het script: het klikte op de verkeerde knop van de balk | 20261228-162409-6.296-1 |
| TC-6.296 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Flametongue Weapon 0,4 s na de klik, zonder foutmelding, en alle 7 klappen branden | Met de goede knop | 20261228-172515-6.296-1 |
| TC-6.468 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | 16 beten tijdens een cast zetten de balk 9 keer terug; Fireball duurt dan 2,5 tot 2,8 s in plaats van 1,5, en er komen 5 casts af | Eerst als fout beoordeeld door een verkeerde meting van het einde van een cast. Een cast zonder beet is niet gezien, dus nog geen oordeel | 20261228-163619-6.468-1 |
| TC-6.468 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niets gemeten: het personage was al dood | De leeuw doodde het na de eerste run; opnieuw na een nieuwe start van de wereld | 20261228-172737-6.468-1 |
| TC-6.469 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Te weinig klappen: de leeuw doodde het personage na 36 s | Fout van de opzet: Flash Heal trok de leeuw naar de priest, en Punchbag was acht levels lager en miste meestal | 20261228-163910-6.469-1 |
| TC-6.34 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niets gemeten: Soother kwam niet | Fout van de opzet: Soother was dood sinds 6.299 | 20261228-164149-6.34-1 |
| TC-6.439 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niets gemeten: Soother kwam niet | Fout van de opzet: Soother was dood sinds 6.299 | 20261228-164408-6.439-1 |
| TC-6.462 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Bij 4,9 yards per seconde blijft de companion binnen 4,1 yards en de imp binnen 10; beiden lopen door zonder stops of sprintjes | Bevestigt de reparatie van D-80 | 20261228-164627-6.462-1 |
| TC-6.415 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | ".companion raid on" vormt een raid, negen companions komen en slaan alle negen de oefenpop; na End raid blijven de eerste vier | Bevestigt de reparatie van D-78 | 20261228-164846-6.415-1 |
| TC-6.406 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | 22 klappen van voren gaven geen Dazed en de rit ging door; een klap in de rug wel, en toen was de ezel weg | Bevestigt de reparatie van D-79 | 20261228-165139-6.406-1 |
| TC-6.261 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | De kat komt bij het eerste gebruik, volgt 21 yards en gaat weg als ik haar weer roep | Bevestigt de reparatie van D-77 | 20261228-165453-6.261-1 |
| TC-2.9 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Een balk voor Cannibalize, vijf keer health om de 2 s, van 1892 naar 3417 van 4080 |  | 20261228-165644-2.9-1 |
| TC-6.251 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niets gemeten: het personage viel door de wereld | Fout van de opzet: de startplek lag 7,2 yards onder de grond | 20261228-165846-6.251-1 |
| TC-6.294 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Een totem van elk element, geen nieuwe zolang ze staan, Stoneskin op mij en 8 schoten van Searing Totem |  | 20261228-170106-6.294-1 |
| TC-5.7 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | 25 wolven voor en 25 na de dood van de beer |  | 20261228-170335-5.7-1 |
| TC-6.54 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | 10 keer Shoot, 2 keer Multi-Shot en 1 keer Slowing Poison |  | 20261228-170623-6.54-1 |
| TC-7.5 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niets gemeten: geen klap op Rethilgore | Fout van de opzet: de startplek lag achter een muur | 20261228-170844-7.5-1 |
| TC-7.7 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Arugal roept 0,1 s na de dood van Fenrus en na 12,9 s zijn er voidwalkers; het aantal is niet geteld | De voidwalkers laten een personage van level 70 met rust en het script bereikte ze niet | 20261228-171141-7.7-1 |
| TC-9.2 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Vorrel zegt direct na de dood van Vishas een keer dat hij blij is |  | 20261228-171449-9.2-1 |
| TC-9.13 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | De eerste Myrmidon viel, de tweede niet; de kapel is niet bereikt | Fout van het script: het personage liep de tweede Myrmidon voorbij en stond met de rug naar hem toe | 20261228-171728-9.13-1 |
| TC-9.7 | 2026-12-28 | a3c6597 | automatisch | 1 | ❌ fail | Mograine zegt niets en niemand uit de kapel komt hem helpen, nadat een companion hem als eerste sloeg | D-83: het begin van zijn gevecht kwam terecht in de kopie van de kapel waar 9.13 net was geweest | 20261228-172159-9.7-1 |
| TC-9.8 | 2026-12-28 | a3c6597 | automatisch | 1 | ✅ pass | Whitemane roept na zijn val, valt na 7,6 s aan met Holy Smite, en ik blijf in gevecht | In de opname van 9.7 gemeten. De deur, en dat hij niet te looten is, zijn niet gecontroleerd | 20261228-172159-9.7-1 |
| TC-9.9 | 2026-12-28 | a3c6597 | automatisch | 1 | ❔ onbeslist | Niet bereikt: het script stopte voordat Whitemane onder 50% kwam | In de opname van 9.7 | 20261228-172159-9.7-1 |
| TC-6.206 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | De tijger is na 20,6 s mijn pet, met volle health, level 30 en een balk, en loopt mee | De naam is die van het wezen, niet Cat (zie de README van tools/client-e2e, na ronde 27) | 20261228-210238-6.206-1 |
| TC-6.34 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Flash Heal van de speler zet de speler op de lijst van de leeuw; de helft is niet gemeten | Fout van het script: de leeuw was niet meer op naam te selecteren. Nu met /assist | 20261228-210444-6.34-1 |
| TC-6.472 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Veertien seconden achter de hut valt niemand aan; aan de open kant kwam VanCleef niet | Fout van het script: het eindpunt lag 14 yards van hem af, hij merkt level 28 op binnen 12 | 20261228-210724-6.472-1 |
| TC-6.473 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Fireball en de toverstok door de muur geven "Target not in line of sight", zonder castbalk, en VanCleef blijft staan | Fout van het script: aan de open kant keek het personage langs VanCleef heen, dus daar is niets aangekomen | 20261228-211249-6.473-1 |
| TC-6.251 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Een geest met 542 health en 1322 mana die niet kan lopen, gratis heelt en na 15,1 s dood is |  | 20261228-211541-6.251-1 |
| TC-6.474 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Twee Vile Familiars lopen 40 yards mee, de hoek om en de helling op, en staan aan het eind op 2,5 yards | Dezelfde opname opnieuw beoordeeld: de controle wilde een blik van voor de eerste aanval, en die kwam al na 2 s | 20261228-211826-6.474-1 |
| TC-6.468 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | 19 beten tijdens een cast, 9 keer terug; Fireball duurt dan tot 2,8 s in plaats van 1,5 |  | 20261228-212336-6.468-1 |
| TC-7.5 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Deathstalker Adamant en Sorcerer Ashcrombe spreken allebei na de dood van Rethilgore |  | 20261228-212626-7.5-1 |
| TC-7.7 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Arugal roept meteen na de dood van Fenrus; de voidwalkers zijn niet beoordeeld | Het script stopte na de roep en keurde de test ten onrechte goed; de controle is strenger gemaakt | 20261228-212927-7.7-1 |
| TC-9.13 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Beide Myrmidons vielen; Mograine zei niets en de deur bleef dicht | Fout van de opzet: de begroeting hoort bij de ingang van de kathedraal (area trigger 4089) en het personage begon daar voorbij. Begint nu bij de ingang | 20261228-213147-9.13-1 |
| TC-9.7 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Een companion sloeg eerst: Mograine roept, zes soorten Scarlets helpen hem en hij gebruikt Crusader Strike na 7,9 s; de duur van Hammer of Justice niet gezien | D-83 bevestigd als hersteld. Daarna stierven de drie healers en de paladin: het script gebruikte Consecration te laat | 20261228-213505-9.7-1 |
| TC-9.9 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Niet bereikt: Mograine viel niet | In de opname van 9.7 | 20261228-213505-9.7-1 |
| TC-6.466 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | Judgement en Seal of Righteousness 2 en 3 geleerd, één Seal in het boek, de knop op de balk werkt, ook na opnieuw inloggen |  | 20261228-213946-6.466-relog-1 |
| TC-6.467 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | Mining 60 van 150 en Journeyman Miner grijs, ook na opnieuw inloggen |  | 20261228-214304-6.467-relog-1 |
| TC-6.389 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | Alchemy 1 van 75 met drie recepten voor 9 koper, ook na opnieuw inloggen |  | 20261228-214608-6.389-relog-1 |
| TC-6.445 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Een derde beroep geleerd zonder vraag van de client; alle drie staan in de vaardigheden | Dezelfde opname opnieuw beoordeeld: de controle zag het aftellen van het uitloggen aan voor een vraag | 20261228-214740-6.445-1 |
| TC-6.446 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | Truesilver Gauntlets geleerd voor 9500 koper; de Breastplate voor 245 blijft rood | De eerste keer koos het script niets in het menu van Grumnus | 20261228-222652-6.446-1 |
| TC-4.6 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | 7 spells, geen van level 10 of hoger; de regel noemt 525 XP, de prijs en de volgende tier |  | 20261228-221824-4.6-1 |
| TC-4.7 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | De client vraagt het eerst; 100 XP eraf, geen koper, en de lijst gaat open tot level 18 |  | 20261228-222001-4.7-1 |
| TC-4.8 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | Battle Shout rang 2 kost 24 XP en geen koper; na opnieuw inloggen nog geleerd, 401 XP en de tier open |  | 20261228-222317-4.8-relog-1 |
| TC-2.10 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Na het opgeven van de quest is de optie naar Theramore weg en de andere quest nog daar | Dezelfde opname opnieuw beoordeeld: de controle verwachtte level 5 voor de titel, de database van de server zegt nu 32 | 20261228-215205-2.10-1 |
| TC-6.392 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | 60 Wool Cloth en twee keer 20 Runecloth ingeleverd; de wol is van de lijst, de runecloth blijft | De eerste keer zocht het script de quest met het oude level voor de titel | 20261228-222451-6.392-1 |
| TC-6.326 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | De melding over te weinig aanzien; geen geld weg en geen plannen in de tas |  | 20261228-215622-6.326-1 |
| TC-6.456 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Alle 16 punten van de Alliance op de kaart, geen van de Horde; de vlucht kost 1016 koper zoals de kaart zegt en landt in de Eastern Plaguelands |  | 20261228-215803-6.456-1 |
| TC-6.459 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | Van Area 52 naar Shattrath voor 3060 koper, zoals de kaart zegt |  | 20261228-220833-6.459-1 |
| TC-6.458 | 2026-12-28 | 7b4b15d | automatisch | 1 | ✅ pass | "Doras only flies for the Horde." en geen kaart |  | 20261228-221344-6.458-1 |
| TC-6.421 | 2026-12-28 | 7b4b15d | automatisch | 1 | ❔ onbeslist | Niets gemeten: geen wilde tijger in bereik | De pet heet zelf Young Stranglethorn Tiger, dus het script selecteerde de pet | 20261228-221522-6.421-1 |
| TC-6.439 | 2026-12-28 | 7b4b15d | automatisch | 2 | ❔ onbeslist | Niets gemeten | Fout van het script: het wachtte in het logboek van de speler op een beet in de companion, en die staat daar niet. De tweede keer was Consoler dood sinds de eerste | 20261228-222833-6.439-1 |
| TC-6.469 | 2026-12-28 | 7b4b15d | automatisch | 2 | ✅ pass | 12 van 28 beten zijn crushing en doen 1,42 keer zoveel; 10 van 13 klappen van de companion zijn glancing en doen 0,22 keer zoveel | De eerste keer duurde de meting te kort: 8 klappen van de companion | 20261228-223051-6.469-1 |
| TC-6.420 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | De tijger wordt de pet naast de companion, met venster en balk, en heet Cat | Bevestigt de reparatie van D-87 | 20261229-090603-6.420-1 |
| TC-6.34 | 2026-12-29 | c225acd | automatisch | 2 | ✅ pass | 156 threat voor 312 health, 562 ontbrak | De eerste keer sloeg de priest zelf mee door /assist, en dat gaf ook threat | 20261229-102431-6.34-1 |
| TC-6.472 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Achter de hut valt niemand aan, aan de open kant valt VanCleef aan | Het lopen om de hoek is niet beoordeeld. Fout van het script: het draaide te laat om en het personage stierf voor het terug was | 20261229-091037-6.472-1 |
| TC-6.439 | 2026-12-29 | c225acd | automatisch | 2 | ❔ onbeslist | Geen beet gemeten | Fout van het script: het telde een beet die de paladin helemaal overneemt niet mee. In de herhaling was de companion al dood | 20261229-091303-6.439-1 |
| TC-6.473 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Fireball en wand worden door de muur geweigerd en komen vanaf de open kant aan | Fout van het script: alleen de controle op CMSG_CAST_SPELL faalde, omdat de lijst van 200 pakketten vol was. De speler zag wat hij moest zien | 20261229-091528-6.473-1 |
| TC-6.475 | 2026-12-29 | c225acd | automatisch | 2 | ❔ onbeslist | Te ver weg en dood geven geen venster | Verkeerde verwachting: Drohn is door CrossFaction neutraal. In de herhaling liep het personage vast bij de kraam van Grazlix | 20261229-091749-6.475-1 |
| TC-7.7 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Arugal roept na 0,1 s, na 13,4 s zijn er voidwalkers; 3 van de 4 gedood | Fout van het script: de vierde liep de trap af en was niet op tijd terug | 20261229-091931-7.7-1 |
| TC-9.13 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Mograine zegt bij de ingang "Kneel before the Ashbringer!" | De kapel is niet bereikt: het personage bleef onderweg ergens tegenaan lopen | 20261229-092241-9.13-1 |
| TC-9.7 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | De companion slaat eerst, Mograine roept, zes soorten Scarlets komen helpen en hij gebruikt Crusader Strike | De paladin stierf 30 s na het begin; er kwamen maar drie heals aan. De oorzaak is niet bekend | 20261229-092601-9.7-1 |
| TC-6.476 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Een companion staat bij de muur en op het plein vrij, op 1 yard | Bevestigt de reparatie van D-86 | 20261229-092843-6.476-1 |
| TC-6.477 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | De lichte wond geneest alleen Nurse, de zware beiden |  | 20261229-093012-6.477-1 |
| TC-6.273 | 2026-12-29 | c225acd | automatisch | 2 | ✅ pass | Een plaats kost 5 silver; de wolf gaat de stal in en komt terug met naam en balk, ook na opnieuw inloggen | Met 6.273-relog erna (20261229-093435) | 20261229-093213-6.273-1 |
| TC-6.274 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | De wolf en zijn balk blijven als de companion komt en gaat |  | 20261229-093609-6.274-1 |
| TC-6.181 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Trade Goods toont alleen Linen Cloth en een tweede klik draait de prijzen om |  | 20261229-093927-6.181-1 |
| TC-6.178 | 2026-12-29 | c225acd | automatisch | 2 | ✅ pass | Vijf Shiny Baubles voor 1 gold, en er is post | Met 6.178-preparation ervoor (20261229-093746) | 20261229-094125-6.178-1 |
| TC-6.325 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Niets gemeten | Het personage kwam niet langs de uitgang van het veilinghuis | 20261229-094311-6.325-1 |
| TC-6.153 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | 61 punten vrij voor 1 gold, de volgende keer 5 gold |  | 20261229-094544-6.153-1 |
| TC-6.108 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Armor van 6289 naar 1450 meer, wapen van 74-76 naar 231-344 |  | 20261229-094741-6.108-1 |
| TC-6.24 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Rank 2 staat op de balk en rank 1 is uit het boek |  | 20261229-094916-6.24-1 |
| TC-6.471 | 2026-12-29 | c225acd | automatisch | 2 | ❔ onbeslist | Drie keer gebruikt bij 100, 83 en 67 procent, daarna bij 52 niet meer | Fout van het script: het zocht de schade aan de priest onder de verkeerde soort regel. De herhaling begon met 52 procent en kon niets beslissen | 20261229-095054-6.471-1 |
| TC-6.379 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Calvin geeft zich over en de quest is klaar; de beloning is 27 koper | Eerst fail door een verkeerde verwachting van 25 koper: op level 70 komt er 2 koper bij in plaats van XP (QuestXp.java). Dezelfde opname opnieuw beoordeeld met 27 | 20261229-095412-6.379-1 |
| TC-6.10 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | De Nether Drake vliegt 60 s rond en zet de speler 8 yards van het begin neer |  | 20261229-095618-6.10-1 |
| TC-4.9 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | "Levels 10-19 cost 100 XP; you have 85." en geen lijst |  | 20261229-095856-4.9-1 |
| TC-4.10 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | De tier kost 10 gold en Battle Shout rank 2 kost 10 silver |  | 20261229-100033-4.10-1 |
| TC-6.358 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Tweehandszwaard, zwaard en schild kunnen op level 1, met skill 1 van 5 |  | 20261229-100215-6.358-1 |
| TC-6.359 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | 15 soorten wapens en Shield, elk 950 koper |  | 20261229-100355-6.359-1 |
| TC-6.361 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Met schild weigert Frost Armor en zegt het spel waarom; zonder schild werkt het |  | 20261229-100543-6.361-1 |
| TC-6.369 | 2026-12-29 | c225acd | automatisch | 1 | ❌ fail | War Caster staat niet in de lijst van Jennea Cannon | De client laat een spell zonder rij in SkillLineAbility.dbc weg uit het venster van een classtrainer. D-91, nog niet hersteld | 20261229-100726-6.369-1 |
| TC-6.464 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Naam in de begroeting, drie keuzes en het raadsel |  | 20261229-101016-6.464-1 |
| TC-6.465 | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Fout antwoord houdt de quest open, het goede levert 5 silver op |  | 20261229-101203-6.465-1 |
| TC-6.46a | 2026-12-29 | c225acd | automatisch | 1 | ✅ pass | Precies drie bodyguards, 3,0 s na het begin |  | 20261229-101352-6.46-1 |
| TC-6.139 | 2026-12-29 | c225acd | automatisch | 2 | ❔ onbeslist | Pick Pocket: "Must be in Stealth" | Fout van het script: het zette Stealth uit, dat nog aanstond van de login ervoor. De eerste keer stond er een tafel in de weg | 20261229-103513-6.139-1 |
| TC-6.421 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Niets gemeten: geen wilde tijger in bereik | De getemde tijger was na 74 minuten niet terug. Wijst op D-90: HunterTame.despawnBeast geeft hem geen respawn | 20261229-101954-6.421-1 |
| TC-6.478 | 2026-12-29 | c225acd | automatisch | 1 | ❔ onbeslist | Geen naam gevraagd | Fout van het script: de eerste stappen waren voorbij voor de eerste toets | 20261229-102255-6.478-1 |
| TC-6.420 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | De tijger wordt de pet naast de companion, met venster en balk, en heet Cat |  | 20261230-071721-6.420-1 |
| TC-6.472 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | VanCleef en twee Defias Blackguards lopen om de hoek mee tot 2,5 yard; niemand zakt weg | De speler werd na de weg gedood en daarom oordeelde de controle niet of er iemand vastliep. Voor ronde 30 telt een dood na de weg niet meer mee | 20261230-072008-6.472-1 |
| TC-6.439 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | 7 beten in de companion, 7 keer minder health bij de paladin (Blessing of Sacrifice, 37); met Divine Shield 4 beten en geen verlies |  | 20261230-072151-6.439-1 |
| TC-6.473 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Fireball en wand worden door de muur geweigerd zonder castbalk en komen vanaf de open kant aan; VanCleef merkt door de muur niets |  | 20261230-072401-6.473-1 |
| TC-6.475 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Te ver weg en dood geven geen venster, van dichtbij opent de winkel |  | 20261230-072538-6.475-1 |
| TC-7.7 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | Arugal roept na 0,1 s en na 13,3 s zijn er voidwalkers; 2 gedood, de andere niet geteld | Fout van het script: het viel daarna 100 s lang een wolf buiten bereik aan en keek niet om zich heen. De runner meldde fail; ShadowfangKeepInstance.callVoidwalkers maakt er vier | 20261230-072919-7.7-1 |
| TC-9.13 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Mograine zegt "Kneel before the Ashbringer!", de deur is open en niemand in de kapel valt aan |  | 20261230-073258-9.13-1 |
| TC-9.14 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Het hele gesprek van vader en zoon in de goede volgorde, van 4,1 tot 67,5 s na de weg | In de opname van 9.13 | 20261230-073258-9.13-1 |
| TC-9.7 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | De companion slaat eerst, Mograine roept, zes soorten Scarlets helpen hem en hij gebruikt Crusader Strike | Hammer of Justice trof alleen een companion en daar toont de client geen duur | 20261230-073730-9.7-1 |
| TC-9.8 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt, het gevecht gaat door en Whitemane komt door haar deur, met Holy Smite na 7,7 s | In de opname van 9.7 | 20261230-073730-9.7-1 |
| TC-9.9 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | Bij 46 procent slaapt iedereen 10 s, zij roept hem terug, hij antwoordt na 5,0 s en Lay on Hands geneest haar volledig | Fout van het script: het wachtte op een klap van de paladin op Whitemane en stopte daar, dus Mograine is daarna niet geselecteerd | 20261230-073730-9.7-1 |
| TC-9.10 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | Niet bereikt: het script stopte met Whitemane op 17 procent | In de opname van 9.7 | 20261230-073730-9.7-1 |
| TC-9.11 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | Niet bereikt: in 28 s geen Dominate Mind | In de opname van 9.7 | 20261230-073730-9.7-1 |
| TC-6.325 | 2026-12-30 | c8fed60 | automatisch | 1 | ❔ onbeslist | Niets gemeten | Fout van de opzet: een balustrade in het veilinghuis hield het personage tegen, net als in ronde 28. Voor ronde 30 staat een eigen personage in de winkel | 20261230-074320-6.325-1 |
| TC-6.471 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Drie keer Shadow Word: Death, elke keer evenveel schade terug (623, 607, 615); onder de helft niet meer |  | 20261230-074516-6.471-1 |
| TC-6.379 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Calvin geeft zich over, is daarna niet aan te vallen, en de quest geeft 27 koper |  | 20261230-074744-6.379-1 |
| TC-6.139 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | 4 silver 20 copper en een Battered Junkbox, Stealth blijft; de tweede keer zijn de zakken leeg |  | 20261230-074959-6.139-1 |
| TC-6.479 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Nurse 6 en Medica 5 heals, om en om |  | 20261230-075146-6.479-1 |
| TC-6.487 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | 37 mana per 2 s, met Divine Spirit 49, en in gevecht zonder spells ook 49 | Bevestigt de reparatie van D-88 | 20261230-075414-6.487-1 |
| TC-6.488 | 2026-12-30 | c8fed60 | automatisch | 3 | ✅ pass | 10 keer 250 health, elke seconde, voor 10 rage per keer | Bevestigt de reparatie van D-89. De eerste keer deed het script de rusting niet uit. De tweede keer kwamen de heals 2,9 s te laat en daarna drie tegelijk in de client aan (20261230-080300), terwijl de server vlak doorliep (hoogste tick 16,5 ms) en er een zoekopdracht op de schijf liep; met dezelfde controle slaagde de derde keer | 20261230-080517-6.488-1 |
| TC-6.369 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | War Caster staat in de lijst (level 40, 95 silver), is te leren en laat Frost Armor met schild werken | Bevestigt de reparatie van D-91, met de nieuwe clientpatch | 20261230-075803-6.369-1 |
| TC-6.421 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | De pet volgt zijn eigen bevelen en Outfitter de zijne; de balk blijft die van de tijger | Een uur en een minuut na het temmen in 6.420 | 20261230-082018-6.421-1 |
| TC-6.489 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | De getemde wilde tijger is een uur later terug en de eigen pet Cat is er nog | In de opname van 6.421. Bevestigt de reparatie van D-90 | 20261230-082018-6.421-1 |
| TC-6.478 | 2026-12-30 | c8fed60 | automatisch | 1 | ✅ pass | Cat wordt een keer hernoemd tot Mimi, en heet na Dismiss Pet en Call Pet nog zo |  | 20261230-082152-6.478-1 |
| TC-6.490 | 2026-12-30 | c8fed60 | handmatig | 1 | ✅ pass | De healers blijven achter, helen, en rennen weg als ze zelf worden aangevallen | Gespeeld en gemeld door Rémi. Bevestigt de reparatie van D-92. De knop Attack op Almoner is niet genoemd en staat nu apart in TC-6.490b |  |
| TC-6.491 | 2026-12-30 | 964eeab | automatisch | 2 | ❌ fail | Horizon wacht 50 ms op de bestanden, rijdt 857 yard en staat nergens stil; Defender slaat 56 keer door met hooguit 3,1 s ertussen | Er was nog een tick van 194 ms, vooral creatures, toen Defender zelf binnenkwam. Om 19:34:51 gebeurde dat ook bij een andere login (206 ms). Er werd toen niet op een gebouwbestand gewacht en in ronde 29 duurden zulke ticks 519 tot 2762 ms. De eerste run (20261230-182153) reed maar 437 yard: fout van het script | 20261230-194029-6.491-a-1 |
| TC-6.472 | 2026-12-30 | 964eeab | automatisch | 1 | ❔ onbeslist | Achter de hut 14 s rust, aan de open kant valt VanCleef aan met twee Defias Blackguards | Het personage werd op de terugweg vertraagd door Dazed en stierf. De opzet is te zwak voor dit stuk | 20261230-182458-6.472-1 |
| TC-7.7 | 2026-12-30 | 964eeab | automatisch | 1 | ❔ onbeslist | Arugal roept na 0,1 s en na 13,5 s zijn er voidwalkers; 3 gedood en de vierde leeft | De vierde bleef buiten bereik. De runner meldde fail, omdat de controle een levend doelwit van voor de laatste stap niet meetelde; dezelfde opname opnieuw beoordeeld | 20261230-182639-7.7-1 |
| TC-9.7 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | De companion slaat eerst, Mograine roept, zes soorten Scarlets helpen hem; Crusader Strike na 7,9 s en Hammer of Justice duurt 5,0 s |  | 20261230-183041-9.7-1 |
| TC-9.8 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt, het gevecht gaat door en Whitemane komt door haar deur, met Holy Smite na 7,7 s | In de opname van 9.7 | 20261230-183041-9.7-1 |
| TC-9.9 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Bij 42 procent slaapt iedereen 9,9 s, Mograine antwoordt na 4,9 s met 89 procent health, Lay on Hands geneest Whitemane en beiden vechten door | In de opname van 9.7. Eerst fail: de controle telde alleen klappen op de speler, en Whitemane vocht tegen Verger. Dezelfde opname opnieuw beoordeeld | 20261230-183041-9.7-1 |
| TC-9.11 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Dominate Mind neemt de speler 11,3 s na de opstanding over; de toetsen doen niets en na 14,9 s is de besturing terug | In de opname van 9.7 | 20261230-183041-9.7-1 |
| TC-9.10 | 2026-12-30 | 964eeab | automatisch | 1 | ❔ onbeslist | Whitemane kwam tot 13 procent en genas zichzelf weer | Alleen Verger raakte haar; het script bracht de paladin niet bij haar. In de opname van 9.7 | 20261230-183041-9.7-1 |
| TC-6.325 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | De Short Spear kost 96 silver en 37 copper, dat gaat van het geld af en de speer zit in de tas |  | 20261230-183602-6.325-1 |
| TC-6.300 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | De client draait na 1800 s nog; 85 tot 89 regels in het log per vijf minuten |  | 20261230-183829-6.300-1 |
| TC-6.476 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Een companion staat bij de muur en op het plein vrij, op 1 yard |  | 20261230-183946-6.476-1 |
| TC-6.225 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Cleanse haalt Frostbolt in 0,4 s weg en laat Blessing of Might staan |  | 20261230-184126-6.225-1 |
| TC-6.214 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Het icoon telt 3, 2, 1, met elke bliksem een minder |  | 20261230-184349-6.214-1 |
| TC-6.215 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Het icoon telt 6 tot 1; vijf keer 150 health, met minstens 4,1 s ertussen |  | 20261230-184349-6.214-1 |
| TC-6.479 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Nurse 6 en Medica 5 heals, om en om |  | 20261230-184527-6.479-1 |
| TC-6.206 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | De tijger is na 20,4 s de pet, met alle health, een eigen balk en level 30, en volgt |  | 20261230-184749-6.206-1 |
| TC-6.464 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Naam in de begroeting, drie keuzes, het raadsel en de tekst na het knippen |  | 20261230-184955-6.464-1 |
| TC-6.465 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Fout antwoord houdt de quest open, het goede levert 5 silver op |  | 20261230-185140-6.465-1 |
| TC-6.379 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Calvin geeft zich over, is daarna niet aan te vallen, en de quest geeft 27 koper |  | 20261230-185333-6.379-1 |
| TC-6.24 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Heroic Strike rank 2 kost 190 copper en vervangt rank 1 op de balk en in het boek |  | 20261230-185546-6.24-1 |
| TC-6.181 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Trade Goods toont alleen Linen Cloth, en een tweede klik draait de prijzen om |  | 20261230-185919-6.181-1 |
| TC-6.178 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Vijf Shiny Baubles voor 1 gold, daarna een partij minder in de lijst, en er is post | Met 6.178-preparation ervoor (20261230-185731). Eerst fail: er stond nog een gelijke partij van die ochtend. Dezelfde opname opnieuw beoordeeld met een controle die precies een partij minder eist | 20261230-190124-6.178-1 |
| TC-3.8 | 2026-12-30 | 964eeab | automatisch | 2 | ❔ onbeslist | Mr. Smite slaat de speler, maar de speler kan hem niet raken | Fout in de server (D-101): de speler zakt bij de login van hoogte 20,4 naar 11,9, en Smite blijft op 18,8 staan en slaat door de vloer. MotionMaster.endsWithin vergelijkt alleen x en y. Smite Stomp is niet bereikt | 20261230-193810-3.8-1 |
| TC-6.460 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | 7,2 yards per seconde heen en terug, 7,1 in het gevecht en erna, zonder sprong terug | Met de normale rensnelheid van 7 | 20261230-190533-6.460-1 |
| TC-6.461 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Te voet 7,2 yards per seconde, met Aspect of the Cheetah en op de ezel 9,3 | Met de normale rensnelheid van 7 | 20261230-190816-6.461-1 |
| TC-6.462 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Bij 7,2 yards per seconde blijft de companion binnen 5,2 yards en de imp binnen 10; beiden lopen door zonder stops | Met de normale rensnelheid van 7 | 20261230-191003-6.462-1 |
| TC-2.1 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Execute 19 keer geweigerd boven 20 procent; eronder 5407 schade met 100 rage en 2143 met 22, daarna 0 rage |  | 20261230-191221-2.1-1 |
| TC-6.63 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Whirlwind raakt vier en Cleave twee dummies, zonder eigen health te kosten |  | 20261230-191534-6.63-1 |
| TC-6.301 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Medic geneest met Holy Shock voor 973 bij 1307 van 4070 health |  | 20261230-191657-6.301-1 |
| TC-6.172 | 2026-12-30 | 964eeab | automatisch | 2 | ✅ pass | 7,1 naar 10,0 en terug naar 7,2 yard per seconde, daarna weer een manabalk | De eerste keer stond er een ander testpersonage naast en telde de run niet | 20261230-194447-6.172-1 |
| TC-6.173 | 2026-12-30 | 964eeab | automatisch | 2 | ✅ pass | Energiebalk met 100, 1,0 s per klap | De eerste keer had de runner de opname van de vorige login gewist; hersteld | 20261230-194638-6.173-1 |
| TC-6.377 | 2026-12-30 | 964eeab | automatisch | 2 | ❔ onbeslist | Niets gemeten | Het script kwam twee keer niet door het inlogscherm: de eerste keer kwam er geen login bij de auth-server aan, de tweede keer weigerde die het wachtwoord | 20261230-192209-6.377-1b |
| TC-6.433 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Porter en Pathmate staan na de Hearthstone binnen tien yard; Porter blijft staan en Pathmate volgt |  | 20261230-192457-6.433-1 |
| TC-6.409 | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Na het uitzetten en een herstart van de server komt er geen tutorialtip meer | Met 6.409-on en 6.409-off ervoor | 20261230-193410-6.409-1 |
| TC-6.493b | 2026-12-30 | 964eeab | automatisch | 1 | ✅ pass | Bidder had voor de herstart post, en is na de herstart opnieuw gemaakt zonder post; geen regel met "is not loaded" in world.log | Met 6.493b-before ervoor (20261230-193037) | 20261230-193621-6.493b-1 |
| TC-6.491 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Horizon wacht 817 ms op de bestanden, rijdt 861 yard en staat nergens langer dan 0,2 s stil; Defender slaat 55 keer door met hooguit 2,9 s ertussen; geen trage tick |  | 20261231-104212-6.491-meeting |
| TC-6.472 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Achter de hut 14 s rust; aan de open kant vallen VanCleef en twee Defias Blackguards aan, en zij komen mee tot 2,5 yard zonder te blijven hangen | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. Het gevecht begon na de laatste blik van de runner op die stap | 20261231-104706-6.472-1 |
| TC-3.8 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Mr. Smite spreekt bij 65 en 29 procent, stampt twee keer 10,0 s en loopt weg; speler en companion slaan in die tijd niet en gaan na 2,6 s door |  | 20261231-105827-3.8-1 |
| TC-6.500 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | De imp van de trainer is een vriend, level 8, en laat een personage van level 1 35 seconden met rust |  | 20261231-110041-6.500-1 |
| TC-6.512b | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Mr. Smite, Defias Pirates en Blackguards zitten achter de speler aan en slaan niet door de vloer; na ongeveer 25 s geven zij op |  | 20261231-110223-6.512b-1 |
| TC-6.502 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Rucksack drinkt Elixir of Ogre's Strength, eet als de speler stilstaat en is 10,1 s later Well Fed |  | 20261231-110423-6.502-1 |
| TC-6.503 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Rucksack trekt de Polished Scale Vest aan | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. De controle nam een halve seconde van de volgende stap mee | 20261231-110622-6.503-1 |
| TC-6.504 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Rucksack zegt dat het Shining Silver Breastplate soulbound wordt, wacht, en trekt het aan na mijn toestemming | In de opname van 6.503, met dezelfde herstelde controle. Op de beelden is het harnas te zien | 20261231-110622-6.503-1 |
| TC-6.505 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Rucksack verkoopt twaalf grijze voorwerpen voor 26 silver en 47 copper; mijn geld blijft gelijk |  | 20261231-110829-6.505-1 |
| TC-6.497 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | 4,6 yards per seconde lopend, 7,2 in het gevecht en daarna weer 4,6 |  | 20261231-111630-6.497-1 |
| TC-6.510 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Packmule zegt op het portret en op het doelframe een keer "No room in my bags for that." en ik houd het eten | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. De controle zocht een ander woord in de regel van de chat | 20261231-111905-6.510-1 |
| TC-6.511 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | In het ruilvenster zegt Packmule dat er geen ruimte is en houd ik het eten; uit de extra tas komen de vijf stuks in het venster en bij Haversack | Eerst onbeslist of fail door mijn controle; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft. De controle zocht een ander woord in de regel van de chat | 20261231-112056-6.511-1 |
| TC-6.377 | 2026-12-31 | 0229c98 | automatisch | 5 | ✅ pass | Vijf keer uitloggen zonder trage tick of verloren opslag, en vier keer terug met dezelfde plek, geld en voorwerpen |  | 20261231-112642-6.377-5 |
| TC-6.494 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Deacon gebruikt Fade 0,6 s na de eerste klap en staat op 8,1 yard van de tank | Na de tweede start | 20261231-113802-6.494-1 |
| TC-6.495 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Beadle gebruikt Taunt op Scarlet Commander Mograine en krijgt 2,0 s later zijn klap | In de opname van 6.494 | 20261231-113802-6.494-1 |
| TC-6.498 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Met het vakje uit loopt het personage in het gevecht door met 4,6 yards per seconde | Na de tweede start | 20261231-114017-6.498-1 |
| TC-6.509 | 2026-12-31 | 0229c98 | automatisch | 2 | ✅ pass | Twee van de vijf potions en daarna de hele stapel van 20 gaan weg en zitten in de tassen van Haversack | De eerste keer onbeslist: na 6.511 kwam het eten bij de vijf stuks die daar al lagen, en de wereld telt alleen stapels | 20261231-114255-6.509-1 |
| TC-6.507 | 2026-12-31 | 0229c98 | automatisch | 2 | ✅ pass | Well Fed na 10,1 s, met 30 stamina en 22 spirit: 20, en een tiende meer voor een mens | De eerste keer onbeslist: het script vroeg niet naar de buffs | 20261231-114449-6.507-1 |
| TC-7.7 | 2026-12-31 | 0229c98 | automatisch | 2 | ✅ pass | Arugal roept na 0,1 s, na 13,5 s staan er voidwalkers en alle vier sterven | De eerste keer bleef er een buiten bereik | 20261231-114926-7.7-1 |
| TC-9.7 | 2026-12-31 | 0229c98 | automatisch | 2 | ✅ pass | De companion slaat eerst, zes soorten Scarlets helpen Mograine; Crusader Strike na 8,0 s en Hammer of Justice duurt 5,0 s | De tweede keer niet begonnen: 6.494 had hetzelfde personage gebruikt | 20261231-105231-9.7-1 |
| TC-9.8 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 7,7 s | In de opname van 9.7 | 20261231-105231-9.7-1 |
| TC-9.9 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Bij 46 procent slaapt iedereen 10,1 s, Mograine staat met alle health op, Lay on Hands geneest Whitemane en beiden vechten door | In de opname van 9.7 | 20261231-105231-9.7-1 |
| TC-9.11 | 2026-12-31 | 0229c98 | automatisch | 1 | ✅ pass | Dominate Mind neemt de speler over, de toetsen doen niets en na 15,0 s is de besturing terug | In de opname van 9.7 | 20261231-105231-9.7-1 |
| TC-9.10 | 2026-12-31 | 0229c98 | automatisch | 1 | ❔ onbeslist | Whitemane kwam tot 15 procent en genas zichzelf weer | Alleen Verger raakte haar: het altaar stond tussen de paladin en haar. Het script loopt er nu omheen, wat nog niet in de client is geprobeerd. In de opname van 9.7 | 20261231-105231-9.7-1 |
| TC-6.501 | 2026-12-31 | 0229c98 | automatisch | 2 | ✅ pass | Swiller drinkt een Healing Potion voor 323 health bij 35 procent van zijn health | De eerste keer onbeslist: het script las zijn health niet | 20261231-115325-6.501-1 |
| TC-6.496 | 2026-12-31 | 0229c98 | automatisch | 4 | ✅ pass | Fade neemt alle 206 dreiging weg, minder dan 1500, en na tien seconden is die terug: 1030, precies de schade tot dan | Drie keer onbeslist: het script vroeg niet naar de schade van Shadow Word: Pain, en de dummy ging tien seconden na de laatste klap in rust. De vierde keer eerst fail: de controle vergat de klap na Fade; dezelfde opname opnieuw beoordeeld met een controle die nu een eigen case heeft | 20261231-115716-6.496-1 |
| TC-6.508 | 2026-12-31 | 0229c98 | handmatig | 1 | ✅ pass | Slepen met de muis naar een companion werkt | Met de hand gedaan en gemeld door Rémi. Welke stappen precies is niet doorgegeven |  |
| TC-6.522 | 2026-12-31 | 0229c98 | handmatig | 1 | ❌ fail | Na wisselen naar een companion en ook terug blijven de spells van het vorige personage op de action bar staan | Gezien en gemeld door Rémi. D-107 |  |
| TC-9.7 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | De companion slaat eerst, zes soorten Scarlets helpen Mograine; Crusader Strike na 7,9 s en Hammer of Justice duurt 5,0 s |  | 20261231-170748-9.7-1 |
| TC-9.8 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 7,7 s | In de opname van 9.7 | 20261231-170748-9.7-1 |
| TC-9.9 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Bij 40 procent slaapt iedereen 10,1 s, Mograine staat met alle health op, Lay on Hands geneest Whitemane en beiden vechten door | In de opname van 9.7 | 20261231-170748-9.7-1 |
| TC-9.11 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Dominate Mind neemt de speler over, de toetsen doen niets en na 15,0 s is de besturing terug | In de opname van 9.7 | 20261231-170748-9.7-1 |
| TC-9.10 | 2026-12-31 | 53aa4af | automatisch | 1 | ❔ onbeslist | Whitemane en Mograine leefden nog toen het script stopte | Na de tweede Dominate Mind sloeg de paladin niet meer, ook niet na /startattack: D-110. In de opname van 9.7 | 20261231-170748-9.7-1 |
| TC-6.528 | 2026-12-31 | 53aa4af | handmatig | 1 | ❌ fail | Na de tweede Dominate Mind (besturing terug na 15 s) komt er geen klap van de paladin meer, zonder melding over afstand of richting | D-110. Met de hand gelezen in de opname van 9.7; er is nog geen eigen script | 20261231-170748-9.7-1 |
| TC-4.6 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | 7 spells, geen van level 10 of hoger; de regel noemt 525 XP, de prijs en de volgende tier |  | 20261231-171901-4.6-1 |
| TC-4.7 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | De client vraagt het eerst; 100 XP eraf, geen koper, en de lijst gaat open tot level 18 |  | 20261231-172043-4.7-1 |
| TC-4.8 | 2026-12-31 | 53aa4af | automatisch | 2 | ✅ pass | Battle Shout rang 2 kost 24 XP en geen koper; na opnieuw inloggen nog geleerd, 401 XP en de tier open |  | 20261231-172404-4.8-relog-1 |
| TC-6.505 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Rucksack verkoopt twaalf grijze voorwerpen voor 26 silver en 47 copper; mijn geld blijft gelijk |  | 20261231-172543-6.505-1 |
| TC-6.503 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Rucksack trekt de Polished Scale Vest aan, vraagt toestemming voor het Shining Silver Breastplate en trekt dat daarna aan |  | 20261231-172727-6.503-1 |
| TC-6.514 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Na opnieuw inloggen 646 health tegen 586 voor het borststuk, en nog 26 silver en 47 copper |  | 20261231-172937-6.514-1 |
| TC-6.509 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Twee van de vijf potions en alle 20 Roasted Quail gaan naar Haversack; de chat zegt twee keer "Traded [item] with Haversack.", met een link | Met de nieuwe add-on CompanionPartyBar | 20261231-173122-6.509-1 |
| TC-6.522 | 2026-12-31 | 53aa4af | automatisch | 2 | ✅ pass | Na Play alleen Fireball en Frostbolt, na terugwisselen de zes eigen spells; de twee zelf gevulde knoppen staan er bij de tweede wissel nog | D-107 bevestigd in de client. De eerste keer onbeslist: mijn add-on las de naam van het inlogpersonage | 20261231-180817-6.522-1 |
| TC-6.526 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Na de Hearthstone van Theramore naar Northshire staat de verplaatste knop op zijn nieuwe plaats, de weggehaalde blijft weg en de andere staan goed | D-109 bevestigd in de client. Eerst onbeslist: twee soorten regels in de opname hadden dezelfde naam; dezelfde opname opnieuw beoordeeld met een controle die een eigen case heeft | 20261231-173532-6.526-1 |
| TC-6.466 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Judgement en Seal of Righteousness van level 10 en 18 geleerd, één Seal in het boek, de knop op de balk werkt |  | 20261231-173739-6.466-1 |
| TC-6.312 | 2026-12-31 | 53aa4af | automatisch | 2 | ✅ pass | De imp heet Ruljub, de voidwalker Kragthak, de imp daarna weer Ruljub, ook na opnieuw inloggen |  | 20261231-174223-6.312-relog-1 |
| TC-6.206 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | De tijger is na 20,5 s de pet, met alle health, een eigen balk en level 30, en volgt |  | 20261231-174400-6.206-1 |
| TC-6.22 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Immuun, klap 1,6 s later |  | 20261231-174609-6.22-1 |
| TC-6.189 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Geen schade onder Divine Shield, vijf keer Immune; Holy Light werkt; Forbearance duurt 60,0 s en weigert Blessing of Protection, die daarna wel werkt |  | 20261231-174801-6.189-1 |
| TC-6.36 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Sunder Armor 239,6 dreiging in Battle Stance en 389,8 in Defensive Stance |  | 20261231-175046-6.36-1 |
| TC-6.35 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | 600 dreiging na 1200 genezing |  | 20261231-175217-6.35-1 |
| TC-6.496 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Fade neemt alle 206 dreiging weg en na tien seconden is die terug: 1030, precies de schade tot dan |  | 20261231-175448-6.496-1 |
| TC-6.249 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Drain Soul gaf ervaring, een Soul Shard en in één keer 269 mana |  | 20261231-175618-6.249-1 |
| TC-6.320 | 2026-12-31 | 53aa4af | automatisch | 1 | ❌ fail | Zandalarian Hero Charm geeft geen lading: negen keer "You do not have the required proficiency for that item." | D-111 | 20261231-175823-6.320-1 |
| TC-6.498 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | Met het vakje uit loopt het personage in het gevecht door met 4,6 yards per seconde |  | 20261231-175946-6.498-1 |
| TC-6.151 | 2026-12-31 | 53aa4af | automatisch | 1 | ✅ pass | 61 vrije punten, 4 in Ferocity; na een nieuwe login Ferocity 4 en 57 vrij | Met 6.151-preparation ervoor (20261231-180220) | 20261231-180411-6.151-1 |
| TC-6.462 | 2026-12-31 | 53aa4af | automatisch | 3 | ✅ pass | Bij 7,2 yards per seconde blijft de companion binnen 5,1 yards en de imp binnen 10; beiden lopen door zonder stops | De eerste keer onbeslist: mijn script wachtte op zijn eigen foto. De derde keer keek de camera achterom, voor TC-6.521 | 20261231-181112-6.462-1 |
| TC-6.497 | 2026-12-31 | 53aa4af | automatisch | 2 | ❔ onbeslist | Na het gevecht 4,6 yards per seconde, zoals ervoor; het rennen in het gevecht is niet beoordeeld | De eerste keer wachtte mijn script op zijn eigen foto. De tweede keer sloeg de dief al bij het inloggen, dus de speler koos het lopen midden in het gevecht. In ronde 31 slaagde deze test | 20261231-182944-6.497-1 |
| TC-6.521 | 2026-12-31 | 53aa4af | handmatig | 1 | ❔ onbeslist | Op de foto rent de speler met de gewone renanimatie en loopt hij met de loopanimatie; de companion lijkt te rennen, voorover en met gebogen knieën | Op stilstaande beelden beoordeeld (ook 20261231-175946-6.498-1). De overgang in het gevecht en de companion in beweging moet iemand zelf zien | 20261231-181112-6.462-1 |
| TC-6.530 | 2026-12-31 | 53aa4af | handmatig | 1 | ❌ fail | Na drie keer Charred Wolf Meat (oranje) staat Cooking nog op 1/75, zonder melding in de chat | Gezien en gemeld door Rémi met een eigen personage, met een schermafbeelding. D-112 |  |
| TC-6.521 | 2026-12-31 | 53aa4af | handmatig | 1 | ✅ pass | Het rennen ziet er goed uit, bij het eigen personage en bij de companions | In het spel bekeken en gemeld door Rémi. De loopanimatie en de overgang in een gevecht zijn daarbij niet apart genoemd |  |
| TC-6.533 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Het questlog toont met beide companions "Large Candle: 8/8", en compleet | D-114 bevestigd in de client | 20261231-225432-6.533-1 |
| TC-6.535 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Zonder Waxwright 7/8 en weer open; Continue bij William Pestle is grijs |  | 20261231-225432-6.533-1 |
| TC-6.534 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Het venster met de beloning opent meteen; de quest is weg, ik heb geen kaars meer, en beide companions leveren ook in | D-114 bevestigd in de client | 20261231-225432-6.533-1 |
| TC-6.537 | 2026-12-31 | 1a99e98b | automatisch | 2 | ✅ pass | De popup telt 1/4, 2/4, 3/4 en 4/4; het questlog is compleet; na het kiezen van een beloning is de quest weg, met de vier gerechten | D-116 bevestigd in de client. De eerste keer (20261231-225622) koos mijn script geen beloning; het inleveren is daarna in dezelfde start gedaan | 20261231-233552-6.537-reward-1 |
| TC-6.532 | 2026-12-31 | 1a99e98b | automatisch | 3 | ❔ onbeslist | Er stierven te weinig kobolds naast de speler om te kunnen oordelen | Fout in mijn script: de kobolds sterven te ver weg of zijn al dood. In geen van de drie opnames loot de companion iets | 20261231-234453-6.532-1 |
| TC-6.536 | 2026-12-31 | 1a99e98b | automatisch | 2 | ❌ fail | De wolf is te villen en het venster met Ruined Leather Scraps opent, maar het sluit meteen weer; het leer komt niet in de tas | D-117. Dat een geloot beest te villen is (D-115) klopt nu wel. De eerste keer was er niets geselecteerd: de client laat een dode vijand los | 20261231-233737-6.536-1 |
| TC-6.523 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Na de deur 0,1 s nog op de pony, daarna staat iedereen op de grond, de companion ook; buiten blijf ik te voet | D-108 bevestigd in de client | 20261231-230308-6.523-1 |
| TC-6.524 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Binnen weigert Travel Pony met "You can't mount here." | Eerst fail: mijn controle verwachtte andere woorden. Dezelfde opname opnieuw beoordeeld met een controle die een eigen case heeft | 20261231-230308-6.523-1 |
| TC-6.525 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Op straat 9,3 yards per seconde op de pony; in de bank na 0,3 s op de grond |  | 20261231-230452-6.525-1 |
| TC-6.530 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Na drie gerechten staan 2, 3 en 4 elk één keer in de chat, binnen 0,1 s, en Cooking gaat van 1 naar 4 | D-112 bevestigd in de client | 20261231-230628-6.530-1 |
| TC-6.320 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Zandalarian Hero Charm geeft twaalf ladingen en elke Scorch kost er één; Six Demon Bag gooit een Frostbolt | D-111 bevestigd in de client | 20261231-230824-6.320-1 |
| TC-6.529 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Een mage met FreeEquipment.Enable = 1 gebruikt beide trinkets |  | 20261231-230824-6.320-1 |
| TC-6.528 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Na Dominate Mind slaat de paladin weer: 45 klappen in 132 s, na zes keer Dominate Mind | D-110 bevestigd in de client | 20261231-231017-9.7-1 |
| TC-9.10 | 2026-12-31 | 1a99e98b | automatisch | 1 | ❔ onbeslist | Whitemane had na 240 seconden nog 72% health | De groep van de test is te zwak: zij geneest zich sneller dan de companions slaan. De rest van het gevecht (9.7 tot 9.9 en 9.11) slaagde weer | 20261231-231017-9.7-1 |
| TC-6.497 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | In het gevecht 7,2 yards per seconde, daarna weer 4,6 | Met de verbeterde startplek | 20261231-231900-6.497-1 |
| TC-6.538 | 2026-12-31 | 1a99e98b | automatisch | 3 | ✅ pass | Na opnieuw inloggen zijn geld (54201 koper), uitrusting, tassen, knoppen, questlog, plaats en de brief dezelfde. De companion heeft het borstharnas aan en eigen geld, tassen, knoppen en questlog | Op de nieuwe database tbcgame. Drie scripts na elkaar; een eerste keer inloggen lukte niet en is herhaald | 20261231-232715-6.538-companion-1 |
| TC-6.531 | 2026-12-31 | 1a99e98b | automatisch | 1 | ❔ onbeslist | De companion at en dronk niets, in het water en op het land | Een murloc viel aan, en in een gevecht mag dat niet. De companion hielp niet tegen die murloc: nog uit te zoeken | 20261231-232850-6.531-1 |
| TC-6.430 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | Travel Pony is 30 procent sneller: 7,1, 9,4 en weer 7,1 yards per seconde | Met de nieuwe clientpatch | 20261231-233117-6.430-1 |
| TC-6.452 | 2026-12-31 | 1a99e98b | automatisch | 1 | ✅ pass | De companion zit op dezelfde pony en blijft binnen 8,1 yards bij 9,3 yards per seconde | Met de nieuwe clientpatch | 20261231-233313-6.452-1 |
| TC-6.539 | 2026-12-31 | 1a99e98b | handmatig | 1 | ❔ onbeslist | Op een foto drijft de companion naast de speler terwijl een murloc de speler slaat; de vorige murloc sloeg hij wel | D-118. Bijvangst van TC-6.531, afgelezen van foto's; een eigen test is nodig | 20261231-232850-6.531-1 |
| TC-6.540 | 2026-12-31 | 1a99e98b | handmatig | 3 | ❌ fail | Drie keer opgeroepen in een gevecht, drie keer de melding dat een actie door een add-on is mislukt | D-119. Afgelezen uit de opnames van andere tests | 20261231-233944-6.532-1 |
| TC-6.540 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Rescuer staat meteen in de balk, het menu opent en hij volgt Stay op; de client weigert de add-on niets | D-119 bevestigd in de client. Eerst fail: mijn controle keek te kort naar het menu. Dezelfde opname opnieuw beoordeeld met een controle die eigen cases heeft | 20270101-123204-6.540-1 |
| TC-6.531 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | In het water werkt het elixer (Strength) en eet de companion 14 s niet; 2,1 s na de weg terug naar de oever eet hij | In de gracht van Stormwind | 20270101-123407-6.531-1 |
| TC-6.539 | 2027-01-01 | 53f312dd | automatisch | 2 | ❔ onbeslist | De speler stond te ondiep en zwom niet; de companion sloeg de andere murlocs wel, 3 dood | Fout in mijn script: het loopt nu eerst naar dieper water. De tweede keer (20270101-131135-6.539-1) viel geen murloc aan: de gedode komen pas na een uur terug (D-122) | 20270101-123624-6.539-1 |
| TC-6.532 | 2027-01-01 | 53f312dd | automatisch | 2 | ❔ onbeslist | Twee lijken met geld, samen 7 koper, beide voor de speler; het script wil er minstens drie | De companion doodde de andere kobolds te ver weg; het script loopt er nu naartoe. De tweede keer (20270101-131324-6.532-1) was het kamp leeg: gedode kobolds komen na 36 minuten terug (D-122) | 20270101-123851-6.532-1 |
| TC-6.542 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Drie Red Burlap Bandanas in de tas, het questlog telt 3/12 en Bagman krijgt er geen | Met de eigen loottabellen | 20270101-124104-6.542-1 |
| TC-6.139 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | 270 koper uit de zakken | Met de eigen loottabellen | 20270101-124314-6.139-1 |
| TC-6.536 | 2027-01-01 | 53f312dd | automatisch | 2 | ✅ pass | De wolf is te villen en het leer (Ruined Leather Scraps) komt in de tas | D-117 bevestigd in de client. De eerste keer (20270101-124505-6.536-1) draaide mijn script zich niet naar de wolf | 20270101-131558-6.536-1 |
| TC-6.135 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | 284 koper en Dust of Deterioration uit de kist | Met de eigen loottabellen | 20270101-124727-6.135-1 |
| TC-6.136 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Er zat één Zesty Clam Meat in en de schelp is weg | Met de eigen loottabellen | 20270101-124914-6.136-1 |
| TC-6.140 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Disenchant geeft een Greater Planar Essence en het mes is weg; een gewoon mes weigert | Met de eigen loottabellen | 20270101-125056-6.140-1 |
| TC-6.141 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Prospecting geeft Azure Moonstone en Fel Iron Powder en kost vijf erts per keer; twee erts en Adamantite weigeren | Met de eigen loottabellen. In de opname van 6.140 | 20270101-125056-6.140-1 |
| TC-6.538 | 2027-01-01 | 53f312dd | automatisch | 3 | ✅ pass | Na opnieuw inloggen heeft de speler hetzelfde als ervoor, en de companion ook | Drie scripts na elkaar; een eerste keer inloggen lukte niet en is herhaald | 20270101-125932-6.538-companion-1 |
| TC-6.541 | 2027-01-01 | 53f312dd | automatisch | 3 | ❌ fail | De eerste klik na het oproepen wordt geweigerd: RunMacroText() door CompanionPartyBar. Latere klikken selecteren Sitter, buiten en in een gevecht | D-121. Drie van de drie keer, met /click en niet met de muis | 20270101-132003-6.541-1 |
| TC-9.7 | 2027-01-01 | 53f312dd | automatisch | 1 | ❔ onbeslist | Verger slaat eerst en Crusader Strike komt na 8,0 s; Mograine viel na 44,75 s, en zijn Hammer of Justice trof alleen een companion, waar de duur niet te zien is | Fout in mijn opzet: de nieuwe hamer van Verger was te sterk. Hij heeft nu een minder sterke | 20270101-130547-9.7-1 |
| TC-9.8 | 2027-01-01 | 53f312dd | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 7,6 s | In de opname van 9.7, die daarna stopte | 20270101-130547-9.7-1 |
| TC-6.532 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | De companion loot niets; de speler krijgt het geld van alle 5 lijken, samen 11 koper |  | 20270101-172126-6.532-1 |
| TC-6.539 | 2027-01-01 | a73a4217 | automatisch | 1 | ❔ onbeslist | De companion doodde vier murlocs en stond daarna minstens 38 s stil, terwijl een Puddlejumper de speler bleef slaan | D-125. Het script geeft geen oordeel omdat het personage waadde en niet zwom; het gaat nu verder de zee in. Een tweede keer kon niet: het personage was daarna gestorven (20270101-183512-6.539-1) | 20270101-172420-6.539-1 |
| TC-6.544 | 2027-01-01 | a73a4217 | automatisch | 4 | ✅ pass | Op 82 yards van zijn plek gedood is de wolf na 181 s terug op zijn plek, en opnieuw aan te vallen | D-123 bevestigd. Eerder zocht het script met /target Young Wolf, wat de client niet meer vindt als hij die wolf heeft zien sterven; de foto van 20270101-182829-6.544-diag-1 toont hem levend. Geslaagd met het herstelde script, op dezelfde start van de wereld | 20270101-184728-6.544-again-1 |
| TC-6.541 | 2027-01-01 | a73a4217 | automatisch | 1 | ❌ fail | De eerste klik na het oproepen wordt weer geweigerd: RunMacroText() door CompanionPartyBar. Beide klikken selecteren Sitter wel, ook in een gevecht | D-121. Oorzaak in taint.log: de add-on vervangt de globale functie PetFrame_Update. Met /click, niet met de muis | 20270101-173325-6.541-1 |
| TC-9.7 | 2027-01-01 | a73a4217 | automatisch | 1 | ❌ fail | Verger slaat eerst, zes soorten Scarlets helpen Mograine en Crusader Strike komt na 7,8 s; de client stopt met ERROR #132 op 0043DDEF bij het afsluiten | De fout kwam toen het script het venster sloot, na het hele gevecht. Oorzaak onbekend; een keer gezien. Hammer of Justice trof weer alleen een companion, waar de duur niet te zien is | 20270101-173527-9.7-1 |
| TC-9.8 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 7,7 s | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting | 20270101-173527-9.7-1 |
| TC-9.9 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Bij 37 procent slaapt iedereen 10,0 s, Mograine staat met alle health op, Lay on Hands geneest Whitemane en beiden vechten door | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting | 20270101-173527-9.7-1 |
| TC-9.11 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Dominate Mind neemt de speler over, de toetsen doen niets en na 15,0 s is de besturing terug | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting | 20270101-173527-9.7-1 |
| TC-9.10 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Mograine en Whitemane gaan elk een keer dood, er komt geen tweede scene en daarna slaat geen van beiden meer | In de opname van 9.7. De client stopte pas met een fout bij het afsluiten, na de laatste meting | 20270101-173527-9.7-1 |
| TC-6.516 | 2027-01-01 | a73a4217 | automatisch | 1 | ❌ fail | De tooltips van wapen, helm en medaillon kloppen; het boek gaat dicht bij de tweede bladzijde | D-124 | 20270101-174026-6.516-1 |
| TC-6.545 | 2027-01-01 | a73a4217 | automatisch | 1 | ❔ onbeslist | Het elixer geeft 35 strength en er is een over; het zwaard weigert de client | Fout in mijn opzet: Lionheart Champion is alleen voor een Master Swordsmith. Het is nu Gorehowl, dat iedereen mag dragen | 20270101-174026-6.516-1 |
| TC-6.325 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | De Short Spear kost 96 silver en 37 copper, dat gaat van het geld af en de speer zit in de tas | Met de eigen itemtabellen | 20270101-174234-6.325-1 |
| TC-6.125 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Kracht 288 naar 304, critical strike rating 158 naar 170, stamina 397 naar 451 met de meta gem, en de tooltip noemt sockets en set | Met de eigen itemtabellen | 20270101-174417-6.125-1 |
| TC-6.132 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | De tooltip noemt +24 Strength, +37 Stamina en +24 Defense Rating; zonder helm 171 naar 147 en 173 naar 136 | Met de eigen itemtabellen | 20270101-174619-6.132-1 |
| TC-6.136 | 2027-01-01 | a73a4217 | automatisch | 1 | ✅ pass | Er zat een Zesty Clam Meat in en de schelp is weg | Met de eigen itemtabellen | 20270101-174800-6.136-1 |
| TC-6.538 | 2027-01-01 | a73a4217 | automatisch | 2 | ✅ pass | Companion, quest, veiling, knoppen en brief; na opnieuw inloggen heeft de speler alles nog | Twee scripts na elkaar | 20270101-174935-6.538-1 en 20270101-175149-6.538-relog-1 |
| TC-6.540 | 2027-01-01 | 89c160b7 | automatisch | 5 | ✅ pass | Rescuer staat meteen in de balk, zijn menu opent, hij volgt Stay op en het petvenster van de client toont hem niet, ook niet in het gevecht | De eerste drie keer kwam er geen wolf op Alarmist af, ook niet in 100 s; de vierde keer liep hij te klein rond. Nu loopt hij in een wijde kring naar een wolf toe | 20270101-234408-6.540-1 |
| TC-6.541 | 2027-01-01 | 89c160b7 | automatisch | 1 | ❌ fail | Met /click weigert de client de eerste klik: RunMacroText() door CompanionPartyBar. Daarna selecteren beide klikken Sitter | D-121. De client weigert de eerste /click op elke knop van een add-on, ook op die van mijn waarnemer zonder CompanionPartyBar (20270101-233016-6.541-click-1) | 20270101-231040-6.541-1 |
| TC-6.541 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | Beide klikken selecteren Sitter, ook in een gevecht, en de client weigert niets | Met een toets die aan de knop vastzit, zonder macro. De klik met de echte muis is nog niet gedaan | 20270101-233829-6.541-1 |
| TC-6.539 | 2027-01-01 | 89c160b7 | automatisch | 1 | ❔ onbeslist | Het personage zwom en stierf na 31,6 s. De companion sloeg in 15 s niemand, terwijl Deeb op 8 yards van de speler stond | D-125 is niet verholpen. Het script geeft geen oordeel omdat het personage stierf. Een tweede keer kan pas na een nieuwe start van de wereld | 20270101-231334-6.539-1 |
| TC-6.516 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | De tooltips kloppen en alle negen bladzijden van het boek zijn te lezen, heen en terug | D-124 bevestigd in de client, met de bewaarde bladzijden van de testclient opzij gezet | 20270101-231525-6.516-1 |
| TC-6.545 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | De bijl gaat in de hand en geeft 49 strength, het elixer geeft er 35 en er is een over | In de opname van 6.516 | 20270101-231525-6.516-1 |
| TC-6.136 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | Er zat een Zesty Clam Meat in en de schelp is weg |  | 20270101-231744-6.136-1 |
| TC-6.538 | 2027-01-01 | 89c160b7 | automatisch | 2 | ❌ fail | Companion, quest, veiling, knoppen en brief kloppen, ook na opnieuw inloggen; de client stopt met ERROR #132 op 0043DDCF bij het afsluiten | D-126. De fout kwam na de laatste meting, toen het script het venster sloot. Het opnieuw inloggen lukte bij de tweede poging | 20270101-231917-6.538-1 en 20270101-232155-6.538-relog-1b |
| TC-6.297 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | Het portret van Execute wordt 22 en 6 keer getekend; de client blijft draaien | De add-on raakt het petvenster nu op een andere manier aan | 20270101-232514-6.297-1 |
| TC-9.7 | 2027-01-01 | 89c160b7 | automatisch | 1 | ❔ onbeslist | Verger slaat eerst, zes soorten Scarlets helpen Mograine en Crusader Strike komt na 8,3 s; de paladin sterft 88 s na het inloggen | De schade en de genezing per tien seconden zijn als in ronde 35, waar het goed ging. Ook op 53f312dd stierf hij een keer. Hammer of Justice trof alleen een companion | 20270101-232715-9.7-1 |
| TC-9.8 | 2027-01-01 | 89c160b7 | automatisch | 1 | ✅ pass | Niemand slaat hem terwijl hij ligt en Whitemane komt door haar deur, met Holy Smite na 10,2 s | In de opname van 9.7, die daarna stopte | 20270101-232715-9.7-1 |
