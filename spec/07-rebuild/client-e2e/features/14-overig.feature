# language: nl
@p0_client @overig
Functionaliteit: Overig werk zonder eigen testpersonage

  Regel: Beroepen, log en prestaties

    @TC-O.4 @handmatig
    Scenario: Ertsaders wisselen van plek
      Gegeven een personage met mining loopt een mijnroute in Elwynn of Westfall
      Als ik een ader mijn
      Dan verschijnt de volgende ader op dezelfde of een andere plek

    @TC-O.5 @auto @companion
    Scenario: Het gevechtslog loopt door
      Als ik samen met een companion vecht
      Dan blijft het gevechtslog nieuwe regels tonen

    @TC-O.10 @handmatig @companion
    Scenario: Geen haperingen met companions
      Gegeven "TickMetrics = 1" staat aan en ik heb 3 tot 5 companions
      Als ik tien minuten speel
      Dan zijn er geen merkbare haperingen
      En staan er meetregels in "logs/world.log"

  Regel: Het karakterscherm en de wereldgrens volgen CMaNGOS

    @TC-A.1 @handmatig
    Scenario: Door de wereld vallen
      Gegeven mijn personage valt onder de grond
      Als het lager komt dan 500 yard onder het nulpunt van de kaart
      Dan sterft het personage en staat het als geest bij het dichtstbijzijnde kerkhof

    @TC-A.2 @handmatig
    Scenario: De volgorde op het karakterscherm
      Als ik inlog met een account met meerdere personages
      Dan staan de personages in de volgorde waarin ze zijn gemaakt

  Regel: Een kettingspell springt over

    @TC-6.64 @auto @shaman
    Scenario: Chain Lightning springt naar drie dummies
      Gegeven personage "Chainbolt" heeft een Theramore Combat Dummy als doelwit
      Als ik Chain Lightning gebruik
      Dan krijgen drie dummies schade
      En doet elke sprong ongeveer 70% van de vorige, tenzij een klap een crit is

  Regel: Een gedragen item is van zijn drager

    @TC-6.76 @auto
    Scenario: Soulbound na het aantrekken
      Gegeven ik heb een wapen met "Binds when equipped" in mijn tas
      Als ik het aantrek
      Dan staat er "Soulbound" in de tooltip
      En vraagt gif op dat wapen niet of het item gebonden mag worden

  Regel: Bonussen en enchants van gedragen items tellen mee

    @TC-6.91 @auto @mage
    Scenario: Spell damage van een ring
      Gegeven personage "Spellpower" draagt een ring met 1000 en een ring met 33 spell damage
      En heeft een Theramore Combat Dummy als doelwit
      Dan toont het karaktervenster 1033 Bonus Damage bij Spell
      Als ik Fire Blast gebruik
      Dan doet die ongeveer 1100 tot 1230 schade, of anderhalf keer zoveel bij een crit
      Als ik de ring met 1000 uittrek en Fire Blast opnieuw gebruik
      Dan toont het karaktervenster 33 Bonus Damage
      En doet Fire Blast ongeveer 680 tot 800 schade

    @TC-6.92 @auto @warrior
    Scenario: Crusader op een zwaard
      Gegeven personage "Crusader" draagt Grand Marshal's Longsword
      Als ik Enchant Weapon - Crusader op het zwaard gebruik
      Dan staat "Crusader" in groen in de tooltip van het zwaard
      Als ik een paar minuten op een dummy sla
      Dan krijg ik af en toe 15 seconden de buff Holy Strength, op level 70 met 60 strength

    @TC-6.93 @auto @warrior
    Scenario: Een slijpsteen en een enchant na uitloggen
      Gegeven het zwaard van "Crusader" heeft de enchant Crusader
      Als ik Adamantite Sharpening Stone op het zwaard gebruik
      Dan stijgt de schade in het karaktervenster met 12
      Als ik uitlog en weer inlog zonder de server te herstarten
      Dan heeft het zwaard beide enchants nog
      En loopt de tijd van de slijpsteen door waar die was gebleven

  Regel: Ratings veranderen het gevecht

    @TC-6.94 @auto @mage
    Scenario: Een spell geeft een critical hit
      Gegeven ik ben ingelogd als "Spellhaste" op tester9
      Dan toont het karaktervenster bij Spell ongeveer 8 procent crit
      Als ik de eerste rang van Fireball blijf gebruiken op de dummy
      Dan geeft ongeveer een op de twaalf een critical hit van anderhalf keer de gewone schade

    @TC-6.95 @auto @mage
    Scenario: Spell haste verkort de casttijd
      Gegeven ik ben ingelogd als "Spellhaste" op tester9
      Als ik Fireball gebruik
      Dan duurt de castbalk ongeveer 3,2 seconden in plaats van 3,5
      En klopt de casttijd in de tooltip daarmee

    @TC-6.96 @auto @hunter
    Scenario: Een boog schiet op zijn eigen snelheid
      Gegeven ik ben ingelogd als "Longshot" op tester9 met een boog van 2,9 seconden en een quiver
      Dan toont het karaktervenster bij Ranged een snelheid van 2,52
      Als ik Auto Shot aanzet
      Dan zit er ongeveer tweeenhalve seconde tussen twee schoten

    @TC-6.97 @auto @warrior
    Scenario: Defense, dodge en parry rating
      Gegeven ik ben ingelogd als "Defender" op tester9
      Dan toont het karaktervenster bij Defenses 350 + 60 defense
      En ongeveer 7,9 procent dodge, 7,4 procent parry en 18,3 procent block
      Als ik de broek uittrek
      Dan dalen defense en dodge meteen

  Regel: Schoten en werpwapens gebruiken het afstandswapen

    @TC-6.99 @auto @hunter
    Scenario: Schoten doen de schade van de boog
      Gegeven ik ben ingelogd als "Marksman" op tester9
      Dan toont het karaktervenster bij Ranged een schade van 332 tot 477
      Als ik Aimed Shot, Steady Shot en Arcane Shot op de dummy gebruik
      Dan doet Aimed Shot zonder critical hit ongeveer 1200 tot 1350 schade
      En Steady Shot ongeveer 380 tot 520
      En Arcane Shot ongeveer 320
      En vliegt er bij elk schot een pijl en daalt het aantal pijlen met een

    @TC-6.100 @auto @rogue
    Scenario: Een werpwapen slijt
      Gegeven ik ben ingelogd als "Thrower" op tester9 met Nethershrike
      Als ik Throw op de dummy gebruik
      Dan doet de worp zonder critical hit ongeveer 107 tot 149 schade
      En vliegt het werpwapen naar de dummy
      En daalt de durability van Nethershrike per worp met een

    @TC-6.101 @auto @mage
    Scenario: Een toverstok blijft schieten
      Gegeven ik ben ingelogd als "Wandshot" op tester9 met Flawless Wand
      Als ik Shoot op de dummy gebruik
      Dan volgt na een halve seconde een schot en daarna elke 1,7 seconde een nieuw schot
      En doet elk schot zonder critical hit ongeveer 140 tot 259 Arcane-schade
      Als ik Fire Blast gebruik of ga lopen
      Dan stopt de toverstok en dooft de knop Shoot

    @TC-6.102 @auto @hunter
    Scenario: Auto Shot wacht op lopen en casten
      Gegeven ik ben ingelogd als "Marksman" op tester9 en Auto Shot staat aan op de dummy
      Als ik opzij loop
      Dan vliegt er geen pijl zolang ik loop
      En schiet mijn personage een halve seconde na het stilstaan weer verder
      Als ik Auto Shot uit en meteen weer aan zet
      Dan komt het volgende schot niet eerder dan normaal

  Regel: Wapenspells van vijanden tellen hun wapen mee

    @TC-6.103 @auto @warrior
    Scenario: Heroic Strike van een Razormane Defender
      Gegeven ik ben ingelogd als "Struck" op tester9 en vecht met een Razormane Defender
      Dan doet zijn Heroic Strike ongeveer 38 tot 50 schade (wapen, bonus en twee per level), meer dan zijn gewone slag
      En ontwijk, pareer of blok ik zo'n Heroic Strike af en toe
      En licht Revenge daarna op

  Regel: Een directe slag telt de soort van het wapen, en kapotte uitrusting geeft niets

    @TC-6.107 @auto @rogue
    Scenario: Sinister Strike met een snel zwaard
      Gegeven ik ben ingelogd als "Quickblade" op tester9 naast een Theramore Combat Dummy
      Als ik een aantal keren Sinister Strike gebruik
      Dan doet een gewone treffer 238 tot 300 schade en een kritieke het dubbele

    @TC-6.108 @auto @zonder-klik @warrior
    Scenario: Kapotte uitrusting repareren
      Gegeven ik ben ingelogd als "Wornout" op tester9 met een kapot zwaard en een kapot borststuk
      Dan toont het karakterscherm ongeveer 6287 armor en 74 tot 76 schade
      Als ik alles laat repareren bij Piter Verance
      Dan stijgt de armor meteen met 1450 en de schade naar ongeveer 231 tot 344

    @TC-6.109 @handmatig @warrior
    Scenario: Vechten slijt de uitrusting
      Gegeven in conf/local-mangosd.conf staat DurabilityLossChance.Damage = 100 en de server is herstart
      Als ik met "Wornout" na de reparatie een minuut op een Theramore Combat Dummy sla
      Dan verliest het zwaard, schild, borststuk of de gordel af en toe een punt duurzaamheid, zichtbaar in de tooltip

  Regel: Een wapen met "Chance on hit" doet wat de tooltip zegt

    @TC-6.110 @auto @warrior
    Scenario: Thunderfury
      Gegeven ik ben ingelogd als "Proccer" op tester9 met Thunderfury in de hand
      Als ik een minuut op een Theramore Combat Dummy sla
      Dan staat Thunderfury ongeveer zes keer met natuurschade in het gevechtslog
      En krijgt de dummy de debuff Thunderfury

    @TC-6.111 @auto @warrior
    Scenario: Flurry Axe en Skullforge Reaver
      Gegeven "Proccer" heeft de Flurry Axe in de hand
      Als ik twee minuten op een Theramore Combat Dummy sla
      Dan volgt af en toe meteen een extra slag
      Als ik daarna de Skullforge Reaver gebruik
      Dan krijgt de dummy af en toe een schaduwdebuff en win ik daar health uit

  Regel: Trinkets, talenten, seals en schilden reageren op een treffer

    @TC-6.112 @auto @warrior
    Scenario: Flurry en Deep Wounds
      Gegeven ik ben ingelogd als "Flurried" op tester10
      Als ik een minuut op een Theramore Combat Dummy sla
      Dan verschijnt na een kritieke slag de buff Flurry en volgen de slagen sneller op elkaar
      En verdwijnt Flurry na drie slagen zonder kritieke treffer
      En krijgt de dummy de debuff Deep Wound, die elke paar seconden schade doet

    @TC-6.113 @auto @rogue
    Scenario: Trinkets met een kans per treffer
      Gegeven "Trinketeer" op tester10 draagt Dragonspine Trophy en Romulo's Poison Vial
      Als ik vijf minuten op een Theramore Combat Dummy sla
      Dan staat Romulo's Poison enkele keren met natuurschade in het gevechtslog
      En verschijnt enkele keren tien seconden de buff Haste, waarmee ik sneller sla
      En verschijnt Haste nooit vaker dan eens in de twintig seconden

    @TC-6.114 @auto @shaman
    Scenario: Lightning Shield slaat drie keer terug
      Gegeven ik val met "Stormshield" op tester10 een Razormane Defender aan met Lightning Shield aan
      Als de Defender mij drie keer raakt
      Dan krijgt hij drie keer natuurschade van Lightning Shield
      En is de buff daarna weg

    @TC-6.115 @auto @paladin
    Scenario: Seal of Command
      Gegeven "Commander" op tester10 heeft Seal of Command actief
      Als ik een minuut op een Theramore Combat Dummy sla en de seal op tijd vernieuw
      Dan staat Seal of Command ongeveer zeven keer met heilige schade in het gevechtslog

  Regel: Talenten en buffs veranderen alleen hun eigen spells

    @TC-6.116 @auto @mage
    Scenario: Improved Fireball
      Gegeven ik sta met "Pyromancer" op tester10 bij een Theramore Combat Dummy
      Als ik Fireball en daarna Frostbolt gebruik
      Dan duren beide castbalken 3 seconden
      En noemt de tooltip van Fireball ook 3 seconden in plaats van 3,5
      En heeft Fire Blast een cooldown van 6,5 seconden

    @TC-6.117 @auto @mage
    Scenario: Clearcasting en Presence of Mind gelden voor één spell
      Gegeven "Pyromancer" gebruikt Fireball tot Clearcasting verschijnt
      Als ik nog een Fireball gebruik
      Dan kost die geen mana en is Clearcasting weg
      Als ik Presence of Mind en daarna Fireball gebruik
      Dan heeft die Fireball geen castbalk en duurt de volgende weer 3 seconden
      En begint de cooldown van Presence of Mind pas na die Fireball

    @TC-6.118 @auto @warrior
    Scenario: Improved Heroic Strike
      Gegeven ik sla met "Heroics" op tester10 op een Theramore Combat Dummy
      Als ik Heroic Strike gebruik
      Dan kost die 12 rage in plaats van 15

    @TC-6.119 @auto @priest
    Scenario: Langere pijn, sterker schild en Inner Focus
      Gegeven ik sta met "Innerfocus" op tester10 bij een Theramore Combat Dummy
      Als ik Shadow Word: Pain gebruik
      Dan duurt de debuff 24 seconden in plaats van 18
      Als ik Inner Focus en daarna twee keer een spell gebruik
      Dan kost alleen de eerste geen mana

    @TC-6.120 @auto @rogue
    Scenario: Cold Blood
      Gegeven "Coldblood" op tester10 heeft vijf combopunten op een Theramore Combat Dummy
      Als ik Cold Blood en daarna Eviscerate gebruik
      Dan is Eviscerate kritiek en is Cold Blood weg

    @TC-6.121 @auto @rogue
    Scenario: De cooldown van Stealth begint aan het einde
      Gegeven "Vanisher" op tester7 is langer dan tien seconden in Stealth
      Als ik Stealth uitzet
      Dan loopt de cooldown op de knop vanaf dat moment
      En kan ik Stealth daarna weer gebruiken

  Regel: Talenten en rassentrekken veranderen de eigen waarden

    @TC-6.122 @auto @rogue
    Scenario: Wapenspecialisatie telt alleen voor het eigen wapen
      Gegeven "Weaponwise" op tester11 draagt Latro's Shifting Sword en het karaktervenster toont expertise 8
      Als ik Sharp Bowie Knife in de rechterhand neem
      Dan is de expertise 0 en stijgt de kritieke kans van circa 4,0% naar circa 8,7%

    @TC-6.123 @auto @warlock
    Scenario: Demonic Embrace geeft stamina en health
      Gegeven "Lifetap" op tester heeft hoogstens 4070 health
      Als ik met "Embraced" op tester11 inlog
      Dan toont het karaktervenster 87 stamina en is de health hoogstens 4180

    @TC-6.124 @auto @warlock
    Scenario: Health uit een talent blijft na opnieuw inloggen
      Gegeven "Embraced" op tester11 heeft 4180 van 4180 health
      Als ik uitlog en meteen weer inlog
      Dan is de health nog steeds 4180 van 4180

  Regel: Gems en sets geven hun bonus

    @TC-6.125 @auto @warrior
    Scenario: Gems in de juiste kleur geven ook de socketbonus
      Gegeven "Gladiator" op tester11 heeft 288 strength en draagt Gladiator's Plate Chestpiece
      Als ik twee keer Bold Living Ruby en een keer Smooth Dawnstone in de sockets van de Chestpiece plaats
      Dan is de strength 304 en stijgt de critical strike rating met 12
      En zijn de drie gems uit de tassen verdwenen

    @TC-6.126 @auto @warrior
    Scenario: Een meta gem wacht op genoeg blauwe gems
      Gegeven "Gladiator" op tester11 heeft Powerful Earthstorm Diamond en een Solid Star of Elune in de helm geplaatst
      Als ik ook twee keer Solid Star of Elune in de schouders plaats
      Dan stijgt de stamina bij de laatste gem met 30, namelijk 12 van de gem en 18 van de meta gem

    @TC-6.127 @auto @warrior
    Scenario: Vier delen van Gladiator's Battlegear verkorten Intercept
      Gegeven "Gladiator" op tester11 draagt de vijf delen van Gladiator's Battlegear
      Als ik Intercept op een Theramore Combat Dummy gebruik
      Dan duurt de cooldown 25 seconden
      En na het uittrekken van twee delen duurt hij 30 seconden

    @TC-6.128 @auto @warrior
    Scenario: De tooltip toont sockets en de set
      Gegeven "Gladiator" op tester11 is ingelogd
      Als ik de muis op Gladiator's Plate Helm houd
      Dan toont de tooltip een meta socket, een gele socket, de socketbonus en Gladiator's Battlegear (5/5)

  Regel: Bazen, kisten en aders geven hun eigen buit

    @TC-6.129 @handmatig @paladin
    Scenario: Een baas laat een van zijn eigen voorwerpen vallen
      Gegeven "Deadmines" op tester staat voor de ingang van The Deadmines
      Als ik Mr. Smite en Edwin VanCleef dood
      Dan ligt er bij elk van beiden precies een blauw of groen voorwerp uit zijn eigen lijst
      En heeft VanCleef ook An Unsent Letter

    @TC-6.130 @handmatig @warrior
    Scenario: Een ader geeft vaker dan een keer erts
      Gegeven "Prospector" op tester11 heeft Find Minerals aan in Dun Morogh
      Als ik een Copper Vein mijn en alles eruit haal
      Dan blijft de ader staan en kan ik hem nog een tot drie keer mijnen
      En verdwijnt hij daarna

    @TC-6.131 @handmatig @warrior
    Scenario: Wat in een ader achterblijft, ligt er nog
      Gegeven "Prospector" op tester11 heeft een Copper Vein geopend
      Als ik het venster sluit zonder iets te pakken en opnieuw mijn
      Dan ligt er precies hetzelfde in

    @TC-6.132 @auto @warrior
    Scenario: Een groen voorwerp met een achtervoegsel geeft zijn stats
      Gegeven "Prospector" op tester11 draagt Blood Knight Helm of the Champion
      Als ik de muis op de helm houd en hem daarna uittrek
      Dan toont de tooltip +24 Strength, +37 Stamina en +24 Defense Rating
      En daalt strength in het karaktervenster van 171 naar 147

    @TC-6.133 @auto @warrior
    Scenario: Health per vijf seconden, ook in gevecht
      Gegeven "Regrown" op tester15 draagt Blood Knight Greaves of Regeneration en heeft health verloren
      Als ik in gevecht blijf
      Dan komt er per vijf seconden ongeveer 18 health bij

  Regel: Een slot vraagt om een sleutel of om vaardigheid

    @TC-6.134 @handmatig @rogue
    Scenario: Een deur op slot openen met de sleutel en met Pick Lock
      Gegeven "Locksmith" op tester11 staat voor de Workshop Door van Gnomeregan
      Als ik op de deur klik met Workshop Key in de tas
      Dan loopt er een balk van vijf seconden en gaat de deur open
      Als de deur weer dicht is en ik Pick Lock op hem gebruik
      Dan gaat hij ook open

    @TC-6.135 @auto @rogue
    Scenario: Een kistje in de tas openbreken
      Gegeven "Locksmith" op tester11 heeft een Sturdy Junkbox en een Reinforced Steel Lockbox
      Als ik met rechts op de Sturdy Junkbox klik
      Dan meldt de client dat het voorwerp op slot zit
      Als ik Pick Lock op de Sturdy Junkbox gebruik
      Dan opent het buitvenster met zilver erin
      En verdwijnt het kistje als ik alles eruit haal
      En weigert de Reinforced Steel Lockbox, omdat die Lockpicking 225 vraagt

    @TC-6.136 @auto @rogue
    Scenario: Een schelp openen
      Gegeven "Locksmith" op tester11 heeft een Big-mouth Clam
      Als ik er met rechts op klik en alles eruit haal
      Dan zat er Zesty Clam Meat in
      En is de schelp weg

    @TC-6.137 @handmatig @warrior
    Scenario: Erts vraagt om genoeg mining
      Gegeven "Tinminer" op tester11 heeft mining 65 en staat bij een Tin Vein in Duskwood
      Als ik de Tin Vein mijn
      Dan loopt er een balk van ruim drie seconden en stijgt mining
      En mislukt een poging soms
      En weigert een Silver Vein of Iron Deposit, omdat die 75 en 125 vragen

    @TC-6.138 @handmatig @warrior
    Scenario: Weglopen breekt het mijnen af
      Gegeven "Tinminer" op tester11 mijnt een Tin Vein
      Als ik wegloop voordat de balk vol is
      Dan stopt de balk en opent er geen buitvenster

  Regel: Beroepen en zakkenrollen geven hun eigen buit

    @TC-6.139 @auto @rogue
    Scenario: Zakkenrollen zonder opgemerkt te worden
      Gegeven "Cutpurse" op tester11 staat in Stealth bij een Defias Night Blade
      Als ik Pick Pocket gebruik en alles pak
      Dan krijg ik koper en soms een voorwerp, en blijf ik in Stealth en buiten gevecht
      En stijgt de geldbuidel in de tas meteen met het bedrag uit de chat
      En meldt een tweede poging op dezelfde vijand dat de zakken al gerold zijn

    @TC-6.140 @auto
    Scenario: Een voorwerp disenchanten
      Gegeven "Artisan" op tester11 heeft Sharp Bowie Knife en enchanting 300
      Als ik Disenchant op het mes gebruik
      Dan opent het buitvenster met enchantmateriaal en is het mes daarna weg
      En weigert Disenchant op de Skinning Knife

    @TC-6.141 @auto
    Scenario: Erts prospecten
      Gegeven "Artisan" op tester11 heeft 12 Fel Iron Ore, 5 Adamantite Ore en jewelcrafting 300
      Als ik Prospecting op Fel Iron Ore gebruik
      Dan zitten er edelstenen of poeder in het buitvenster en gaan er vijf ertsen af
      En weigert de derde keer, omdat er nog maar twee ertsen zijn
      En weigert Adamantite Ore, omdat die jewelcrafting 325 vraagt

    @TC-6.142 @handmatig
    Scenario: Villen vraagt om genoeg skinning
      Gegeven "Artisan" op tester11 heeft skinning 155 en staat bij Young Stranglethorn Tigers
      Als ik een Young Stranglethorn Tiger dood, leeghaal en vil
      Dan loopt er een balk en krijg ik leer
      En weigert een Stranglethorn Tiger van level 32 of 33

    @TC-6.144 @handmatig
    Scenario: Vissen vanaf de kant
      Gegeven "Angler" op tester12 staat bij Southshore aan het water met een Big Iron Fishing Pole
      Als ik Fishing gebruik en op de dobber klik zodra die spettert
      Dan ligt de dobber op het water, loopt er een kanaalbalk en opent het visvenster met vis
      En verdwijnt de dobber als het venster sluit

    @TC-6.145 @handmatig
    Scenario: Te vroeg of te laat klikken
      Gegeven "Angler" op tester12 heeft een dobber in het water
      Als ik klik voordat de dobber spettert, en een volgende keer niet klik
      Dan meldt de client beide keren dat er geen vis aan de haak zit en verdwijnt de dobber

    @TC-6.146 @handmatig
    Scenario: Vissen in een school
      Gegeven "Angler" op tester12 kijkt naar de Sagefish School voor de kant
      Als ik daar een aantal keer vis
      Dan komt er Raw Sagefish uit en verdwijnt de school na enkele vangsten

    @TC-6.147 @auto
    Scenario: Hengel en aas verhogen de vaardigheid
      Gegeven "Angler" op tester12 heeft Fishing 100, een hengel met +20 en Shiny Bauble
      Als ik Shiny Bauble op de hengel gebruik en het venster Skills open
      Dan toont Fishing een bonus van 45
      En weigert Fishing zonder hengel in de hand

  Regel: Wie uitlogt, is van de kaart

    @TC-6.106 @auto @warrior @mage
    Scenario: Uitloggen na Intercept
      Gegeven "Interceptor" op tester7 heeft Intercept op een Theramore Combat Dummy gebruikt en is uitgelogd
      Als ik met "Blinker" inlog en langs de dummies loop
      Dan staat er geen nieuwe "ERROR o.t.w.world.World - tick" in logs/world.log

  Regel: Het venster van een gedood doelwit sluit

    @TC-6.77 @auto @companion
    Scenario: Een vijand doden met een companion erbij
      Gegeven ik vecht met een companion en heb de vijand als doelwit
      Als de vijand sterft
      Dan blijft zijn venster niet staan met de laatste health
      En kan ik een nieuw doelwit met Escape loslaten, ook in gevecht

  Regel: Een companion vecht mee en zijn dood beëindigt het gevecht niet

    @TC-6.149 @auto @companion
    Scenario: Een companion loopt naar een vijand achter een heuvel
      Gegeven ik ben ingelogd als "Rare" en Blackmoss the Fetid staat ongeveer 30 yard verderop, achter een heuvel
      En ik heb met ".companion Helper" een companion opgeroepen
      Als ik met Auto Shot het gevecht begin
      Dan loopt de companion binnen een paar seconden naar de vijand en slaat hij

    @TC-6.148 @auto @companion
    Scenario: De dood van een companion beëindigt het gevecht niet
      Gegeven ik vecht als "Bereaved" op tester12 met companion "Decoy" tegen een Starving Mountain Lion die de companion slaat
      Als de vijand de companion doodt terwijl ik hem al schade heb gedaan
      Dan valt de vijand mij aan
      En houdt hij de health die hij had

  Regel: Een vijand loopt over of om wat in de weg ligt

    @TC-6.150 @auto
    Scenario: Een vijand bereikt mij achter een boomwortel
      Gegeven ik ben ingelogd als "Rare" op tester2 zonder companion en sta op de beginplek
      Als ik een keer op Blackmoss the Fetid schiet en blijf staan
      Dan loopt hij zonder stil te vallen naar mij toe en slaat hij
      En geneest hij onderweg niet

    @TC-6.175 @handmatig
    Scenario: Een vijand die even niet bij mij kon, vecht door
      Gegeven ik ben ingelogd als "Targeter" en vecht met een Defias Dockworker in Elwynn Forest
      Als ik achter een kist, hek of gebouw ga staan tot hij stilvalt en binnen tien seconden weer naast hem ga staan
      Dan slaat hij door en geneest hij niet
      En staat er geen Evade in mijn gevechtstekst

    @TC-6.176 @handmatig
    Scenario: Een vijand die niet bij mij kan, valt mijn companion aan
      Gegeven ik ben ingelogd als "Rare" op tester2 met "Helper" als companion en vecht met Blackmoss the Fetid
      Als ik ergens sta waar hij niet kan komen terwijl Helper naast hem vecht
      Dan keert hij zich na ongeveer tien seconden naar Helper
      En geneest hij niet

  Regel: Talentpunten volgen het level en een trainer geeft ze terug

    @TC-6.151 @auto
    Scenario: Talentpunten blijven kloppen na opnieuw inloggen
      Gegeven ik ben ingelogd als "Respec" op tester12, een druid van level 70 met 61 vrije talentpunten
      Als ik enkele talenten leer, uitlog en weer inlog
      Dan zijn de talenten er nog
      En is het aantal vrije punten 61 min wat ik heb uitgegeven

    @TC-6.152 @auto
    Scenario: Mangle geeft de aanval voor beer en kat
      Gegeven ik heb met "Mangler" (level 57) 40 punten in Feral Combat uitgegeven
      Als ik Mangle leer
      Dan staan Mangle (Bear) en Mangle (Cat) in het spellbook

    @TC-6.153 @auto @zonder-klik
    Scenario: De trainer zet de talenten terug
      Gegeven "Respec" heeft talenten geleerd en staat bij Loganaar in Moonglade
      Als ik kies dat ik mijn talenten wil vergeten en de vraag om 1 gold bevestig
      Dan zijn alle 61 punten weer vrij en zijn de geleerde talenten weg uit het spellbook
      En ben ik 1 gold kwijt
      En vraagt de trainer de volgende keer 5 gold

  Regel: Een druïdevorm en een houding veranderen het personage

    @TC-6.170 @auto
    Scenario: Berenvorm
      Gegeven ik ben ingelogd als "Shifter" op tester12, een tauren druid van level 70
      Als ik Dire Bear Form gebruik en het karaktervenster open
      Dan zie ik een beer van de Horde en een ragebalk met 10 rage
      En stijgt het pantser van 2027 naar 9615 en de maximale health van 6042 naar 7260
      En is de aanvalssnelheid 2.50

    @TC-6.171 @auto
    Scenario: Kattenvorm
      Gegeven "Shifter" op tester12 staat bij een Theramore Combat Dummy
      Als ik Cat Form gebruik en de dummy aanval
      Dan zie ik een kat en een energiebalk die met 40 begint en vanzelf volloopt
      En is de aanvalssnelheid 1.00 en werkt Shred achter het doelwit
      En is Tiger's Fury weg zodra ik een andere vorm kies

    @TC-6.172 @auto
    Scenario: Reizen als dier en terug naar de eigen vorm
      Gegeven "Shifter" op tester12 loopt buiten
      Als ik Travel Form gebruik, een stuk ren en de vorm daarna opzeg
      Dan ren ik als cheetah 40 procent sneller
      En ben ik daarna weer een tauren met een manabalk en de gewone snelheid

    @TC-6.177 @auto
    Scenario: Volle mana na opnieuw inloggen
      Gegeven "Spellpower" op tester8 heeft een volle manabalk
      Als ik uitlog naar het karakterscherm en meteen weer inlog
      Dan is de manabalk nog steeds vol

    @TC-6.173 @auto
    Scenario: Opnieuw inloggen als kat
      Gegeven "Shifter" op tester12 is in Cat Form uitgelogd
      Als ik weer inlog
      Dan ben ik nog steeds een kat met een energiebalk en aanvalssnelheid 1.00

    @TC-6.174 @auto
    Scenario: Houdingen van de warrior
      Gegeven ik ben ingelogd als "Stances" op tester12 en heb met Bloodrage meer dan 10 rage opgebouwd
      Als ik van Battle Stance naar Defensive Stance en Berserker Stance wissel
      Dan houd ik hoogstens 10 rage over
      En is de schade in het karaktervenster in Defensive Stance 10 procent lager
      En is de kans op een kritieke slag in Berserker Stance 3 procent hoger

  Regel: Een veiling brengt het item bij de koper en het geld bij de verkoper

    @TC-6.178 @auto @zonder-klik
    Scenario: Kopen voor de buyoutprijs
      Gegeven "Haggler" op tester12 biedt bij Auctioneer Chilton 5 Shiny Baubles aan met een buyoutprijs van 1 gold
      Als "Bidder" op tester13 ze voor de buyoutprijs koopt
      Dan verdwijnen de baubles bij Haggler uit de tas zodra de veiling begint
      En is Bidder 1 gold kwijt en liggen de 5 baubles in de brievenbus van Bidder
      En krijgt Haggler meteen een bericht over de verkoop en na een uur het geld per post

    @TC-6.179 @handmatig
    Scenario: Een veiling overleeft een herstart
      Gegeven "Haggler" op tester12 heeft Moss Agate aangeboden
      Als de server opnieuw is gestart en "Bidder" op tester13 bij Auctioneer Chilton op "Moss" zoekt
      Dan staat de veiling er nog, met dezelfde prijs en minder resterende tijd

    @TC-6.180 @handmatig
    Scenario: Een veiling intrekken na een bod
      Gegeven "Bidder" op tester13 heeft geboden op een veiling van "Haggler" op tester12
      Als Haggler die veiling intrekt
      Dan krijgt Haggler het item per post terug en betaalt 5 procent van het bod
      En krijgt Bidder het hele bod per post terug

    @TC-6.181 @auto @zonder-klik
    Scenario: Zoeken in het veilinghuis
      Gegeven "Haggler" op tester12 heeft alle drie de items aangeboden
      Als "Bidder" op tester13 op Trade Goods filtert en daarna zonder filter op prijs sorteert
      Dan toont het eerste alleen Linen Cloth
      En draait een tweede klik op de kolom de volgorde om

    @TC-6.182 @handmatig
    Scenario: Een brief met tekst lezen
      Gegeven "Haggler" op tester12 stuurt "Bidder" een brief met een onderwerp en een regel tekst
      Als Bidder op tester13 de brief opent
      Dan staat de regel tekst in de brief

    @TC-6.183 @handmatig
    Scenario: Een pakket onder rembours
      Gegeven "Haggler" op tester12 stuurt "Bidder" een Moss Agate onder rembours voor 50 silver
      Als "Bidder" op tester13 het pakket een uur later uit de brievenbus haalt
      Dan vraagt de client om de betaling en is Bidder 50 silver kwijt
      En vindt Haggler 50 silver in de brievenbus

  Regel: Een buff eindigt wanneer de tooltip dat zegt

    @TC-6.184 @auto
    Scenario: Stealth van een hogere rang verbreken
      Gegeven "Skulker" op tester13 staat bij de Theramore Combat Dummy en gebruikt Stealth
      Als ik Sprint gebruik
      Dan blijf ik onzichtbaar
      Als ik daarna Sinister Strike gebruik op de dummy
      Dan ben ik direct weer zichtbaar en verdwijnt het icoon van Stealth
      En gebeurt hetzelfde als ik in Stealth een potion drink of een NPC aanspreek

    @TC-6.185 @auto
    Scenario: Eten, opstaan en te paard het water in
      Gegeven "Skulker" is gewond
      Als ik Smoked Talbuk Venison eet
      Dan ga ik zitten en loopt mijn health geleidelijk op
      Als ik opsta
      Dan stopt het eten en verdwijnt het icoon
      Als ik op Swift Palomino de zee bij Theramore in rijd tot ik zwem
      Dan stap ik van het paard

  Regel: Een rijdier is te zien en eindigt overal waar het hoort

    @TC-6.186 @auto
    Scenario: Op- en afstijgen
      Gegeven "Skulker" op tester13 staat bij Theramore en is niet in gevecht
      Als ik Swift Palomino gebruik
      Dan zit ik na drie seconden op een paard en rijd ik twee keer zo snel
      En kan ik te paard niet aanvallen
      Als ik "/dismount" typ
      Dan verdwijnen het paard en het icoon en loop ik weer op gewone snelheid
      En weigert Swift Palomino zodra ik in gevecht ben

  Regel: Een sluipende vijand is pas van dichtbij te zien

    @TC-6.187 @auto
    Scenario: Verscholen vijanden in Ashenvale
      Gegeven "Lookout" op tester13 staat in Ashenvale, ruim 30 yard van een Wildthorn Lurker
      Dan is er geen Wildthorn Lurker te selecteren
      Als ik rechtdoor loop
      Dan verschijnt hij pas vlak voor me, of op het moment dat hij aanvalt
      En slaat hij mij

    @TC-6.187b @handmatig
    Scenario: Een verscholen vijand die aanvalt is niet meer doorzichtig
      Gegeven een Wildthorn Lurker heeft "Lookout" op tester13 een klap gegeven
      Dan is hij niet meer doorzichtig

  Regel: Wat ver weg is komt terug zoals het dan is

    @TC-6.188 @handmatig
    Scenario: Weglopen van een lijk en terugkomen
      Gegeven "Lookout" op tester13 heeft een vijand gedood en de buit laten liggen
      Als ik ruim 100 yard wegloop en binnen een minuut terugkom
      Dan ligt het lijk er nog en kan ik de buit pakken
      En lopen de vijanden die ik onderweg achterliet gewoon rond, zonder te verspringen

  Regel: Een schild houdt tegen waarvoor het is

    @TC-6.189 @auto
    Scenario: Divine Shield tegen een Defias Rogue Wizard
      Gegeven "Aegis" op tester13 vecht met een Defias Rogue Wizard
      Als ik Divine Shield gebruik
      Dan toont elke klap en elke Frostbolt "Immune" en verlies ik geen health
      En kan ik mezelf met Holy Light genezen
      En doet hij weer schade zodra het schild weg is

    @TC-6.190 @auto
    Scenario: Geen tweede schild tijdens Forbearance
      Gegeven "Aegis" heeft net Divine Shield gebruikt
      Dan staat de debuff Forbearance een minuut lang op mij
      En is Blessing of Protection op mezelf grijs of wordt die geweigerd
      Als Forbearance voorbij is
      Dan lukt Blessing of Protection wel, en houdt die klappen tegen maar Frostbolts niet

  Regel: De wereld zelf kan pijn doen

    @TC-6.191 @auto
    Scenario: Van een klif springen
      Gegeven "Cinder" op tester14 staat in de Burning Steppes op een richel van ruim 40 yard hoog
      Als ik recht vooruit van de richel spring en op de rots eronder land
      Dan verlies ik ruim de helft van mijn health en staat de val in het gevechtslog
      Als ik terug ben op de richel, Slow Fall gebruik en weer spring
      Dan zweef ik omlaag en verlies ik niets

    @TC-6.192 @auto
    Scenario: In de lava
      Gegeven "Cinder" staat onder aan de klif naast het lavameer en gebruikt Fire Ward
      Als ik de lava in loop
      Dan houdt Fire Ward de eerste schade tegen
      En verlies ik daarna elke twee seconden ongeveer 600 health tot ik eruit ben

    @TC-6.193 @auto
    Scenario: Adem onder water
      Gegeven "Skulker" op tester13 zwemt in de zee bij Theramore
      Als ik onder water duik en daar blijf
      Dan verschijnt een adembalk die in een minuut leegloopt
      En verlies ik daarna elke twee seconden ongeveer een vijfde van mijn health
      Als ik bovenkom
      Dan loopt de balk in enkele seconden vol en verdwijnt hij

    @TC-6.194 @handmatig
    Scenario: Te ver de zee op
      Gegeven "Skulker" zwemt van Theramore recht de open zee op
      Als ik in het diepe water kom
      Dan verschijnt de vermoeidheidsbalk, en die loopt terug vol zodra ik naar de kust terugkeer
  Regel: In een dungeon eindigt een gevecht niet door afstand

    @TC-6.199 @handmatig @companion
    Scenario: Arugal vecht door na de dood van de companion
      Gegeven "Shadowport" heeft companion "Packmate" opgeroepen en wij vechten met Arugal
      Als Arugal ver weg teleporteert, de companion hem volgt en daar sterft
      En ik een halve minuut blijf staan waar ik sta
      Dan werpt Arugal zijn Void Bolts op mij
      En krijgt hij zijn health niet terug

    @TC-6.200 @auto
    Scenario: Een bange speler rent rond en krijgt daarna de besturing terug
      Gegeven "Trembler" valt de Scorpid Terror aan die westelijk op de vlakte loopt
      Als het dier na zes tot negen seconden Terrify gebruikt
      Dan rent mijn personage vier seconden rond zonder op mijn toetsen te reageren
      En slaat het in die tijd niet
      En kan ik daarna meteen weer lopen en vechten

    @TC-6.201 @auto
    Scenario: Spell Reflection kaatst een Fireball terug
      Gegeven "Mirror" staat met een schild voor twee Bonechewer Evokers en heeft genoeg rage
      Als ik Spell Reflection gebruik terwijl een van hen Fireball voorbereidt
      Dan zie ik "Reflect" en verlies ik geen health
      En verliest de Evoker zelf health door de Fireball
      En is Spell Reflection daarna verdwenen en raakt de volgende Fireball mij weer

  Regel: Weerstand houdt magie geheel of deels tegen

    @TC-6.195 @auto
    Scenario: Fireball op een vijand met vuurweerstand
      Gegeven "Kindler" op tester14 staat in Hellfire Peninsula tussen de Heckling Fel Sprites
      Als ik enkele keren Fireball op een Fel Sprite gebruik
      Dan staat bij de meeste treffers in het gevechtslog een deel als "resisted"
      En doet Frostbolt altijd de volle schade

    @TC-6.196 @auto
    Scenario: Spells op een veel hogere vijand
      Gegeven "Stoker" (level 30) op tester14 staat in Stranglethorn Vale bij een Lesser Water Elemental van level 36 of 37
      Als ik enkele keren Fireball of Scorch op de elemental gebruik
      Dan verschijnt bij ongeveer de helft van de casts "Resist" boven het doelwit
      En valt de elemental ook na een weerstane spell aan

    @TC-6.197 @auto
    Scenario: Een vijand die met vorst slaat
      Gegeven "Stoker" gebruikt Frost Ward
      Als ik mij door de Lesser Water Elemental laat slaan
      Dan neemt Frost Ward de eerste klappen op
      En staan de klappen daarna als Frost in het gevechtslog

    @TC-6.198 @auto
    Scenario: Agility uit een buff geeft armor
      Gegeven "Shifter" heeft geen vorm en geen buffs, en ik lees de armor op het karakterscherm
      Als ik de hoogste rang van Mark of the Wild op mijzelf gebruik
      Dan stijgt de armor met 368: 340 van de spell en 28 van 14 Agility
      En is de armor weer als eerst zodra ik de buff wegklik

    @TC-6.202 @auto
    Scenario: Leader of the Pack blijft zichtbaar in elke vorm
      Gegeven "Shifter" op tester12 is in Dire Bear Form en heeft het icoon van Leader of the Pack
      Als ik naar Cat Form wissel en daarna terug naar Dire Bear Form
      Dan staat het icoon van Leader of the Pack in beide vormen in de buffbalk
      En is het weg zodra ik de vorm opzeg

  Regel: De geldbuidel volgt het geld van het personage

    @TC-6.203 @handmatig
    Scenario: Geld van een lijk en een quest
      Gegeven ik zie in de geopende rugzak hoeveel geld ik heb
      Als ik een verslagen vijand met geld plunder en een quest met een geldbeloning inlever
      Dan stijgt het bedrag in de rugzak beide keren meteen, zonder opnieuw in te loggen

    @TC-6.204 @auto
    Scenario: De imp volgt, vecht mee en tovert zelf
      Gegeven ik sta met "Demonist" op tester15 in Stranglethorn Vale
      Als ik Imp cast
      Dan staat de imp naast mij, op level 36 en met een eigen actiebalk met Firebolt
      Als ik een stuk loop
      Dan loopt de imp achter mij aan
      Als ik de tijger voor mij selecteer en op Attack van de petbalk klik
      Dan tovert de imp van een afstand Firebolt met een castbalk
      En valt de tijger de imp aan en niet mij

    @TC-6.205 @auto
    Scenario: De voidwalker loopt naar zijn vijand en komt terug
      Gegeven ik heb met "Demonist" de imp opgeroepen
      Als ik Voidwalker cast
      Dan verdwijnt de imp en staat de voidwalker naast mij
      Als ik hem op een tijger afstuur
      Dan loopt hij er eerst naartoe en slaat hij pas van dichtbij
      Als de tijger dood is of ik op Follow klik
      Dan komt de voidwalker naar mij terug

    @TC-6.206 @auto
    Scenario: Een getemd dier vecht mee
      Gegeven ik sta met "Tamer" op tester15 in Stranglethorn Vale
      Als ik Tame Beast op de tijger cast en het kanaal volmaak
      Dan is de tijger mijn pet, met de volle health van zijn level
      En volgt hij mij en valt hij aan wat ik aanval

    @TC-6.207 @handmatig
    Scenario: Een dood dier komt pas terug na Revive Pet
      Gegeven de getemde tijger van "Tamer" is in een gevecht gestorven
      Als ik Call Pet cast
      Dan meldt het spel dat mijn pet dood is
      Als ik Revive Pet cast
      Dan staat de tijger naast mij met een klein deel van zijn health

    @TC-6.211 @auto
    Scenario: Shield Block houdt op na een geblokkeerde klap
      Gegeven ik speel Revenge en sta in Defensive Stance tegenover een vijand
      Als ik Shield Block gebruik terwijl hij slaat
      Dan zie ik een klap die ik blok
      En is het icoon van Shield Block daarna meteen weg, ook binnen vijf seconden

    @TC-6.208 @auto
    Scenario: De pet is terug na opnieuw inloggen
      Gegeven de voidwalker van "Demonist" staat naast mij
      Als ik uitlog en weer inlog
      Dan staat de voidwalker weer naast mij met zijn actiebalk
      Als ik hem met Dismiss wegstuur en opnieuw uitlog en inlog
      Dan is er geen pet

    @TC-6.209 @handmatig
    Scenario: Een tab van de guildbank kost wat het venster zegt
      Gegeven ik ben leider van een guild zonder banktab en heb minstens 100 gold
      Als ik bij een guildkluis de eerste tab koop
      Dan gaat er precies 100 gold van mijn geld af
      En staat de tab meteen in het venster

    @TC-6.210 @handmatig
    Scenario: Een getemd dier krijgt XP en gebruikt zijn eigen spell
      Gegeven "Tamer" op tester15 heeft een getemde tijger van een lager level
      Als de tijger een vijand aanvalt
      Dan gebruikt hij zelf een spell van de petbalk en daalt zijn focus
      Als de vijand sterft
      Dan stijgt de XP-balk in het petvenster

    @TC-6.212 @auto
    Scenario: Uitrusten controleert wat ik mag dragen
      Gegeven ik speel "Outfitter" op tester15 met een zwaard en een schild
      Als ik met rechts op Jouster's Chestplate klik
      Dan lees ik dat ik level 40 nodig heb en blijft de plaat in mijn tas
      Als ik met rechts op Torchlight Wand klik
      Dan lees ik dat ik die niet kan gebruiken
      Als ik met rechts op Bastard Sword klik
      Dan houd ik het met twee handen vast en ligt het schild in mijn tas
      Als ik daarna Enamelled Broadsword en Shortsword uitrust
      Dan heb ik in elke hand een zwaard

    @TC-6.213 @auto
    Scenario: In gevecht wissel ik wel van wapen maar niet van kleren
      Gegeven "Outfitter" vecht met de tijger verderop
      Als ik mijn broek uittrek
      Dan lees ik dat dit in gevecht niet kan en houd ik de broek aan
      Als ik met rechts op Bastard Sword klik
      Dan heb ik het zwaard meteen in handen

    @TC-6.214 @auto
    Scenario: Het icoon van een schild telt de ladingen af
      Gegeven "Stormshield" op tester10 gebruikt Lightning Shield en een vijand slaat hem
      Dan staat er 3 op het icoon van Lightning Shield
      En telt het getal na elke klap die een bliksem kost één af
      Als ik uitlog en weer inlog voordat het schild op is
      Dan staat hetzelfde getal weer op het icoon

    @TC-6.215 @auto
    Scenario: Earth Shield geneest mij als ik geslagen word
      Gegeven "Stormshield" op tester10 gebruikt Earth Shield op zichzelf
      Als een vijand mij slaat
      Dan geneest Earth Shield mij, hoogstens eens per drie seconden
      En telt het icoon af van 6

    @TC-6.216 @auto
    Scenario: Een tweede schaap bevrijdt het eerste
      Gegeven "Sheepish" op tester4 verandert een vijand in een schaap
      Als ik Polymorph op een andere vijand gebruik
      Dan wordt de eerste weer zichzelf en valt hij mij aan
      En is de tweede een schaap

    @TC-6.217 @auto
    Scenario: De voidwalker wordt sterker met de gear van de warlock
      Gegeven "Demonist" op tester15 heeft de voidwalker opgeroepen en ik lees zijn maximale health
      Als ik de broek, de hoed, de mantel en het gewaad uit mijn tas aantrek
      Dan stijgt de maximale health van de voidwalker met de health van 0,3 maal mijn extra stamina, zonder hem opnieuw op te roepen
      En daalt die weer als ik de stukken uittrek

    @TC-6.218 @auto
    Scenario: De imp leert uit een grimoire
      Gegeven "Demonist" op tester15 heeft de imp opgeroepen
      Als ik in mijn tas op Grimoire of Firebolt (Rank 4) klik
      Dan is het boek weg en heeft de petbalk Firebolt rang 4 op de plaats van rang 1
      Als ik op Grimoire of Firebolt (Rank 5) klik
      Dan zie ik "You can't use that item.", omdat ik nog geen level 38 ben, en blijft het boek in de tas
      Als ik de voidwalker oproep en daarna de imp weer
      Dan kent de imp Firebolt rang 4 nog

    @TC-6.304 @auto
    Scenario: De imp kent zijn spells nog na opnieuw inloggen
      Gegeven de imp van "Demonist" heeft Firebolt rang 4 uit een boek geleerd
      Als ik uitlog, inlog en de imp weer oproep
      Dan kent de imp Firebolt rang 4 nog

    @TC-6.219 @auto
    Scenario: Blood Pact en Fire Shield van de imp
      Gegeven de imp van "Demonist" heeft Blood Pact en Fire Shield uit de boeken in de tas geleerd
      Als ik enkele seconden wacht
      Dan heb ik beide buffs en is mijn maximale health met ongeveer 160 gestegen
      Als ik de voidwalker oproep
      Dan is Blood Pact weg

    @TC-6.220 @auto
    Scenario: Een aura en een zegening per paladin
      Gegeven "Zealous" heeft geen buffs behalve die van zijn gear
      Als ik Devotion Aura en daarna Retribution Aura gebruik
      Dan staat alleen Retribution Aura bij mijn buffs en is mijn armor weer lager
      Als ik mijzelf Blessing of Might en daarna Blessing of Wisdom geef
      Dan staat alleen Blessing of Wisdom bij mijn buffs

    @TC-6.225 @auto
    Scenario: Cleanse haalt de vertraging weg en laat de zegening staan
      Gegeven "Chilled" op tester5 geeft zichzelf Blessing of Might
      En een Defias Rogue Wizard heeft Chilled met Frostbolt vertraagd
      Als ik Cleanse op mijzelf gebruik
      Dan verdwijnt het icoon van Frostbolt en loop ik weer op volle snelheid
      En staat Blessing of Might nog bij mijn buffs

    @TC-6.221 @auto
    Scenario: Vier totems, een per element
      Gegeven "Totemic" op tester15 staat bij de tijger in Stranglethorn Vale
      Als ik Stoneskin Totem, Searing Totem, Healing Stream Totem en Windfury Totem neerzet
      Dan staan er vier totems naast mij, elk met een icoon en een aflopende klok onder mijn portret
      Als ik Earthbind Totem neerzet
      Dan verdwijnt Stoneskin Totem en blijven de andere drie staan

    @TC-6.222 @auto
    Scenario: De aura van een totem hoort bij de plaats
      Gegeven "Totemic" heeft Stoneskin Totem neergezet en ziet het icoon bij zijn buffs
      Als ik veertig yard wegloop
      Dan verdwijnt het icoon
      Als ik terugloop en de totem met rechts wegklik bij mijn portret
      Dan verdwijnen de totem en het icoon

    @TC-6.223 @auto
    Scenario: Vuurtotems doen schade
      Gegeven "Emberhorn" vecht met een Hulking Mountain Lion
      Als ik Searing Totem neerzet
      Dan schiet de totem om de paar seconden op de leeuw en zie ik de schade
      Als ik Magma Totem neerzet
      Dan krijgt elke vijand vlak bij de totem om de twee seconden schade
      En krijg ik de ervaring als de leeuw door een totem sterft

    @TC-6.224 @auto
    Scenario: Wind en vuur op het wapen
      Gegeven "Chainbolt" op tester7 vecht met zijn hamer tegen de Combat Dummy
      Als ik Windfury Totem neerzet en een minuut doorsla
      Dan slaat hij af en toe direct nog een keer
      Als ik Flametongue Totem neerzet en Windfury Totem wegklik
      Dan doet na tien seconden elke klap ook vuurschade

    @TC-6.226 @auto
    Scenario: De shaman betovert zijn hamer
      Gegeven "Totemic" op tester15 vecht met een tijger
      Als ik Windfury Weapon op mijn hamer gebruik en een minuut doorsla
      Dan zie ik af en toe twee keer Windfury Attack direct na een klap
      Als ik Flametongue Weapon op mijn hamer gebruik
      Dan doet elke klap ook vuurschade
      Als ik Rockbiter Weapon gebruik
      Dan stijgt de schade op mijn karaktervenster

    @TC-6.227 @auto
    Scenario: Kritieke vuurspells branden na en geven mana terug
      Gegeven "Igniter" op tester15 staat bij een oefenpop
      Als ik Combustion gebruik en daarna steeds Fire Blast
      Dan stijgt het getal op de buff Combustion met elke treffer
      En krijgt de oefenpop na een kritieke treffer de debuff Ignite, die twee keer schade doet
      En krijg ik na die treffer mana terug
      En is Combustion na drie kritieke treffers voorbij en begint dan pas de cooldown

    @TC-6.228 @auto
    Scenario: Schaduwschade geneest de priest en geeft mana
      Gegeven "Embracer" op tester15 staat bij een tijger
      Als ik Vampiric Embrace, Vampiric Touch en Shadow Word: Pain op de tijger zet
      Dan krijg ik bij elke tik van de schade health en mana

    @TC-6.229 @handmatig
    Scenario: Sweeping Strikes raakt een tweede vijand
      Gegeven "Outfitter" op tester15 vecht met twee tijgers tegelijk, dicht bij elkaar
      Als ik Sweeping Strikes gebruik en doorsla
      Dan krijgt de tweede tijger bij elke klap dezelfde schade
      En is de buff na tien klappen op

    @TC-6.230 @auto
    Scenario: Judgement of Light en Wisdom geven iets terug
      Gegeven "Commander" op tester10 slaat op een oefenpop
      Als ik Seal of Wisdom aanzet en Judgement gebruik
      Dan staat Judgement of Wisdom met resterende tijd bij de debuffs van de pop
      En krijg ik bij ongeveer de helft van mijn klappen mana
      En verloopt de debuff niet zolang ik blijf slaan
      Als ik Seal of Light aanzet en Judgement gebruik
      Dan maakt Judgement of Wisdom plaats voor Judgement of Light
      En meldt het gevechtslog genezing bij mijn klappen

    @TC-6.231 @auto
    Scenario: Seal of Blood en Seal of Vengeance
      Gegeven "Commander" op tester10 slaat op een oefenpop
      Als ik Seal of Blood aanzet
      Dan geeft elke klap extra heilige schade en verlies ik een tiende daarvan aan health
      Als ik Seal of Vengeance aanzet en blijf slaan
      Dan is Seal of Blood weg
      En loopt Holy Vengeance op de pop op tot vijf
      En doet Judgement dan veel meer schade dan bij een stapel van een

    @TC-6.232 @auto
    Scenario: Seed of Corruption ontploft tussen een groep vijanden
      Gegeven "Seeder" op tester15 staat bij vijf Scarlet Paladins in Hearthglen
      Als ik Seed of Corruption op de middelste paladin gebruik en daarna Shadow Bolt op dezelfde
      Dan verdwijnt de debuff zodra hij ruim duizend health kwijt is
      En krijgen hij en iedere paladin binnen vijftien yard tegelijk ongeveer 1200 schaduwschade
      Als ik een paladin met Seed of Corruption laat sterven voor de debuff is ontploft
      Dan ontploft de debuff op dat moment

    @TC-6.233 @auto @companion
    Scenario: Unleashed Rage werkt voor de hele groep
      Gegeven "Rager" op tester28 heeft "Captain" als companion bij zich en slaat op een oefenpop
      Als ik een kritieke klap uitdeel
      Dan staat Unleashed Rage bij mijn buffs, tot tien seconden na de laatste kritieke klap
      En staat dezelfde buff bij de companion

    @TC-6.234 @auto
    Scenario: Improved Scorch stapelt Fire Vulnerability
      Gegeven "Igniter" op tester15 staat voor een oefenpop
      Als ik vijf keer Scorch gebruik
      Dan loopt Fire Vulnerability bij de debuffs van de pop op tot vijf
      En doet Fire Blast daarna ongeveer vijftien procent meer schade dan voor de eerste Scorch

    @TC-6.235 @auto
    Scenario: Hunter's Mark maakt schoten sterker
      Gegeven "Marksman" op tester9 schiet met Auto Shot op een oefenpop en onthoudt de schade
      Als ik Hunter's Mark op de pop zet en twintig keer schiet
      Dan staat Hunter's Mark bij de debuffs van de pop en blijft het staan
      En ligt de gemiddelde schade van een schot hoger dan zonder Hunter's Mark

    @TC-6.236 @auto
    Scenario: Reflective Shield geeft schade terug
      Gegeven "Embracer" op tester15 heeft Power Word: Shield op zichzelf en een tijger valt aan
      Als de tijger op het schild slaat
      Dan meldt het gevechtslog bij elke klap schade van Reflective Shield aan de tijger
      En is die schade de helft van wat het schild opving

    @TC-6.237 @handmatig
    Scenario: Spells voor de pet bereiken de pet
      Gegeven "Tamer" op tester15 heeft een getemde tijger die gewond is
      Als ik Mend Pet gebruik terwijl een vijand geselecteerd is
      Dan stijgt de health van de tijger elke tik en die van mij niet
      Als ik Bestial Wrath gebruik
      Dan wordt de tijger rood en groter en staat The Beast Within bij mijn buffs
      En verdwijnen beide tegelijk na achttien seconden
      Als ik Intimidation gebruik en de tijger laat aanvallen
      Dan is de vijand na de eerstvolgende gewone klap van de tijger drie seconden verdoofd

    @TC-6.238 @auto
    Scenario: Soul Link en de talenten van een demon
      Gegeven "Linker" op tester26 heeft een voidwalker opgeroepen
      Als ik Soul Link gebruik en een tijger mij slaat
      Dan staat Soul Link bij mijn buffs
      En verliest de voidwalker een vijfde van de schade
      Als ik daarna een imp oproep
      Dan is Soul Link weg en Master Demonologist niet

    @TC-6.238b @handmatig
    Scenario: Master Demonologist en Demonic Knowledge verschillen per demon
      Gegeven "Demonist" op tester15 heeft een voidwalker opgeroepen
      Dan staan Master Demonologist en Demonic Knowledge bij mijn buffs en bij die van de voidwalker
      Als ik daarna een imp oproep
      Dan heeft Master Demonologist een ander effect

    @TC-6.239 @auto
    Scenario: Shadowform maakt schaduwspells sterker
      Gegeven "Embracer" op tester15 onthoudt de schade van Mind Blast op een tijger
      Als ik Shadowform aanzet en weer Mind Blast gebruik
      Dan ligt de schade ongeveer vijftien procent hoger

    @TC-6.240 @auto
    Scenario: Master of Subtlety houdt aan na stealth
      Gegeven "Skulker" op tester13 staat bij een oefenpop
      Als ik Stealth gebruik
      Dan stijgt de schade in mijn personagevenster met tien procent
      Als ik stealth verlaat
      Dan daalt die na zes seconden weer

    @TC-6.241 @auto
    Scenario: Een spell doet wat de tooltip belooft
      Gegeven "Sheepish" op tester4 leest de schade van Fireball rang 1 in de tooltip
      Als ik tien keer Fireball op een beer gebruik zonder kritieke treffer
      Dan ligt elke treffer die niet deels weerstaan is binnen de grenzen van de tooltip

    @TC-6.242 @auto
    Scenario: Een vijand van een laag level tovert zwakker
      Gegeven "Keepaway" op tester4 valt een Defias Rogue Wizard van level 9 of 10 aan met Smite
      Als de wizard Frostbolt op mij gebruikt
      Dan doet een gewone treffer ongeveer 17 tot 26 schade en niet 48 tot 64

    @TC-6.243 @auto
    Scenario: Cyclone houdt een vijand steeds korter vast
      Gegeven "Shifter" op tester12 staat zonder vorm voor de Theramore Combat Dummy
      Als ik drie keer Cyclone gebruik, telkens zodra de vorige voorbij is
      Dan duurt de debuff eerst 6, dan 3 en dan 1,5 seconden
      En meldt de client bij de vierde keer dat het doelwit immuun is
      Als ik twintig seconden wacht en opnieuw Cyclone gebruik
      Dan duurt de debuff weer 6 seconden

    @TC-6.244 @auto
    Scenario: Lifebloom stapelt en geneest aan het einde
      Gegeven "Shifter" op tester12 heeft geen vorm aangenomen
      Als ik drie keer achter elkaar Lifebloom op mezelf gebruik
      Dan staat er een 3 op het icoon en geneest elke seconde drie keer zoveel als bij een
      En volgt bij het aflopen een grote genezing van minstens 600
      Als ik daarna Lifebloom gebruik en het icoon wegklik
      Dan volgt er geen grote genezing

    @TC-6.245 @auto
    Scenario: Curse of Agony wordt steeds sterker
      Gegeven "Demonist" op tester15 staat bij een tijger in Stranglethorn Vale
      Als ik Curse of Agony op de tijger gebruik en 24 seconden wacht
      Dan zijn er twaalf tikken schade
      En doen de eerste vier ongeveer de helft en de laatste vier anderhalf keer zoveel als de middelste vier

    @TC-6.246 @auto
    Scenario: Health Funnel kost elke seconde health
      Gegeven "Demonist" op tester15 heeft een voidwalker die gewond is
      Als ik Health Funnel gebruik
      Dan stijgt de health van de voidwalker elke seconde
      En daalt mijn health elke seconde tot het kanaliseren stopt

    @TC-6.247 @handmatig
    Scenario: Talenten van een hunter maken de pet sterker
      Gegeven "Tamer" op tester15 heeft de tijger in Stranglethorn Vale getemd
      Als ik de pet op een andere tijger afstuur
      Dan slaat de pet geregeld kritiek
      En krijgt de pet dan 8 seconden de buff Frenzy en slaat hij sneller
      En krijg ik zelf 10 seconden de buff Ferocious Inspiration

    @TC-6.248 @auto
    Scenario: Conjure Water en Conjure Food maken voorwerpen
      Gegeven "Igniter" op tester15 heeft ruimte in de rugzak
      Als ik Conjure Water en daarna Conjure Food gebruik
      Dan komen er water en eten in de rugzak
      En meldt de chat welke voorwerpen ik heb gemaakt

    @TC-6.249 @auto
    Scenario: Een vijand die sterft aan Drain Soul geeft XP, een Soul Shard en mana
      Gegeven "Drainer" op tester24 vecht zonder demon met een Hulking Mountain Lion die bijna dood is
      Als ik Drain Soul gebruik en de leeuw sterft tijdens het kanaliseren
      Dan krijg ik XP en is de leeuw te plunderen
      En komt er een Soul Shard in de rugzak
      En krijg ik 15 procent van mijn maximale mana

    @TC-6.250 @auto
    Scenario: Mana Feed geeft de demon mana
      Gegeven "Demonist" op tester15 heeft een imp die met Firebolt mana heeft verbruikt
      Als ik Life Tap gebruik
      Dan krijgen de imp en ik evenveel mana

    @TC-6.251 @auto
    Scenario: Spirit of Redemption na een dodelijke klap
      Gegeven "Lastbreath" op tester33 vecht met een Hulking Mountain Lion zonder zichzelf te genezen
      Als de leeuw de dodelijke klap geeft
      Dan staat Spirit of Redemption bij mijn buffs, heb ik volle health en mana en kan ik niet lopen
      En laat de leeuw mij met rust
      En kost Prayer of Healing geen mana
      En ben ik na 15 seconden dood en kan ik mijn geest vrijlaten

    @TC-6.252 @handmatig
    Scenario: Improved Weapon Totems versterkt Windfury Totem
      Gegeven "Totemic" op tester15 vecht naast een Windfury Totem met een tijger
      Als Windfury Totem een extra klap geeft
      Dan toont het karaktervenster kort 158 attack power meer in plaats van 122

    @TC-6.253 @auto
    Scenario: Rampage groeit met kritieke klappen
      Gegeven "Outfitter" op tester15 heeft net een kritieke klap gegeven
      Als ik Rampage gebruik en doorvecht
      Dan verschijnt de buff Rampage
      En stijgt het getal op de buff bij elke volgende kritieke klap, tot hoogstens 5

    @TC-6.254 @auto
    Scenario: Met een Soulstone sta ik zelf weer op
      Gegeven "Stonekeeper" op tester19 maakt een Soulstone en gebruikt die op zichzelf
      Als een Magma Elemental in Searing Gorge mij doodt
      Dan toont het venster na de dood een knop voor de Soulstone
      En sta ik na een klik op dezelfde plek op met 400 health en 700 mana

    @TC-6.255 @auto
    Scenario: Reincarnation kost een Ankh
      Gegeven "Ankhbearer" op tester19 heeft een Ankh in de rugzak
      Als een Magma Elemental mij doodt en ik op Reincarnation klik
      Dan sta ik op dezelfde plek op met ongeveer 20 procent health
      En is de Ankh weg

    @TC-6.256 @auto
    Scenario: Shadowfiend geeft mana terug
      Gegeven "Innerfocus" op tester10 mist mana en heeft de oefenpop als doelwit
      Als ik Shadowfiend gebruik
      Dan valt een schaduwwezen de pop aan
      En stijgt mijn mana bij elke klap
      En verdwijnt het wezen na 15 seconden

    @TC-6.257 @handmatig
    Scenario: Force of Nature roept drie treants
      Gegeven "Shifter" op tester12 heeft de oefenpop als doelwit
      Als ik Force of Nature gebruik
      Dan verschijnen er drie treants die de pop aanvallen
      En zijn ze na 30 seconden weg

    @TC-6.258 @auto
    Scenario: De Water Elemental vecht mee
      Gegeven "Pyromancer" op tester10 is zonder companion bij de oefenpop
      Als ik Summon Water Elemental gebruik en de pop aanval
      Dan krijgt de Water Elemental een eigen balk
      En schiet hij Waterbolts op de pop
      En is hij na 45 seconden weg

    @TC-6.259 @auto
    Scenario: Fire en Earth Elemental Totem
      Gegeven "Chainbolt" op tester7 staat bij de oefenpop en vecht ermee
      Als ik Fire Elemental Totem en Earth Elemental Totem neerzet
      Dan komen er een vuurelementaal en een aarde-elementaal bij die meevechten

    @TC-6.260 @handmatig
    Scenario: Inferno roept een Infernal
      Gegeven "Seeder" op tester15 staat zonder companion bij de paladins
      Als ik Inferno op de grond bij de paladins gebruik
      Dan verschijnt daar een Infernal die ik als pet kan sturen
      En is de Infernal Stone weg

    @TC-6.261 @auto
    Scenario: Een klein huisdier volgt en gaat weer weg
      Gegeven "Igniter" op tester15 heeft de Cat Carrier (Bombay) in de rugzak
      Als ik de Cat Carrier gebruik en ga lopen
      Dan loopt de kat achter mij aan
      En verdwijnt de kat als ik de Cat Carrier nog een keer gebruik

    @TC-6.262 @auto
    Scenario: Vallen van de hunter gaan af
      Gegeven "Tamer" op tester15 vecht met een Young Stranglethorn Tiger
      Als ik Freezing Trap neerleg waar de tijger staat
      Dan zit de tijger vast in ijs en slaat hij niet
      Als ik een halve minuut later Immolation Trap neerleg
      Dan verbrandt de tijger, meer dan een keer

    @TC-6.262b @handmatig
    Scenario: Een nieuwe val vervangt de oude
      Gegeven "Tamer" op tester15 heeft een val neergelegd die nog niet is afgegaan
      Als ik een andere val neerleg
      Dan verdwijnt de oude val
      En vertraagt Frost Trap de tijger en raakt Explosive Trap hem

    @TC-6.263 @handmatig
    Scenario: Spirit Bond geneest hunter en pet
      Gegeven "Tamer" op tester15 heeft een getemde tijger en beide missen health
      Als ik 10 seconden wacht
      Dan krijgen de hunter en de pet allebei 2 procent health erbij

    @TC-6.264 @auto
    Scenario: Aspect of the Viper en Snake Trap
      Gegeven "Longshot" op tester9 heeft met Arcane Shot mana verbruikt
      Als ik Aspect of the Viper aanzet
      Dan komt er elke 5 seconden mana bij, meer naarmate ik minder heb
      En kruipen er slangen uit een Snake Trap zodra een vijand erop stapt

    @TC-6.265 @auto
    Scenario: Touch of Weakness en Shadowguard
      Gegeven "Embracer" op tester15 heeft Touch of Weakness en Shadowguard op zichzelf
      Als een tijger mij slaat
      Dan krijgt de tijger schaduwschade en de debuff Touch of Weakness
      En is de buff Touch of Weakness daarna weg
      En telt Shadowguard af van 3 ladingen, hoogstens een per 3 seconden

    @TC-6.266 @auto
    Scenario: Een kampvuur brandt
      Gegeven "Wardbreaker" op tester15 staat 10 yards van een kampvuur
      Als ik in het vuur ga staan
      Dan krijg ik elke 3 seconden een beetje vuurschade
      En stopt de schade zodra ik uit het vuur loop

    @TC-6.267 @handmatig
    Scenario: De Healing Ward van een Witch Doctor geneest zijn vrienden
      Gegeven "Wardbreaker" op tester15 vecht met een Bloodscalp Witch Doctor in het trollendorp
      Als de Witch Doctor een Healing Ward neerzet
      Dan staat er een totem met weinig health naast hem
      En krijgen de trollen eromheen elke 3 seconden health terug
      En verdwijnt de totem als ik hem kapot sla of als de Witch Doctor sterft

    @TC-6.268 @handmatig
    Scenario: Stoneclaw Totem verdooft wie erop slaat
      Gegeven "Wardbreaker" op tester15 vecht met een Bloodscalp Berserker
      Als ik Stoneclaw Totem neerzet
      Dan valt de trol de totem aan
      En is de trol af en toe 3 seconden verdoofd na een klap op de totem

    @TC-6.269 @handmatig
    Scenario: Entrapment houdt vast wie in de val loopt
      Gegeven "Tamer" op tester15 heeft het talent Entrapment
      Als ik telkens een nieuwe Immolation Trap leg voor een tijger
      Dan staat de tijger ongeveer een op de vier keer vast met de debuff Entrapment

    @TC-6.270 @handmatig
    Scenario: Een pet voeren maakt hem blij
      Gegeven "Beastkeeper" op tester10 heeft buiten Grom'gol een Lashtail Raptor getemd en is uit gevecht
      Als ik twee keer Feed Pet gebruik op een Cured Ham Steak, de tweede keer na 20 seconden
      Dan verdwijnt er per keer een stuk eten en krijgt de raptor de buff Feed Pet Effect
      En wordt het gezicht naast het petportret van rood eerst geel en dan groen
      En worden Rockscale Cod en Tough Jerky geweigerd met een melding

    @TC-6.271 @handmatig
    Scenario: Een pet iets leren kost trainingspunten
      Gegeven "Beastkeeper" op tester10 heeft een pas getemde raptor
      Als ik Beast Training open en Growl leer
      Dan staat Growl op de petbalk
      En is Great Stamina niet te leren, omdat er nog geen trainingspunten zijn

    @TC-6.272 @handmatig
    Scenario: De pettrainer laat een pet alles vergeten
      Gegeven de raptor van "Beastkeeper" kent Growl
      Als ik bij Zudd kies dat mijn pet alles moet vergeten en de prijs bevestig
      Dan gaat er 10 zilver af
      En staan er geen vaardigheden meer op de petbalk

    @TC-6.273 @auto @zonder-klik
    Scenario: Een pet in de stal zetten en terughalen
      Gegeven "Wolftamer" op tester34 heeft een Mangy Wolf getemd en staat ermee bij Erma in Goldshire
      Als ik een stalplaats koop en de pet erin zet
      Dan verdwijnt de pet uit de wereld en staat hij in het stalvenster
      En staat hij daar na opnieuw inloggen nog
      En komt hij met dezelfde naam en vaardigheden terug als ik hem ophaal

    @TC-6.274 @auto
    Scenario: Een companion wist de eigen pet niet
      Gegeven "Wolftamer" op tester34 heeft een eigen pet bij zich
      Als ik een companion oproep en daarna weer wegstuur
      Dan is de eigen pet de hele tijd gebleven, met dezelfde naam, trouw en vaardigheden

    @TC-6.275 @auto @companion
    Scenario: De talenten van een companion werken mee
      Gegeven "Captain" op tester28 heeft "Pyrene" als companion bij zich
      Als Pyrene op een oefenpop een kritieke vuurtreffer maakt
      Dan krijgt de oefenpop de debuff Ignite en verliest hij daar gezondheid aan

    @TC-6.275b @handmatig @companion
    Scenario: Een vijand sterft aan Ignite van een companion
      Gegeven "Captain" op tester28 heeft "Pyrene" als companion bij zich
      Als een vijand sterft aan Ignite van Pyrene
      Dan krijg ik XP en buit

    @TC-6.276 @handmatig
    Scenario: Judgement of Light geneest ook de companion
      Gegeven "Holyshock" op tester heeft "Execute" als gewonde companion bij zich
      Als ik met Seal of Light een vijand beoordeel en Execute hem slaat
      Dan stijgt de gezondheid van Execute regelmatig bij een treffer

    @TC-6.277 @auto @companion
    Scenario: Een priester zet Vampiric Embrace niet op zichzelf
      Gegeven "Captain" op tester28 heeft "Umbral" als companion bij zich
      Als wij een halve minuut stilstaan en daarna een oefenpop aanvallen
      Dan staat Vampiric Embrace niet als buff op Umbral of op mij

    @TC-6.278 @auto @companion
    Scenario: Een priester laat zijn schade over tijd tikken
      Gegeven "Captain" op tester28 heeft "Umbral" als companion bij zich
      Als wij drie kwart minuut een oefenpop aanvallen
      Dan staat Shadow Word: Pain in het gevechtslog met tikken en wordt hij pas vernieuwd als hij is afgelopen

    @TC-6.279 @auto
    Scenario: Een klik op de balk van de companion wordt uitgevoerd
      Gegeven "Overseer" op tester32 staat met "Votary" als companion bij een Theramore Combat Dummy
      Als ik op de balk van Votary op Vampiric Embrace klik en, zodra dat is gebeurd, op Power Word: Shield
      Dan krijgt de oefenpop de debuff Vampiric Embrace
      En krijg ik kort daarna het schild met het icoon bij mijn buffs

    @TC-6.280 @auto
    Scenario: Een hunter als companion gebruikt zijn shots
      Gegeven "Spellhaste" op tester9 roept "Longshot" op als companion
      Als ik Longshot van een afstand een vijand laat aanvallen
      Dan schiet Longshot naast Auto Shot ook Arcane Shot, telkens zodra de cooldown voorbij is

    @TC-6.281 @auto
    Scenario: Een rogue als companion spaart combo points
      Gegeven "Lifetap" op tester roept "Shiv" op als companion
      Als Shiv ruim een minuut een oefendummy aanvalt
      Dan staat er na een reeks Sinister Strikes een Eviscerate in het gevechtslog
      En gebruikt Shiv die niet eerder dan na vijf punten

    @TC-6.282 @auto
    Scenario: Een ability in de verkeerde stance wordt geweigerd
      Gegeven "Execute" op tester staat in Defensive Stance bij een oefendummy
      Als ik Charge en daarna Hamstring gebruik
      Dan weigert het spel beide met een melding over de stance
      En werkt Hamstring wel in Battle Stance

    @TC-6.283 @auto
    Scenario: Een spell met de rug naar de vijand mislukt
      Gegeven "Spellhaste" op tester9 heeft een oefendummy als doelwit
      Als ik een spell met een castbalk begin en me omdraai voordat de balk vol is
      Dan mislukt de spell met de melding dat het doelwit voor mij moet staan

    @TC-6.284 @auto
    Scenario: Een druid wisselt rechtstreeks van vorm
      Gegeven "Shifter" op tester12 is in Dire Bear Form
      Als ik Cat Form gebruik en daarna Moonfire
      Dan word ik meteen een kat
      En verlaat ik de kattenvorm vanzelf en wordt Moonfire gebruikt

    @TC-6.285 @auto
    Scenario: Een companion staat stil voor Arcane Missiles
      Gegeven "Longshot" op tester9 heeft "Spellhaste" als companion met Arcane Missiles op de balk en valt een oefendummy aan
      Als de companion Arcane Missiles gebruikt
      Dan vliegen er vijf projectielen naar de dummy, met steeds schade
      En doet de companion tot het einde niets anders

    @TC-6.286 @handmatig
    Scenario: Whirlwind van een vijand raakt wie blijft staan
      Gegeven "Beastkeeper" op tester10 vecht in Stranglethorn Vale met een Kurzen Elite
      Als de Kurzen Elite Whirlwind gebruikt
      Dan krijg ik twee seconden later schade als ik ben blijven staan
      En krijg ik geen schade van de Whirlwind als ik ben weggelopen

    @TC-6.287 @auto
    Scenario: Een talbuk slaat de speler weg en onderbreekt een spell
      Gegeven "Thornguard" op tester12 staat in Nagrand bij een Talbuk Thorngrazer
      Als ik de talbuk aanval en telkens Holy Light gebruik tot de talbuk Talbuk Strike gebruikt
      Dan vliegt mijn personage een stuk achteruit
      En stopt de castbalk van Holy Light als die liep

    @TC-6.288 @auto
    Scenario: Holy Shield doet schade bij een blok
      Gegeven "Thornguard" op tester12 vecht in Nagrand met een Talbuk Thorngrazer
      Als ik Holy Shield gebruik en de talbuk mij laat slaan
      Dan krijgt de talbuk Holy-schade bij elke slag die ik blok
      En doet mijn eigen slag geen extra schade van Holy Shield

    @TC-6.289 @handmatig
    Scenario: Een Warp Stalker springt achter de speler
      Gegeven "Thornguard" op tester12 is naar de Warp Stalkers in Terokkar Forest gereisd
      Als ik met een Warp Stalker vecht tot die Warp gebruikt
      Dan staat de Warp Stalker achter mij
      En slaat hij vanaf die plek verder

    @TC-6.290 @auto
    Scenario: Een warrior als companion maakt een zwakke vijand af met Execute
      Gegeven "Shiv" op tester roept "Execute" op als companion
      En Execute valt een oefendummy aan
      Als de dummy onder 20 procent gezondheid komt
      Dan staat Execute van de companion met schade in het gevechtslog
      En is de rage van de companion daarna leeg

    @TC-6.291 @auto
    Scenario: Een rogue als companion onderbreekt een spell
      Gegeven "Keepaway" op tester4 roept "Kicker" op als companion
      En Kick staat op de balk van Kicker
      Als wij een Defias Rogue Wizard aanvallen en die Frostbolt begint te casten
      Dan gebruikt Kicker Kick en stopt de castbalk van de vijand
      En gebruikt Kicker geen Kick zolang de vijand niets cast

    @TC-6.292 @auto
    Scenario: Life Tap van een warlock als companion
      Gegeven "Execute" op tester roept "Lifetap" op als companion
      En Lifetap heeft tegen een oefendummy mana verbruikt
      Als ik op de balk van de companion op Life Tap klik
      Dan daalt de gezondheid van Lifetap en stijgt de mana
      En gebruikt Lifetap die spell nooit uit zichzelf

    @TC-6.293 @handmatig
    Scenario: Een rogue als companion slaat met beide wapens
      Gegeven "Holyshock" op tester roept "Shiv" op als companion
      Als Shiv een halve minuut een vijand aanvalt
      Dan slaat het model afwisselend met de rechter- en de linkerhand
      En staan er gewone slagen van beide wapens in het gevechtslog

    @TC-6.294 @auto @companion
    Scenario: Een shaman als companion zet totems neer
      Gegeven "Redeemer" op tester28 heeft "Rager" als companion bij zich
      En vier totems, een van elk element, staan op de balk van Rager
      Als een Hulking Mountain Lion ons aanvalt
      Dan zet Rager van elk element een totem neer
      En krijg ik de buff Stoneskin
      En komen er geen nieuwe totems bij zolang deze er staan
      En schiet Searing Totem op de vijand

    @TC-6.295 @auto
    Scenario: Een hunter als companion legt een val
      Gegeven "Overseer" op tester32 roept "Trapster" op als companion
      Als er een vijand vlak bij Trapster staat en ik op zijn balk op Explosive Trap klik
      Dan ligt er een val bij Trapster
      En ontploft die na ongeveer twee seconden met schade in het gevechtslog

    @TC-6.296 @auto
    Scenario: Een shaman als companion betovert het wapen
      Gegeven "Overseer" op tester32 roept "Flamehand" op als companion
      Als ik op de balk van Flamehand op Flametongue Weapon klik
      Dan toont Flamehand de spell zonder foutmelding
      En staat bij de volgende slagen Flametongue Attack in het gevechtslog

    @TC-6.297 @auto
    Scenario: Het petvenster met een companion laat de client niet crashen
      Gegeven "Readiness" op tester roept "Execute" op als companion
      Als de client het portret in het petvenster vele keren opnieuw tekent, ook nadat Execute weg is
      Dan blijft de client draaien
      En hoort het petvenster bij Execute

    @TC-6.305 @handmatig @companion
    Scenario: Een andere venstergrootte met een companion laat de client niet crashen
      Gegeven de add-on CompanionPartyBar staat uit in de lijst met add-ons
      En "Holyshock" op tester roept "Execute" op als companion
      Als ik het venster van de client een paar keer groter en kleiner maak
      Dan blijft de client draaien
      En toont het petvenster linksboven het portret van Execute

    @TC-6.298 @auto
    Scenario: Blizzard van een companion raakt elke vijand in het gebied
      Gegeven "Overseer" op tester32 roept "Snowfall" op als companion
      En twee vijanden vlak bij elkaar staan bij mij
      Als ik een van hen selecteer en op de balk van Snowfall op Blizzard klik
      Dan ligt de sneeuwstorm op de grond bij die vijand
      En toont het gevechtslog schade van Snowfall bij beide vijanden

    @TC-6.299 @auto
    Scenario: Prayer of Healing van een companion geneest de hele groep
      Gegeven "Sufferer" op tester32 roept "Soother" op als companion
      En Prayer of Healing staat op zijn balk
      Als wij allebei gewond zijn en ik op Prayer of Healing klik
      Dan stijgt de health van ons allebei

    @TC-6.300 @auto
    Scenario: De client blijft draaien tijdens een lang gevecht
      Gegeven "Readiness" op tester roept "Execute" op als companion
      Als Execute minstens een half uur achter elkaar op de oefenpoppen vecht
      Dan blijft de client draaien
      En komt er geen nieuw bestand bij in de map Errors van de client

    @TC-6.301 @auto @companion
    Scenario: Een genezende companion helpt wie in gevaar is
      Gegeven "Bleeder" op tester28 heeft "Medic" als companion en met Life Tap minder dan 40 procent health
      Als ik op een oefenpop vecht en Medic de rol Healer geef
      Dan geneest Medic mij met Holy Shock
      En stijgt mijn health

    @TC-6.301b @handmatig @companion
    Scenario: Een genezende companion die zelf licht gewond is helpt eerst wie in gevaar is
      Gegeven "Medic" op tester28 is als companion met de rol Healer zelf licht gewond
      Als mijn health in een gevecht onder 40 procent zakt
      Dan geneest Medic eerst mij

    @TC-6.302 @auto
    Scenario: Een genezende companion kiest een groepsheal als wij beiden gewond zijn
      Gegeven "Sufferer" op tester32 roept "Soother" op als companion met de rol Healer
      En Prayer of Healing staat op zijn balk met autocast aan
      Als wij in een gevecht allebei ongeveer een derde van onze health kwijt zijn
      Dan gebruikt Soother uit zichzelf Prayer of Healing
      En stijgt de health van ons allebei, ook als ik 20 yard verderop sta

    @TC-6.303 @auto @companion
    Scenario: Een companion neemt de nieuwe actiebalk van zijn personage over
      Gegeven "Respec" op tester12 heeft "Shifter" een keer als companion opgeroepen en weer weggestuurd
      Als ik inlog met "Shifter", Rejuvenation op de eerste knop van de actiebalk zet en weer uitlog
      En ik met "Respec" opnieuw "Shifter" oproep
      Dan staat Rejuvenation op de eerste spellknop van de companionbalk
      En staat een spell die er al stond nog met dezelfde autocast aan of uit

    @TC-6.306 @auto
    Scenario: Sunder Armor kan missen
      Gegeven "Sunderer" op tester16 vecht met een Quillfang Ravager van ongeveer het eigen level
      Als ik steeds weer Sunder Armor gebruik
      Dan meldt het gevechtslog een paar keer Miss, Dodge of Parry
      En komt er op die momenten geen stapel bij
      En krijg ik dan het grootste deel van de rage terug

    @TC-6.307 @handmatig
    Scenario: Een ontweken Kidney Shot kost geen combopunten
      Gegeven "Shiv" op tester vecht met de Theramore Combat Dummy
      Als ik herhaaldelijk combopunten opbouw en Kidney Shot gebruik tot die een keer wordt ontweken, gepareerd of mist
      Dan is de dummy die keer niet verdoofd
      En houd ik mijn combopunten

    @TC-6.308 @handmatig
    Scenario: Een buff van een gewist talent verdwijnt
      Gegeven "Execute" op tester heeft talentpunten in Flurry en vecht met de Theramore Combat Dummy
      En het pictogram van Flurry staat bij mijn buffs na een crit
      Als ik meteen bij Captain Evencane in Theramore mijn talenten laat wissen
      Dan verdwijnt het pictogram van Flurry op dat moment
      En is mijn slagsnelheid weer zoals zonder Flurry

    @TC-6.309 @auto
    Scenario: Giftig gas zonder vijand doet schade
      Gegeven "Gassed" op tester13 staat in de tunnel van Naxxramas, waar twee gaswolken heen en weer drijven
      Als ik direct na het inloggen blijf staan
      Dan verlies ik telkens ongeveer 250 health door het gas zolang een wolk vlakbij is, volgens het gevechtslog
      En kom ik daardoor niet in gevecht
      En sterf ik daar binnen een minuut aan

    @TC-6.310 @auto
    Scenario: Klappen incasseren geeft rage
      Gegeven "Shackle" op tester3 staat 14 yard van een Servant of Allistarj, met nul rage
      Als ik naar hem toe loop, zonder zelf aan te vallen, en hem een halve minuut laat slaan
      Dan loopt mijn rage bij elke rake klap iets op, hoewel ik zelf niet sla

    @TC-6.311 @auto
    Scenario: Shamanistic Rage geeft mana terug
      Gegeven "Chainbolt" op tester7 staat tussen de oefenpoppen van Theramore
      Als ik eerst mana opmaak met Chain Lightning
      En daarna Shamanistic Rage gebruik en een pop een kwart minuut sla
      Dan krijg ik bij een deel van de klappen mana terug, zichtbaar in het gevechtslog en op de manabalk

    @TC-6.312 @auto
    Scenario: Een demon heeft een eigen naam
      Gegeven "Demonist" op tester15 staat in Stranglethorn Vale
      Als ik Summon Imp gebruik
      Dan staat in het petvenster een eigen naam, zoals Zigtik, en niet "Unknown" of "Imp"
      Als ik een Voidwalker oproep en daarna weer de Imp
      Dan heeft de Imp dezelfde naam als eerst
      Als ik uitlog en weer inlog
      Dan heeft de Imp nog steeds die naam

    @TC-6.313 @auto
    Scenario: Een nieuw zegel neemt de plaats in van het vorige
      Gegeven "Commander" op tester10 staat bij een oefenpop
      Als ik na elkaar Seal of Blood, Seal of Vengeance, Seal of Command en Seal of Light aanzet
      Dan staat na elke cast alleen het laatste zegel bij mijn buffs
      Als ik Seal of Vengeance aanzet, daarna Seal of Blood, en Judgement gebruik
      Dan toont het gevechtslog Judgement of Blood

    @TC-6.315 @auto
    Scenario: Finishing moves van een rogue groeien met combopunten
      Gegeven "Shiv" op tester staat bij een oefenpop met Deadly Poison op het tweede wapen
      Als ik Rupture gebruik met een combopunt en later met vijf
      Dan duurt Rupture eerst 8 en later 16 seconden, en doet elke tik de tweede keer meer schade
      Als er drie of meer doses Deadly Poison op de pop zitten en ik vijf combopunten heb
      Dan is de knop van Envenom verlicht en neemt Envenom de doses weg

    @TC-6.316 @auto
    Scenario: Immolate geeft Conflagrate vrij
      Gegeven "Lifetap" op tester staat bij een vijand zonder debuffs
      Dan is de knop van Conflagrate grijs
      Als ik Immolate op de vijand zet
      Dan licht Conflagrate op en verdwijnt Immolate zodra ik Conflagrate gebruik

    @TC-6.317 @auto
    Scenario: Swiftmend gebruikt een Rejuvenation op
      Gegeven "Shifter" op tester12 is in gewone gedaante en heeft niet al zijn health
      Dan is de knop van Swiftmend grijs
      Als ik Rejuvenation op mezelf zet en daarna Swiftmend gebruik
      Dan krijg ik in een keer ruim duizend health en verdwijnt Rejuvenation

    @TC-6.318 @auto
    Scenario: Ferocious Bite gebruikt alle energie
      Gegeven "Shifter" op tester12 is in Cat Form met vijf combopunten en meer dan 60 energie bij een oefenpop
      Als ik Ferocious Bite gebruik
      Dan is mijn energie daarna leeg

    @TC-6.319 @auto
    Scenario: Blessing of Light maakt Holy Light en Flash of Light sterker
      Gegeven "Commander" op tester10 heeft niet al zijn health
      Als ik Flash of Light op mezelf gebruik, daarna Blessing of Light en dan nog eens Flash of Light
      Dan geneest de tweede Flash of Light meer dan de eerste, als geen van beide kritisch is

    @TC-6.320 @auto
    Scenario: Six Demon Bag en Zandalarian Hero Charm doen iets
      Gegeven "Igniter" op tester15 draagt beide trinkets en staat bij de Combat Dummy
      Als ik Six Demon Bag op de dummy gebruik
      Dan treft een willekeurige spell de dummy, verschijnt er een felhound of word ik zelf een schaap
      Als ik daarna Zandalarian Hero Charm gebruik en Scorch blijf casten
      Dan krijg ik de buff Unstable Power met 12 stapels, en kost elke spell een stapel

    @TC-6.321 @auto
    Scenario: Ashtongue Talisman of Zeal antwoordt op Judgement
      Gegeven "Commander" op tester10 draagt de trinket en heeft Seal of Command aan
      Als ik een aantal keer Judgement op de Combat Dummy gebruik
      Dan krijgt de dummy na ongeveer de helft daarvan de debuff Enduring Judgement

    @TC-6.322 @auto
    Scenario: Dezelfde spell doet niet telkens dezelfde schade
      Gegeven "Igniter" op tester15 staat bij de Combat Dummy
      Als ik tien keer Scorch op de dummy gebruik
      Dan verschillen de treffers die niet kritisch zijn van elkaar, binnen het bereik van de tooltip plus mijn spell damage

    @TC-6.323 @auto
    Scenario: Piraten verslaan levert reputatie op bij Booty Bay
      Gegeven "Privateer" op tester13 staat bij Booty Bay voor een Bloodsail-piraat
      Als ik de piraat versla en het reputatievenster open
      Dan meldt de chat dat mijn reputatie bij Booty Bay stijgt en bij de Bloodsail Buccaneers daalt
      En staan Booty Bay, Ratchet, Gadgetzan en Everlook daarna in het reputatievenster

    @TC-6.324 @auto
    Scenario: Reputatie blijft na uitloggen
      Gegeven "Privateer" op tester13 heeft reputatie verdiend bij Booty Bay
      Als ik uitlog en weer inlog
      Dan toont het reputatievenster dezelfde standen als voor het uitloggen

    @TC-6.325 @auto @zonder-klik
    Scenario: Een handelaar geeft korting aan wie bij zijn factie geliefd is
      Gegeven "Spearman" op tester33 is Friendly bij Stormwind en staat bij Gunther Weller in de winkel
      Als ik een Short Spear bij Gunther Weller koop
      Dan staat hij te koop voor 96 zilver en 37 koper, vijf procent onder de volle prijs, en gaat precies dat bedrag van mijn geld af

    @TC-6.326 @auto @zonder-klik
    Scenario: Een quartermaster weigert wie nog geen aanzien heeft
      Gegeven "Stranger" op tester12 is Neutral bij The Aldor en staat bij Quartermaster Endarin in Shattrath
      Als ik Plans: Flamebane Bracers probeer te kopen
      Dan krijg ik een melding dat mijn reputatie te laag is, en houd ik mijn geld

    @TC-6.327 @auto
    Scenario: Een manadrankje geeft niet telkens evenveel mana
      Gegeven "Igniter" op tester15 heeft weinig mana en een stapel Greater Mana Potions
      Als ik een drankje gebruik, na de cooldown weer mana verbruik en nog een drankje gebruik
      Dan geeft elk drankje een bedrag van 700 tot 900 mana, en zijn de bedragen niet allemaal gelijk

    @TC-6.328 @auto
    Scenario: Mangle geeft een combo point en maakt Shred sterker
      Gegeven "Shredder" op tester19 staat in Cat Form achter de Combat Dummy
      Als ik Shred gebruik, daarna Mangle en dan weer Shred
      Dan geeft Mangle een combo point, en doet een gewone Shred daarna ongeveer 30 procent meer schade

    @TC-6.329 @auto
    Scenario: Devastate legt Sunder Armor aan en Shield Slam rekent met het schild
      Gegeven "Defender" op tester9 staat in Defensive Stance bij de Combat Dummy
      Als ik zes keer Devastate gebruik
      Dan heeft de dummy Sunder Armor met vijf stapels, en groeit de schade van Devastate mee
      Als ik daarna Shield Slam gebruik
      Dan doet die meer schade dan de tooltip zegt, door de block value van het schild

    @TC-6.330 @auto
    Scenario: Arcane Blast wordt sneller en duurder
      Gegeven "Blinker" op tester7 staat bij de Theramore Combat Dummy
      Als ik vier keer achter elkaar Arcane Blast gebruik
      Dan krijg ik een debuff tot drie stapels, en is elke volgende cast sneller en duurder

    @TC-6.331 @auto
    Scenario: Hemorrhage geeft een combo point
      Gegeven "Shiv" op tester kent Hemorrhage en staat bij een vijand
      Als ik Hemorrhage gebruik en die raakt
      Dan krijg ik een combo point en heeft de vijand de debuff Hemorrhage

    @TC-6.332 @auto
    Scenario: Crusader is op level 70 zwakker dan op level 60
      Gegeven "Crusader" op tester8 heeft de enchant Crusader op het wapen
      Als ik sla tot de buff Holy Strength verschijnt
      Dan stijgt mijn strength met 60 in plaats van 100

    @TC-6.333 @handmatig
    Scenario: Een wachter van Booty Bay is pas aan te vallen na At War
      Gegeven "Privateer" op tester13 loopt naar een Booty Bay Bruiser bij de tunnel van Booty Bay
      Als ik de wachter probeer aan te vallen
      Dan lukt dat niet
      Als ik in het reputatievenster At War aanzet bij Booty Bay
      Dan valt de wachter mij niet uit zichzelf aan, maar kan ik de wachter wel aanvallen en slaat die terug

    @TC-6.334 @handmatig
    Scenario: De fakkel van een quest telt op de juiste lijken
      Gegeven "Torcher" op tester16 staat bij de dorpelingen van Sunspring Post en heeft de quest Stopping the Spread
      Als ik naast een Sunspring Villager de Torch of Liquid Fire uit mijn tas gebruik
      Dan verschijnt "Sunspring Villager" met 1/10 in beeld en in het questlog
      En telt een gedode Murkblood niet mee voor die quest

    @TC-6.335 @handmatig
    Scenario: Een plek ontdekken is geen gedode vijand
      Gegeven "Pathfinder" op tester16 staat bij de Frostmane Headhunters en heeft de quest Frostmane Hold
      Als ik vijf Frostmane Headhunters dood zonder de grot Frostmane Hold te bezoeken
      Dan staat het questlog op 5/5 en is de quest nog niet klaar
      Als ik daarna de grot in loop
      Dan meldt het spel dat het doel is bereikt en is de quest klaar

    @TC-6.336 @auto
    Scenario: Een kampvuur kost geen hout
      Gegeven "Caller" op tester16 heeft geen Simple Wood en geen Flint and Tinder bij zich
      Als ik Basic Campfire cast en de cast uitkomt
      Dan brandt er een kampvuur voor mij en komt er geen melding over een ontbrekend reagens

    @TC-6.337 @auto
    Scenario: Noggenfogger en Savory Deviate Delight doen iets
      Gegeven "Tinkerer" op tester16 heeft Noggenfogger Elixir en Savory Deviate Delight in de tas
      Als ik enkele keren van de Noggenfogger Elixir drink
      Dan word ik een skelet, word ik klein of val ik langzaam, per keer een van de drie
      Als ik Savory Deviate Delight eet
      Dan verander ik in een piraat of een ninja

    @TC-6.338 @auto
    Scenario: De Shrink Ray krimpt meestal het doelwit
      Gegeven "Tinkerer" op tester16 draagt de Gnomish Shrink Ray en staat bij een tijger
      Als ik de tijger selecteer en de Shrink Ray gebruik
      Dan wordt de tijger kleiner en krijgt hij de debuff Shrink Ray
      En krimp of groei ik in ongeveer een op de vijf keren zelf

    @TC-6.339 @auto
    Scenario: Schade van een voorwerp begint het gevecht
      Gegeven "Tinkerer" op tester16 draagt The Decapitator en staat op afstand van een tijger
      Als ik de tijger selecteer en de bijl in het karaktervenster gebruik
      Dan verliest de tijger ongeveer 500 health en valt hij mij aan
      En krijg ik zijn buit als een voorwerp hem doodt

    @TC-6.340 @auto
    Scenario: Een schrijn antwoordt op een drank
      Gegeven "Caller" op tester16 staat naast de Shaman Shrine boven de Valley of Trials
      Als ik de Earth Sapta uit mijn tas gebruik
      Dan speelt de schrijn zijn animatie af
      En krijg ik de buff Sapta Sight

    @TC-6.341 @auto
    Scenario: Een geest krijgt geen valschade
      Gegeven "Faller" op tester19 is dood en heeft de geest vrijgelaten
      Als ik als geest bij het kerkhof van Searing Gorge van een helling van veertig meter loop
      Dan verschijnt er geen valschade
      En houdt de geest 1 health en kan ik gewoon verder lopen

    @TC-6.342 @auto
    Scenario: Eye of Gruul maakt de volgende heal goedkoper
      Gegeven "Trancer" op tester16 draagt de Eye of Gruul
      Als ik Renew op mijzelf blijf gebruiken tot de buff Healing Trance verschijnt, gemiddeld een op de vijftig keer
      Dan kost de volgende heal 450 mana minder, of niets als hij goedkoper is
      En verdwijnt de buff bij die heal

    @TC-6.343 @auto
    Scenario: De vermomming van de Dragonmaw werkt op Netherwing Ledge
      Gegeven "Infiltrator" op tester16 heeft de quest In Service of the Illidari en staat bij Overlord Mor'ghor
      Als ik inlog
      Dan zie ik eruit als een fel orc en heb ik de buff Dragonmaw Illusion
      En vallen de Dragonmaw mij niet aan en kan ik met Overlord Mor'ghor praten
      En verdwijnt de vermomming als ik de rand van Netherwing Ledge verlaat

    @TC-6.344 @auto
    Scenario: De doden van Caer Darrow zijn alleen te zien met Spectral Essence
      Gegeven "Medium" op tester16 staat op Caer Darrow en ziet geen inwoners
      Als ik het sieraad Spectral Essence draag
      Dan verschijnen de inwoners van Caer Darrow en kan ik met hen praten
      En verdwijnen ze binnen een paar seconden als ik het sieraad afdoe

    @TC-6.345 @handmatig
    Scenario: Wie onzichtbaar is, ziet zelf geen zichtbare wezens
      Gegeven "Medium" op tester16 loopt vanaf Caer Darrow tot er een zichtbaar wezen in beeld is
      Als ik Invisibility gebruik en drie seconden wacht
      Dan verdwijnt het wezen uit beeld
      En komt het terug zodra Invisibility afloopt

    @TC-6.346 @handmatig
    Scenario: Drank vervaagt het beeld en raakt uitgewerkt
      Gegeven "Medium" op tester16 heeft vijf Flagons of Mead
      Als ik ze alle vijf achter elkaar drink
      Dan wordt het beeld steeds waziger en slingert mijn personage
      En wordt het beeld daarna in de loop van enkele minuten weer scherp

    @TC-6.347 @auto
    Scenario: Vial of the Sunwell geeft zijn opgespaarde heals af
      Gegeven "Trancer" op tester16 draagt Vial of the Sunwell en is gewond
      Als ik vijf keer Renew of Flash Heal op mezelf gebruik
      Dan loopt de buff Holy Energy op
      En als ik daarna het sieraad gebruik, krijg ik 100 health per stapel terug en is de buff weg

    @TC-6.348 @auto @companion
    Scenario: Divine Intervention beëindigt het gevecht van de paladin
      Gegeven "Medic" op tester28 heeft "Captain" als companion bij zich en slaat op een oefenpop
      Als ik Divine Intervention op de companion gebruik
      Dan ga ik dood en kan ik mijn geest vrijlaten
      En staat Divine Intervention bij de buffs van de companion
      En slaat mijn personage niet meer en is het uit het gevecht

    @TC-6.349 @handmatig
    Scenario: Curse of Doom laat soms een Doomguard binnen
      Gegeven "Reaper" op tester15 vervloekt steeds een vijand met Curse of Doom en laat die sterven
      Als dat ongeveer twintig keer is gebeurd
      Dan is er minstens een keer een Doomguard bij het lijk verschenen, wat door toeval langer kan duren
      En valt die Doomguard mij aan, want hij gehoorzaamt niemand

    @TC-6.350 @auto
    Scenario: Elke Judgement heeft in het gevechtslog de naam van zijn zegel
      Gegeven "Commander" op tester10 valt een oefenpop aan
      Als ik achter elkaar Seal of Command, Vengeance en Blood gebruik, met na elk zegel een slag en Judgement
      Dan noemt het gevechtslog Judgement of Command, Judgement of Vengeance en Judgement of Blood

    @TC-6.351 @auto
    Scenario: Een demon van de vijand gehoorzaamt na Enslave Demon
      Gegeven "Enslaver" op tester16 staat bij een Lesser Felguard in Ashenvale
      Als ik Enslave Demon op die demon gebruik en wegloop
      Dan loopt hij met mij mee en val ik niet meer onder zijn vijanden
      En staan Fire Shield en Knockdown op de balk van mijn pet
      Als ik hem op een andere Lesser Felguard afstuur
      Dan vecht hij daarmee

    @TC-6.352 @auto
    Scenario: Een weggestuurde demon keert zich tegen de warlock
      Gegeven "Enslaver" op tester16 heeft een Lesser Felguard met Enslave Demon
      Als ik hem via de balk wegstuur
      Dan verdwijnt hij niet, maar valt hij mij aan
      En is mijn petbalk leeg

    @TC-6.353 @handmatig
    Scenario: Het weer verandert met een beheerderscommando
      Gegeven ik ben met een beheerdersaccount in Elwynn Forest
      Als ik ".wchange 1 0.8" typ
      Dan begint het hard te regenen
      Als ik ".wchange 0 0" typ
      Dan klaart het weer op

    @TC-6.354 @handmatig
    Scenario: Het weer verandert vanzelf
      Gegeven ik ben in Dun Morogh, waar het in de winter vaak sneeuwt
      Als ik daar een uur speel
      Dan begint of stopt het in die tijd vanzelf met sneeuwen

    @TC-6.355 @auto
    Scenario: Als priest een vijand besturen met Mind Control
      Gegeven "Mindbender" op tester16 staat bij de Defias in Elwynn Forest
      Als ik Mind Control op een Defias Rogue Wizard gebruik
      Dan kijk ik mee vanaf de wizard en loopt de wizard met mijn toetsen, terwijl mijn priest blijft staan
      En staan Attack en Frostbolt van de wizard op de petbalk
      Als ik met de wizard een andere Defias aanval
      Dan vechten die twee met elkaar
      Als ik het kanaal met Escape stop
      Dan staat mijn camera weer op de priest, op dezelfde plek als eerst
      En valt de wizard mij aan

    @TC-6.356 @handmatig
    Scenario: Als hunter door de ogen van het eigen beest lopen
      Gegeven "Beastkeeper" op tester10 heeft een getemd beest bij zich
      Als ik Eyes of the Beast gebruik
      Dan loop ik met mijn toetsen als het beest en blijft de hunter staan
      Als ik het kanaal stop
      Dan bestuur ik de hunter weer en loopt het beest naar mij terug

    @TC-6.357 @handmatig
    Scenario: Meekijken met Mind Vision
      Gegeven "Mindbender" op tester16 heeft een Defias in de buurt geselecteerd
      Als ik Mind Vision gebruik
      Dan zie ik de omgeving vanuit de Defias
      Als het kanaal stopt
      Dan zie ik weer vanuit mijn priest

    @TC-6.364 @auto
    Scenario: Vechten op een helling
      Gegeven "Sunderer" op tester16 staat op een helling en een Quillfang Ravager valt aan
      Als ik auto attack aanzet en Sunder Armor gebruik
      Dan komt de vijand tot vlak voor mij, ongeveer op halve slagafstand
      En raakt Sunder Armor zonder de melding Out of range
      En blijft de vijand staan zolang ik niet echt wegloop

    @TC-6.365 @auto
    Scenario: Gevechtslog bij een kampvuur
      Gegeven "Wardbreaker" op tester15 staat midden in een brandend kampvuur
      Als ik daar tien seconden blijf staan
      Dan toont de client elke drie seconden schade door vuur
      En is die schade steeds even groot en nooit kritiek

    @TC-6.366 @handmatig
    Scenario: De Hallowed Wand verkleedt een groepslid
      Gegeven "Tinkerer" op tester16 heeft de Hallowed Wand - Pirate in de tas en een groepslid naast zich
      Als ik de toverstaf op het groepslid gebruik
      Dan verandert het groepslid in een piraat
      En weigert de client de toverstaf op mijzelf

    @TC-6.367 @auto
    Scenario: Projectielen van vijanden en totems
      Gegeven "Keepaway" op tester4 vecht met een Defias Rogue Wizard
      Als de wizard Frostbolt gebruikt
      Dan zie ik de Frostbolt van de wizard naar mij toe vliegen
      En staat een geresiste Frostbolt met de naam van de wizard in het gevechtslog

  Regel: Bij een escortequest loopt de NPC met mij mee

    @TC-6.370 @handmatig
    Scenario: De escorte mislukt als ik wegblijf
      Gegeven "Chaperone" op tester18 staat bij The Defias Traitor op Sentinel Hill
      Als ik The Defias Brotherhood aanneem en blijf staan terwijl de verrader wegrent
      Dan meldt het scherm binnen een minuut dat de quest is mislukt
      En staat de verrader kort daarna weer op zijn plek

    @TC-6.371 @handmatig
    Scenario: De verrader brengt mij naar Moonbrook
      Gegeven "Chaperone" op tester18 heeft de mislukte quest uit het questlog gehaald
      Als ik The Defias Brotherhood opnieuw aanneem en met de verrader meeren
      Dan praat de verrader tegen mij en rent hij naar Moonbrook
      En rent hij na elk gevecht verder
      En is de quest voltooid als hij zegt waar de Defias zich verbergen

    @TC-6.372 @handmatig
    Scenario: Kaya loopt met mij mee en wordt overvallen
      Gegeven "Kayaguard" op tester18 is een mens en staat bij Kaya Flathoof in Stonetalon
      Als ik Protect Kaya aanneem en met Kaya meeloop
      Dan valt Kaya mij niet aan
      En springen onderweg drie Grimtotem tevoorschijn die Kaya aanvallen
      En loopt Kaya verder als zij dood zijn
      En is de quest voltooid bij Camp Aparaje

  Regel: Bij sommige quests loopt de NPC achter mij aan

    @TC-6.373 @handmatig
    Scenario: Mist volgt mij naar Arynia
      Gegeven "Mistwalker" op tester18 staat bij Mist in Teldrassil
      Als ik de quest Mist aanneem en naar Sentinel Arynia Cloudsbreak bij de Oracle Glade ren
      Dan rent Mist vloeiend met mij mee en blijft Mist naast mij staan als ik stilsta
      En is de quest voltooid zodra Mist bij Arynia is, en verdwijnt Mist

    @TC-6.374 @handmatig
    Scenario: Ringo valt flauw en staat op door de veldfles
      Gegeven "Ringoguide" op tester18 staat bij Ringo in Fire Plume Ridge
      En Ringo ligt op de grond
      Als ik A Little Help From My Friends aanneem en wegloop
      Dan staat Ringo op en volgt Ringo mij
      En valt Ringo binnen een minuut flauw
      En staat Ringo weer op als ik naast hem Spraggle's Canteen gebruik
      En is de quest voltooid bij Spraggle Frock in Marshal's Refuge

    @TC-6.375 @handmatig
    Scenario: Ranshalla wacht bij elk vuur op mij
      Gegeven "Altarguard" op tester18 staat bij Ranshalla in Winterspring
      Als ik Guardians of the Altar aanneem en met Ranshalla meeloop
      Dan blijft Ranshalla bij het eerste vuur staan en begint te zingen
      En kan ik het vuur aanklikken, waarna Ranshalla verder loopt
      En verschijnen bij het altaar twee priesteressen, licht en een edelsteen
      En is de quest voltooid als Ranshalla knielt

    @TC-6.378 @handmatig
    Scenario: Dood kan ik geen spells of voorwerpen gebruiken
      Gegeven "Seeder" op tester15 heeft een Soulstone op zichzelf en is gedood
      Als ik Fel Armor of een voorwerp uit mijn rugzak probeer te gebruiken
      Dan gebeurt er niets, behalve een melding dat ik dood ben
      En blijft mijn mana gelijk
      En werkt de knop voor de Soulstone nog wel
      En kan ik na het opstaan Fel Armor weer gebruiken

    @TC-6.379 @auto @zonder-klik
    Scenario: Calvin Montague geeft zich over
      Gegeven "Dealbreaker" op tester18 staat bij Calvin Montague in Tirisfal Glades
      Als ik A Rogue's Deal aanneem
      Dan valt Calvin mij aan
      En geeft Calvin zich over in plaats van te sterven, ook na een enkele zware klap
      En kan ik Calvin daarna niet meer aanvallen
      En is de quest na een kwart minuut voltooid en bij Calvin in te leveren
      En krijg ik daar 27 koper voor: 25 van de quest en 2 in plaats van XP op level 70

    @TC-6.380 @handmatig
    Scenario: Slim Jahn probeert te ontsnappen
      Gegeven "Slimchaser" op tester18 staat bij Mikhail in de herberg van Menethil
      Als ik The Missing Diplomat aanneem
      Dan sluipt Slim naar de deur en wordt daar zichtbaar
      En roept Slim een vriend zodra het gevecht begint
      En verdwijnt de vriend als Slim verslagen is
      En is de quest voltooid nadat Slim heeft gepraat
      Als ik de quest opnieuw doe en Slim laat gaan
      Dan mislukt de quest

    @TC-6.381 @handmatig
    Scenario: Hinderlaag in Pyrewood Village
      Gegeven "Ambusher" op tester18 staat bij Deathstalker Faerleia in Silverpine Forest
      Als ik Pyrewood Ambush aanneem
      Dan komen er vier groepen raadsleden, van een, twee, drie en drie
      En is de quest voltooid als de laatste groep dood is

    @TC-6.382 @handmatig
    Scenario: Vier kampioenen na elkaar
      Gegeven "Trialist" op tester18 staat bij Master Kelerun Bloodmourn
      Als ik The Second Trial aanneem en de Harbinger of the Second Trial aanklik
      Dan verschijnen vier kampioenen die ik nog niet kan aanvallen
      En vallen ze mij een voor een aan, telkens een kwart minuut na de vorige
      En is de quest voltooid als de vierde dood is

    @TC-6.383 @handmatig
    Scenario: Private Hendel wordt weggehaald
      Gegeven "Deserthunter" op tester18 staat bij Private Hendel in Dustwallow Marsh
      Als ik The Missing Diplomat aanneem
      Dan vallen Hendel en de wachters bij hem mij aan
      En geeft Hendel zich over en rennen de wachters weg
      En lopen Jaina, Tervosh en Pained naar Hendel toe
      En is de quest voltooid als Tervosh hem wegstuurt

    @TC-6.384 @handmatig
    Scenario: Gewonde soldaten verbinden
      Gegeven "Fieldmedic" op tester19 staat bij Doctor Gustaf VanHowzen in Theramore
      Als ik Triage aanneem
      Dan krijg ik een Triage Bandage
      En liggen er na tien seconden twee of drie gewonde soldaten op de bedden, van wie de gezondheid daalt
      Als ik een soldaat verbind
      Dan staat die op, bedankt mij en rent weg
      En is de quest voltooid na vijftien geredde soldaten
      En mislukt de quest na zes doden

    @TC-6.385 @handmatig
    Scenario: Bartleby geeft zich over
      Gegeven "Barbrawler" op tester19 staat bij Bartleby in Stormwind
      Als ik Beat Bartleby aanneem
      Dan valt Bartleby mij aan
      En geeft Bartleby zich over in plaats van te sterven
      En is de quest meteen voltooid

    @TC-6.386 @handmatig
    Scenario: Kanati Greycloud wordt aangevallen
      Gegeven "Whitereach" op tester19 staat bij Kanati Greycloud in Thousand Needles
      Als ik Protect Kanati Greycloud aanneem
      Dan komen er drie Galak Assassins
      En is de quest voltooid kort nadat zij dood zijn

    @TC-6.387 @handmatig
    Scenario: Slag om de Barrens
      Gegeven "Bannerhunter" op tester19 staat bij Regthar Deathgate in The Barrens
      Als ik Counterattack! aanneem
      Dan staan er ten westen van Regthar Horde en Kolkar tegenover elkaar
      En komen er nieuwe strijders voor wie valt
      En verschijnt Warlord Krom'zar na twintig dode Kolkar
      En kan ik zijn banier buitmaken en inleveren

    @TC-6.388 @handmatig
    Scenario: Boeren op de vlucht
      Gegeven "Lightkeeper" op tester19 staat bij Eris Havenfire in Eastern Plaguelands
      Als ik The Balance of Light and Shadow aanneem
      Dan lopen er elf boeren naar Eris, langs acht boogschutters
      En komt er een volgende golf zodra de vorige binnen of dood is
      En is de quest voltooid na vijftig geredde boeren
      En mislukt de quest na vijftien doden

    @TC-6.389 @auto @zonder-klik
    Scenario: Een beroep leren
      Gegeven "Brewnovice" op tester20 staat bij Lilyssia Nightbreeze in Stormwind
      Als ik Alchemy (Apprentice) koop
      Dan staat Alchemy in mijn vaardigheden op 1 van 75
      En ken ik Elixir of Lion's Strength, Minor Healing Potion en Elixir of Minor Defense
      Als ik uitlog en weer inlog
      Dan is dat nog zo

    @TC-6.390 @auto
    Scenario: Een hogere rang en een recept
      Gegeven "Brewscholar" op tester20 heeft Alchemy op 60 van 75
      Als ik Alchemy (Journeyman) koop
      Dan staat Alchemy op 60 van 150
      Als ik Recipe: Elixir of Minor Agility gebruik
      Dan ken ik Elixir of Minor Agility en is het recept weg

    @TC-6.391 @handmatig
    Scenario: Een quest uit een voorwerp, die bij een kist eindigt
      Gegeven "Mapfinder" op tester20 staat bij de Captain's Footlocker aan de kust van Westfall
      Als ik Captain Sander's Treasure Map in mijn tas aanklik en de quest aanneem
      Dan staat Captain Sander's Hidden Treasure in mijn questlog en is de kaart weg
      Als ik de Captain's Footlocker aanklik en de quest inlever
      Dan biedt de kist het volgende deel van de quest aan

    @TC-6.392 @auto @zonder-klik
    Scenario: Stof inleveren, één keer en steeds opnieuw
      Gegeven "Clothgiver" op tester20 staat bij Clavicus Knavingham in Stormwind
      Als ik A Donation of Wool inlever
      Dan zijn 60 Wool Cloth weg en staat de quest niet meer in de lijst
      Als ik Additional Runecloth twee keer inlever
      Dan zijn 40 Runecloth weg en staat de quest nog in de lijst

    @TC-6.393 @handmatig
    Scenario: Een dagelijkse quest
      Gegeven "Dailyfisher" op tester20 staat bij Old Man Barlo ten noorden van Shattrath
      Als ik de ene dagelijkse quest die Old Man Barlo vandaag heeft aanneem en meteen inlever
      Dan krijg ik de beloning en verdwijnt het uitroepteken
      Als ik uitlog en weer inlog
      Dan biedt Old Man Barlo vandaag geen dagelijkse quest meer aan

    @TC-6.394 @auto
    Scenario: Winter Veil in Ironforge
      Gegeven "Feastgoer" op tester20 staat in The Commons in Ironforge
      Als ik ".holiday start 2" typ
      Dan verschijnen Greatfather Winter, zijn helpers en de versiering
      En heeft een wachter of bezoeker met een kerstmuts die muts op
      Als ik ".holiday stop 2" typ
      Dan zijn Greatfather Winter en de versiering weg

    @TC-6.395 @auto
    Scenario: De Darkmoon Faire bij Goldshire
      Gegeven "Fairgoer" op tester20 staat op het veld naast Goldshire
      Als ik ".holiday start 84" typ
      Dan staan de tenten en de medewerkers van de kermis er
      Als ik bij Gelvas Grimegate 5 Tickets - Darkmoon Flower inlever
      Dan zijn vijf Darkmoon Faire Prize Tickets weg en heb ik een Darkmoon Flower

    @TC-6.396 @auto
    Scenario: De lijst van lopende feesten
      Gegeven "Feastgoer" op tester20 is ingelogd
      Als ik ".holiday list" typ
      Dan zie ik de nummers en namen van wat vandaag loopt, waaronder het bier van de maand

    @TC-6.401 @handmatig
    Scenario: Feestdagen uitzetten
      Gegeven het vinkje voor feestdagen op het tabblad Settings van de launcher staat uit
      En de server is daarna opnieuw gestart
      Als ik met "Feastgoer" op tester20 inlog en ".holiday list" typ
      Dan staat er geen jaarlijks feest in de lijst en is Greatfather Winter er niet
      Als ik het vinkje aanzet en de server tussen 15 december en 2 januari opnieuw start
      Dan is Greatfather Winter er weer

    @TC-6.402 @auto
    Scenario: Volle tassen geven een melding
      Gegeven "Fullbagger" op tester20 heeft een rugzak vol Soul Shards
      Als ik een tijger met Drain Soul dood
      Dan meldt de client dat mijn tassen vol zijn en krijg ik geen Soul Shard

    @TC-6.420 @auto
    Scenario: Een dier temmen en voeren met een companion erbij
      Gegeven "Tamer" op tester15 heeft geen pet en heeft "Outfitter" als companion opgeroepen
      Als ik de Young Stranglethorn Tiger tem
      Dan staat de tijger naast mij en is Outfitter er nog
      En verschijnen de petbalk en het petvenster met de naam en het gezicht van de tijger
      En kan ik hem een stuk vlees voeren

    @TC-6.421 @auto @companion
    Scenario: Pet en companion krijgen elk hun eigen bevelen
      Gegeven "Tamer" heeft zijn tijger en "Outfitter" bij zich
      Als ik de tijger met de petbalk laat aanvallen en Outfitter op Stay zet met het bericht dat het menu van zijn portret stuurt
      Dan valt alleen de tijger aan
      Als ik de tijger met de petbalk terugroep en Outfitter met zo'n bericht laat aanvallen
      Dan valt alleen Outfitter aan en blijft de petbalk van de tijger

    @TC-6.422 @auto
    Scenario: Van demon wisselen met een companion erbij
      Gegeven "Demonist" op tester15 heeft "Outfitter" als companion opgeroepen
      Als ik eerst de imp en daarna de voidwalker oproep
      Dan toont de petbalk steeds de spells van de laatste demon en blijft Outfitter staan
      Als ik de voidwalker met de petbalk wegstuur
      Dan verdwijnen de petbalk en het petvenster, blijft Outfitter staan en crasht de client niet

    @TC-6.423 @auto
    Scenario: Een demon oproepen midden in een gevecht
      Gegeven "Midcaller" op tester24 slaat op een Hulking Mountain Lion met "Onlooker" als companion erbij en heeft geen demon
      Als ik tijdens het gevecht de imp oproep
      Dan vecht de imp mee
      En staat de petbalk er uiterlijk zodra het gevecht voorbij is, zonder melding over een geblokkeerde add-on

    @TC-6.424 @auto
    Scenario: Uitloggen met pet en companion
      Gegeven "Tamer" heeft zijn tijger en "Outfitter" bij zich
      Als ik uitlog en weer inlog
      Dan staat de tijger naast mij met dezelfde naam en heeft hij de petbalk
      Als ik Outfitter oproep en weer wegstuur
      Dan blijven de tijger en zijn petbalk staan

    @TC-6.425 @auto
    Scenario: Een weggestuurd dier terugroepen met een companion erbij
      Gegeven "Tamer" heeft zijn tijger en "Outfitter" bij zich
      Als ik de tijger met Dismiss Pet wegstuur en daarna Call Pet gebruik
      Dan staat de tijger weer naast mij, met de petbalk en het petvenster
      En is Outfitter er nog

    @TC-6.426 @auto
    Scenario: Call Pet en Revive Pet zonder dier
      Gegeven "Tamer" heeft geen dier en geen companion bij zich
      Als ik Call Pet en daarna Revive Pet gebruik
      Dan meldt de client beide keren meteen dat ik geen pet heb
      En begint er geen cast en kost het geen mana

    @TC-6.478 @auto
    Scenario: Een getemd dier heet naar zijn familie en krijgt één keer een eigen naam
      Gegeven "Tamer" heeft geen dier bij zich
      Als ik een Young Stranglethorn Tiger tem
      Dan heet mijn dier "Cat" in het petvenster en boven zijn hoofd
      Als ik het via het menu van het petvenster hernoem naar "Mimi"
      Dan heet het meteen "Mimi" en staat hernoemen niet meer in het menu
      Als ik het met Dismiss Pet wegstuur en met Call Pet terugroep
      Dan heet het nog steeds "Mimi" en staat hernoemen niet in het menu

    @TC-6.489 @auto
    Scenario: Een getemd dier komt na zijn respawntijd terug in de wereld
      Gegeven "Tamer" heeft geen dier bij zich
      Als ik de Young Stranglethorn Tiger voor mij tem
      Dan is de wilde tijger meteen weg en staat er een tijger naast mij
      Als er een uur voorbij is
      Dan staat er weer één wilde Young Stranglethorn Tiger op dezelfde plek
      En is mijn eigen tijger er nog

  Regel: In de neutrale modus praten en groeperen beide facties met elkaar

    @TC-6.397 @auto
    Scenario: Praten en roepen met de andere factie
      Gegeven "Commoner" op tester21 en "Orcspeaker" op tester22 zijn in twee clients ingelogd en staan naast elkaar in Goldshire
      Als "Commoner" met /say en daarna met /yell een zin stuurt
      Dan leest "Orcspeaker" beide zinnen letterlijk, in de chat en in de tekstballon
      En andersom ook

    @TC-6.398 @auto
    Scenario: Een groep met de andere factie
      Gegeven "Commoner" en "Orcspeaker" staan naast elkaar in Goldshire
      Als "Commoner" "/invite Orcspeaker" typt en "Orcspeaker" de uitnodiging aanneemt
      Dan staan zij in elkaars groepsvenster
      En lezen zij elkaars berichten in /party

    @TC-6.399 @auto
    Scenario: Een groepslid van de andere factie genezen
      Gegeven "Commoner" en "Orcspeaker" zitten in één groep
      En "Orcspeaker" doet drie keer Life Tap en mist daardoor ongeveer 420 health
      Als "Commoner" Flash Heal op "Orcspeaker" doet
      Dan stijgt de health van "Orcspeaker" met het bedrag dat het gevechtslog bij Flash Heal noemt

    @TC-6.403 @auto
    Scenario: Vijanden die bij elkaar horen vallen samen aan
      Gegeven "Packhunter" op tester24 staat in Arathi Highlands naast de weg van vijf trollen van Witherbark
      Als ik één van de vijf aanval
      Dan vallen de andere vier mij na ongeveer twee seconden ook aan
      En als ik ver genoeg wegren, lopen ze samen terug

    @TC-6.404 @handmatig
    Scenario: Een patrouille loopt samen
      Gegeven "Packhunter" kijkt vanaf een afstand naar de vijf trollen van Witherbark
      Als de Witherbark Shadowcaster aan de ronde begint
      Dan lopen de andere vier mee en houden ze hun plaats naast de leider

    @TC-6.405 @handmatig
    Scenario: Verkende gebieden blijven op de kaart staan
      Gegeven ik speel een eigen personage (testpersonages beginnen bij elke start van de server opnieuw)
      Als ik naar een plek loop die op de wereldkaart nog leeg is
      Dan meldt de client dat ik die plek heb ontdekt en 25 XP krijg, en verschijnt zij op de kaart
      En als de server opnieuw is gestart, staat zij er nog

  Regel: Een klap in de rug kan versuffen

    @TC-6.406 @auto
    Scenario: Een vijand slaat een ruiter van de pony
      Gegeven "Bolter" op tester24 staat in Hillsbrad Foothills op 18 meter van een eenzame Starving Mountain Lion en is op Travel Pony geklommen
      Als ik de leeuw naar mij toe laat komen en hem minstens 20 keer van voren laat raken
      Dan krijg ik Dazed geen enkele keer en blijf ik op de pony zitten
      Als ik langs de leeuw rijd en met mijn rug naar hem toe blijf staan
      Dan val ik binnen ongeveer een halve minuut van de pony, met het debuff-icoon Dazed

    @TC-6.406b @handmatig
    Scenario: Dazed maakt langzaam
      Gegeven een vijand heeft "Bolter" op tester24 van de pony geslagen
      Dan loop ik 4 seconden half zo snel

  Regel: Een companion heeft wat aan zijn gear

    @TC-6.407 @auto
    Scenario: Een companion met veel crit rating slaat vaak kritiek
      Gegeven "Duellist" op tester24 staat in Theramore naast een Theramore Combat Dummy en roept "Sharpeye" op als companion
      Als ik de pop aanval en Sharpeye ongeveer honderd keer laat slaan
      Dan is in het gevechtslogboek ongeveer 93 procent van de klappen van Sharpeye kritiek, en minstens 86 procent
      # Zonder crit rating zou het 75 procent zijn: 69 door het niveauverschil en 6 door agility.
      En mist Sharpeye zelden
      En zijn mijn eigen klappen, zonder crit rating, minder vaak kritiek: ongeveer 72 procent, want de pop is level 1

  Regel: Talenten en zegeningen tellen mee voor een companion

    @TC-6.408 @auto
    Scenario: Een companion heeft de health van zijn talenten en van Blessing of Kings
      Gegeven ik heb ingelogd met "Sturdy" op tester24 en zijn maximale health genoteerd
      Als ik inlog met "Kingmaker" en "Sturdy" oproep als companion
      Dan toont zijn portret dezelfde maximale health
      Als ik Blessing of Kings op Sturdy zet
      Dan stijgt zijn maximale health met ruim honderd
      En loopt zijn health buiten gevecht vol tot het nieuwe maximum

  Regel: Klappen hinderen een companion zoals een speler

    @TC-6.468 @auto @companion
    Scenario: Een klap zet de cast van een companion terug
      Gegeven "Bystander" op tester29 staat in Alterac Mountains bij een eenzame Hulking Mountain Lion en roept "Tardy" op als companion
      Als ik Tardy de leeuw laat aanvallen en zelf niets doe
      Dan gaat de castbalk van Tardy bij een klap van de leeuw terug, zichtbaar als ik Tardy selecteer
      En duurt een Fireball van Tardy langer dan toen de leeuw nog niet bij Tardy was
      En maakt Tardy tussen de klappen door nog steeds casts af

    @TC-6.469 @auto @companion
    Scenario: Een veel sterkere vijand verplettert een companion
      Gegeven "Minder" op tester29 staat in Alterac Mountains bij een eenzame Hulking Mountain Lion van level 33 en roept "Punchbag" van level 28 op als companion
      Als ik Punchbag de leeuw laat aanvallen en zelf niets doe
      Dan toont het gevechtslogboek bij veel klappen van de leeuw op Punchbag dat het een crushing blow is
      En doen die ongeveer anderhalf keer zoveel schade als een gewone klap
      En zijn veel klappen van Punchbag op de leeuw glancing blows, met minder schade

  Regel: Een companion betaalt de prijs van zijn eigen spells

    @TC-6.471 @auto
    Scenario: Shadow Word: Death kost de priest zelf health
      Gegeven "Witness" op tester29 staat in Theramore naast een Theramore Combat Dummy en roept "Payback" op als companion
      Als ik Payback de pop laat aanvallen
      Dan verliest Payback een seconde na elke Shadow Word: Death evenveel health als de pop, zichtbaar op het portret
      En gebruikt Payback de spell niet meer uit zichzelf als de health onder de helft komt
      En gaat Payback er niet aan dood

  Regel: Vijanden zien niet door muren

    @TC-6.472 @auto
    Scenario: VanCleef merkt je achter zijn hut niet op
      Gegeven "Stowaway" op tester29 staat op het schip in de Deadmines, achter de hut van Edwin VanCleef
      Als ik een kwart minuut stil blijf staan
      Dan valt niemand aan
      Als ik om de hut heen naar de open voorkant loop
      Dan vallen VanCleef en zijn wachters aan
      Als ik langs de zijkant terugloop tot achter de hut
      Dan komen ze mee om de hoek, zonder te blijven steken
      En lopen ze om de muur heen, niet erdoor, en zakken ze niet in het dek

    @TC-6.473 @auto
    Scenario: Spells en schoten gaan niet door een muur
      Gegeven "Blindside" op tester34 staat op het schip in de Deadmines, achter de hut van Edwin VanCleef
      Als ik "/target Edwin VanCleef" typ en Fireball gebruik
      Dan verschijnt de melding dat het doelwit niet in zicht is, zonder castbalk
      En blijft VanCleef staan
      Als ik hetzelfde met mijn toverstok probeer
      Dan verschijnt dezelfde melding
      Als ik om de hut heen loop en VanCleef zie
      Dan lukt Fireball wel

    @TC-6.474 @auto
    Scenario: Vijanden in een grot lopen over de grond
      Gegeven "Caver" op tester34 staat in de grot van de Burning Blade in Valley of Trials
      Als ik een paar Vile Familiars laat aanvallen en door de gangen en over de hellingen wegloop
      Dan volgen ze over de bodem, zonder te zweven of erin te zakken
      En lopen ze niet door een wand
      En blijft er geen steken voordat ze de achtervolging opgeven

    @TC-6.476 @auto
    Scenario: Een companion verschijnt niet achter een muur
      Gegeven "Cornered" op tester34 staat in Goldshire en gaat met de rug tegen de buitenmuur van een gebouw staan
      Als ik "Nurse" oproep als companion
      Dan staat Nurse aan mijn kant van de muur
      Als ik op een open plek sta en Nurse opnieuw oproep
      Dan staat Nurse schuin achter me

    @TC-6.477 @auto
    Scenario: Twee healers genezen niet dezelfde lichte wond
      Gegeven "Wounded" op tester34 heeft "Nurse" en "Medica" als companions opgeroepen en geeft beide de rol dps
      Als ik met Life Tap een vijfde van mijn health weggeef en beide de rol healer geef
      Dan begint maar één van beiden aan een heal
      En houdt de ander haar mana
      Als ik op dezelfde manier onder de helft van mijn health kom
      Dan genezen ze me allebei

    @TC-6.479 @auto
    Scenario: Twee healers verdelen het werk
      Gegeven "Wounded" op tester34 roept "Nurse" en "Medica" op en geeft beide de rol healer
      Als ik drie kwart minuut lang met Life Tap steeds health weggeef
      Dan genezen Nurse en Medica me om beurten
      En doen ze allebei ongeveer de helft van de heals

  Regel: Companions helpen bij een ritueel

    @TC-6.412 @auto @companion
    Scenario: Ritual of Souls met twee companions
      Gegeven "Ritualist" op tester26 staat in Theramore met "Acolyte" en "Chanter" als companions
      Als ik Ritual of Souls gebruik en stil blijf staan
      Dan loopt er een balk
      En doen beide companions vanzelf mee, zodat de balk na enkele seconden stopt en niet pas als hij leeg is

    @TC-6.412b @handmatig @companion
    Scenario: De Soulwell geeft een healthstone
      Gegeven "Ritualist" op tester26 heeft met "Acolyte" en "Chanter" Ritual of Souls gedaan
      Dan staat er een Soulwell en is het portaal weg
      Als ik op de Soulwell klik
      Dan krijg ik een Master Healthstone, en bij een tweede klik geen tweede

    @TC-6.413 @auto @companion
    Scenario: Ritual of Refreshment met twee companions
      Gegeven "Tablemage" op tester26 staat in Theramore met "Acolyte" en "Chanter" als companions
      Als ik Ritual of Refreshment gebruik en stil blijf staan
      Dan loopt er een balk
      En doen beide companions vanzelf mee, zodat de balk na enkele seconden stopt en niet pas als hij leeg is

    @TC-6.413b @handmatig @companion
    Scenario: De tafel geeft biscuits
      Gegeven "Tablemage" op tester26 heeft met "Acolyte" en "Chanter" Ritual of Refreshment gedaan
      Dan staat er een tafel
      En geeft een klik op de tafel twintig Conjured Manna Biscuits

    @TC-6.414 @auto @companion
    Scenario: Ritual of Summoning haalt een vriend op
      Gegeven "Ritualist" op tester26 staat in Theramore met "Acolyte" en "Chanter" als companions
      En "Commoner" op tester21 zit in mijn groep en staat in Goldshire, in een tweede client
      Als ik Commoner selecteer, Ritual of Summoning gebruik en stil blijf staan
      Dan krijgt Commoner de vraag of hij opgeroepen wil worden
      En is hij na Accept in Theramore

  Regel: Een raid heeft plaats voor meer dan vijf

    @TC-6.415 @auto
    Scenario: Alleen een raid van tien vormen
      Gegeven "Raidlead" op tester30 staat in Theramore met vier companions
      Als ik via het rechtermuismenu van een portret Form raid kies
      En ik nog vijf companions oproep
      Dan staan er negen portretten in twee rijen
      En vallen alle negen de oefenpop aan als ik die aanval
      Als ik End raid kies
      Dan blijven de vier companions van de eerste rij over

    @TC-6.416 @auto
    Scenario: Een aura bereikt alleen de eigen party
      Gegeven "Raidlead" op tester30 is in een raid met negen companions
      Als ik Devotion Aura gebruik
      Dan hebben de vier companions van de eerste rij de buff
      En hebben de vijf van de tweede rij hem niet

    @TC-6.417 @auto
    Scenario: Een bewaarde raid komt terug
      Gegeven "Raidlead" op tester30 is in een raid met negen companions
      Als ik Save party kies, daarna Dismiss all, en in de lijst Summon party
      Dan zijn alle negen companions terug

    @TC-6.418 @auto
    Scenario: Een raid met een tweede speler
      Gegeven "Raidlead" op tester30 zit in een groep met een tweede speler
      Als ik de groep omzet in een raid
      Dan kan ik de tweede speler naar groep 2 slepen
      En ziet de tweede speler mijn bericht met /raid en mijn waarschuwing met /rw
      En meldt een ready check wie klaar is

    @TC-6.419 @handmatig
    Scenario: Wie een raid verlaat, vertrekt alleen
      Gegeven "Raidlead" op tester30 zit in een raid met twee andere spelers
      Als ik de raid verlaat
      Dan blijven de andere twee bij elkaar en leidt een van hen de raid

  Regel: Een groep deelt de buit

    @TC-6.436 @handmatig
    Scenario: Loten om een groen voorwerp
      Gegeven "Raidlead" op tester30 zit in een groep met een tweede speler
      Als een van beiden een vijand opent die een groen voorwerp heeft
      Dan vraagt het spel beide spelers om need, greed of pass
      Als de een need kiest en de ander greed
      Dan staat in de chat wie wint met welk getal
      En heeft de winnaar het voorwerp in de tas

    @TC-6.437 @handmatig
    Scenario: Om de beurt plunderen en geld delen
      Gegeven "Raidlead" op tester30 zit in een groep met een tweede speler
      Als wij samen enkele vijanden verslaan
      Dan glinstert elke volgende vijand voor de andere speler
      En krijgen beide spelers de helft van het geld
    @TC-6.438 @handmatig @companion
    Scenario: Een companion blijft staan voor Cannibalize
      Gegeven een ander personage op tester28 heeft "Gravebite" als companion, die niet op volle health is
      En er ligt een dode humanoid of undead bij de companion
      Als ik buiten gevecht op Cannibalize op de balk van de companion klik en wegloop
      Dan blijft de companion tien seconden bij het lijk staan en komt er elke 2 seconden health bij
      En loopt hij daarna weer mee

    @TC-6.439 @auto
    Scenario: Blessing of Sacrifice doet pijn bij de paladin
      Gegeven paladin "Martyr" op tester32 met Blessing of Sacrifice en "Consoler" als companion
      Als ik Blessing of Sacrifice op de companion zet en een vijand de companion slaat
      Dan daalt mijn health bij elke klap en staat de schade in mijn gevechtslog
      Als ik daarna Divine Shield gebruik
      Dan daalt mijn health niet meer

  Regel: Een trainer leert alles wat bij een spell hoort

    @TC-6.466 @auto @zonder-klik
    Scenario: Een paladin leert Seal of Righteousness verder
      Gegeven "Unschooled" op tester29 staat voor Lord Grayson Shadowbreaker in Stormwind
      En hij kent alleen Seal of Righteousness en Holy Light
      Als ik zijn trainervenster open
      Dan is Judgement groen en is Seal of Righteousness van level 10 rood
      Als ik Judgement leer
      Dan staat er nog steeds één Seal of Righteousness in mijn spreukenboek en werkt de knop op mijn balk
      En is Seal of Righteousness van level 10 nu groen
      Als ik die leer
      Dan wordt ook die van level 18 groen en kan ik hem leren
      En blijft alles na uitloggen en inloggen staan

    @TC-6.467 @auto @zonder-klik
    Scenario: Een leerling wordt gezel in zijn beroep
      Gegeven "Pitworker" op tester29 staat voor Gelman Stonehand in Stormwind, met Mining op 60 van 75
      Als ik Journeyman Miner leer
      Dan staat Mining in mijn vaardigheden op 60 van 150
      En is Journeyman Miner grijs in het trainervenster
      En blijft dat na uitloggen en inloggen zo

    @TC-6.467b @handmatig
    Scenario: Een leerling wordt gezel in Herbalism en Leatherworking
      Gegeven "Pitworker" op tester29 staat in Stormwind, met Herbalism en Leatherworking op 60 van 75
      Als ik bij Tannysa en Simon Tanner de rang Journeyman leer
      Dan staan ook die op 60 van 150
      En blijft dat na uitloggen en inloggen zo

  Regel: Een NPC die loopt, staat stil voor wie met hem praat

    @TC-6.480 @handmatig
    Scenario: Kira Songshine blijft staan zolang haar winkel open is
      Gegeven de add-on "Npc Farewell" staat aan
      En "Loiterer" op tester34 staat in Goldshire bij Kira Songshine, die een ronde loopt
      Als ik haar aanspreek terwijl ze loopt
      Dan blijft ze staan en kijkt ze mij aan
      En opent haar winkel, die na dertig seconden nog open is
      Als ik het venster sluit en blijf staan
      Dan loopt ze binnen een paar seconden verder
      Als ik haar weer aanspreek en met het venster open wegloop
      Dan sluit het venster en loopt ze verder

    @TC-6.484 @handmatig
    Scenario: Een companion-druïde wordt een beer en vecht als tank
      Gegeven "Beastfriend" op tester35 heeft "Bruin" als companion opgeroepen
      Als ik op de balk van Bruin op Bear Form klik
      Dan zie ik een beer zonder staf, met een balk voor rage en meer health
      Als ik de Starving Mountain Lion aanval en Bruin op dat doelwit stuur
      Dan slaat de beer met zijn klauwen, loopt zijn rage op en gebruikt hij Growl en Maul
      En valt de leeuw Bruin aan
      Als ik na het gevecht nog een keer op Bear Form klik
      Dan zie ik Bruin weer als night elf, met zijn staf en een balk voor mana

    @TC-6.485 @handmatig
    Scenario: Een beer heelt niet uit zichzelf, maar wel op bevel
      Gegeven "Bruin" is een beer en "Beastfriend" is gewond
      Dan blijft Bruin een beer en heelt hij niet
      Als ik op de balk van Bruin op Healing Touch klik
      Dan wordt Bruin weer een night elf en heelt hij mij
      Als ik daarna op Growl klik
      Dan verschijnt de melding dat dit een andere vorm vraagt

    @TC-6.486 @handmatig
    Scenario: Een companion leert vechten door te vechten
      Gegeven "Beastfriend" heeft "Greenhorn" opgeroepen, die Unarmed en Defense 1 heeft
      Als ik Greenhorn een Starving Mountain Lion laat verslaan
      En ik uitlog en met Greenhorn zelf inlog
      Dan staan Unarmed en Defense in het skillvenster hoger dan 1

    @TC-6.487 @auto
    Scenario: Een buff op spirit versnelt het herstel van mana
      Gegeven "Wellspring" op tester35 heeft met Flash Heal een deel van haar mana verbruikt en is niet in gevecht
      Als ik na vijf seconden kijk hoeveel mana er per twee seconden bijkomt
      En daarna Divine Spirit op mezelf gebruik en weer vijf seconden wacht
      Dan komt er merkbaar meer mana per twee seconden bij
      Als ik de Theramore Combat Dummy met mijn wapen aanval en geen spell gebruik
      Dan komt er in dat gevecht evenveel mana bij als daarbuiten

    @TC-6.487b @handmatig
    Scenario: Het karakterscherm toont dat er meer mana bijkomt
      Gegeven "Wellspring" op tester35 heeft het karakterscherm open op Spell
      Als ik Divine Spirit op mezelf gebruik
      Dan is Mana Regen op het karakterscherm gestegen

    @TC-6.488 @auto
    Scenario: Frenzied Regeneration zet rage om in health
      Gegeven "Shifter" op tester12 staat bij een Theramore Combat Dummy
      En ik heb het vest, de beenstukken en de laarzen van Heavy Clefthoof uit- en weer aangetrokken, zodat ruim duizend health ontbreekt
      Als ik meteen Dire Bear Form gebruik en de dummy aanval tot ik minstens 50 rage heb
      Dan blijft mijn health in dat gevecht gelijk
      Als ik Frenzied Regeneration uit het spreukenboek gebruik en blijf slaan
      Dan daalt mijn rage elke seconde met hooguit 10
      En stijgt mijn health elke seconde, met een groen getal, tot de rage op is, de tien seconden om zijn of mijn health vol is

    @TC-6.490 @handmatig
    Scenario: Healers blijven achter als ik de aanval open
      Gegeven "Penitent" op tester33 staat in de kapel, 16 yard van Mograine, met "Verger", "Almoner", "Chaplain" en "Sexton" als companions
      En Almoner, Chaplain en Sexton hebben de rol Healer en alleen heals op hun balk
      Als ik Scarlet Commander Mograine selecteer, op toets 1 druk en naar hem toe loop
      Dan loopt Verger mee en slaat hij
      En blijven de drie healers achter, slaan ze niet en helen ze mij als ik gewond ben
      En staat een healer die niet zelf wordt aangevallen nooit langer dan een paar seconden binnen 10 yard van Mograine

    @TC-6.490b @handmatig
    Scenario: Een healer die ik zelf op een vijand stuur, gaat wel
      Gegeven "Penitent" op tester33 vecht in de kapel tegen Mograine, zoals in TC-6.490
      Als ik Almoner met de knop Attack op Mograine stuur
      Dan loopt alleen Almoner naar hem toe en slaat hij

    @TC-6.494 @auto
    Scenario: Een healer die wordt aangevallen, zoekt de tank op
      Gegeven "Penitent" op tester33 staat in de kapel, met "Deacon", "Almoner", "Sexton" en "Verger" als companions
      En Deacon, Almoner en Sexton hebben de rol Healer, en Deacon heeft Fade met autocast aan op zijn balk
      Als ik Scarlet Commander Mograine aanval en de meeste vijanden mij slaan
      En een vijand op Deacon af gaat
      Dan gebruikt Deacon eerst Fade
      En loopt Deacon, als de vijand hem blijft volgen, naar een plek op ongeveer 10 tot 14 yard van mij, buiten bereik van de andere vijanden
      En blijft hij daar staan zolang de plek veilig is, zonder heen en weer te lopen
      En geeft hij dan alleen korte heals, tenzij iemand bijna dood is
      Als ik Deacon Stay geef en hij wordt aangevallen
      Dan blijft hij staan waar hij staat

    @TC-6.495 @auto
    Scenario: Een tankende companion haalt een vijand van de healer af
      Gegeven "Penitent" op tester33 staat in de kapel, met "Beadle", "Deacon", "Almoner" en "Sexton" als companions
      En Beadle heeft de rol Tank en Taunt met autocast aan op zijn balk, en de andere drie hebben de rol Healer
      Als ik Scarlet Commander Mograine aanval
      En een vijand binnen 20 yard van Beadle een healer aanvalt
      Dan gebruikt Beadle Taunt op die vijand, en die gaat Beadle slaan
      En gebruikt Beadle Taunt niet op een vijand die hem al slaat
      En gaat hij daarna verder met de vijand die ik aanval

    @TC-6.496 @auto
    Scenario: Na Fade komt mijn dreiging terug
      Gegeven "Fadeaway" op tester35 staat bij een Theramore Combat Dummy
      Als ik Shadow Word: Pain op de dummy gebruik, tot hij uitgewerkt is wacht en ".threat" typ
      Dan zie ik mijn dreiging op de dummy
      Als ik Fade gebruik en meteen ".threat" typ
      Dan is dat getal 1500 lager, of nul als het lager was dan 1500
      Als Fade na tien seconden afloopt en ik ".threat" typ
      Dan is mijn dreiging weer even hoog als voor Fade

  Regel: Wat van eigenaar wisselt, blijft bij de nieuwe eigenaar

    @TC-6.376 @handmatig
    Scenario: Een ruil met een companion overleeft een herstart
      Gegeven twee eigen personages van hetzelfde account, want de testaccounts worden bij een herstart ververst
      En het ene personage heeft het andere als companion opgeroepen en een voorwerp en 1 silver aan hem gegeven
      Als ik uitlog, de worldserver herstart en met beide personages inlog
      Dan hebben het voorwerp en de silver de companion als eigenaar
      En heeft het eerste personage ze niet meer

    @TC-6.515 @handmatig
    Scenario: Een rembourspakket komt terug als de ontvanger is verwijderd
      Gegeven twee eigen personages van hetzelfde account, waarvan het tweede weg mag
      En het eerste heeft het tweede een voorwerp onder rembours gestuurd, voor 1 silver
      Als ik het tweede personage verwijder en na een uur met het eerste de brievenbus open
      Dan ligt het pakket daar, zonder rembours en als teruggestuurd
      En toont de client een afzender of een lege naam, zonder fout of crash
      En kost het voorwerp eruit halen niets

    @TC-6.516 @auto
    Scenario: Voorwerpen uit de eigen tabellen zien er nog hetzelfde uit
      Gegeven een wereld die in world.log "items from the content database" meldt
      En personage "Appraiser" op tester45 met Gorehowl, Onslaught Battle-Helm, Medallion of the Alliance en The Story of Morgan Ladimore in zijn tassen
      Als ik de tooltips van de bijl, de helm en het medaillon bekijk
      Dan staan schade, pantser, stats en duurzaamheid er zoals in de database
      En noemt de helm "Classes: Warrior" en een meta en een red socket, en het medaillon "Races: Human" en de andere vier
      En staat bij de bijl, die voor iedereen is, geen regel "Classes:" of "Races:"
      En lees ik in het boek alle negen bladzijden en blader ik terug naar de eerste

    @TC-6.545 @auto
    Scenario: Een wapen uit de eigen tabellen aantrekken en een elixer drinken
      Gegeven personage "Appraiser" op tester45 met Gorehowl en twee keer Elixir of Major Strength
      Als ik de bijl aantrek
      Dan heb ik hem in de hand en 49 strength meer
      Als ik een elixer drink
      Dan heb ik nog 35 strength meer en is er één elixer over

    @TC-6.377 @auto
    Scenario: Uitloggen houdt de wereld niet op
      Gegeven TickMetrics = 1 en ik ben ingelogd met "Defender" op tester9, met veel spells en voorwerpen
      Als ik vijf keer uitlog en weer inlog
      Dan kloppen plek, geld en voorwerpen steeds
      En staat in world.log geen trage tick waarin save.flush.one de meeste tijd kost
      En meldt world.log geen verloren opslag

    @TC-6.491 @auto
    Scenario: De wereld staat niet stil als iemand ergens voor het eerst komt
      Gegeven de worldserver is net gestart, met TickMetrics = 1
      En ik vecht met "Defender" op tester9 tegen een Combat Dummy in Theramore
      Als een tweede client inlogt met "Horizon" op tester23, op Shimmering Flats, waar sinds de start niemand was
      Dan slaat "Defender" door zonder te haperen
      En komt "Horizon" binnen na hooguit vijf seconden wachten op de bestanden
      Als "Horizon" met een paard 700 yard naar het noorden rijdt
      Dan staat hij onderweg nergens stil
      En staat in world.log bij "Building files" de tijd per groep tegels en de thread building-files
      En staat er geen trage tick bij creatures, sessions of companionAi en geen regel met "itself had to wait"

  Regel: Voorkeuren van de speler blijven bewaard

    @TC-6.409 @auto
    Scenario: Uitgezette tutorialtips blijven uit
      Gegeven ik heb als "Firstbow" op tester8 "/run ResetTutorials()" getypt en opnieuw ingelogd, en er kwam een tutorialtip
      Als ik "/run ClearTutorials()" typ, uitlog, de client sluit en opnieuw inlog
      Dan verschijnt er geen tutorialtip
      En staat er in world.log geen regel met "saveTutorials"

    @TC-6.410 @handmatig
    Scenario: De gekozen reputatie blijft op de ervaringsbalk staan
      Gegeven ik heb met een eigen personage bij een reputatie "Show as Experience Bar" aangevinkt
      Als ik uitlog, de worldserver herstart en weer inlog
      Dan staat dezelfde reputatie op de balk

    @TC-6.411 @handmatig
    Scenario: Heroic blijft gekozen na een herstart
      Gegeven ik heb met een eigen personage buiten een dungeon via een rechtsklik op mijn portret Heroic gekozen
      Als ik uitlog, de worldserver herstart en weer inlog
      Dan staat in het menu van mijn portret nog steeds Heroic aangevinkt
      En kom ik in Hellfire Ramparts in de heroic versie

  Regel: Een crash kost hooguit anderhalve minuut

    @TC-6.400 @handmatig
    Scenario: Voortgang van speler en companion overleeft een crash
      Gegeven twee eigen personages van hetzelfde account, het ene als companion bij het andere
      En ik heb een vijand gedood, buit opgepakt en daarna twee minuten gewacht
      Als het proces van de worldserver hard wordt gestopt en opnieuw gestart
      Dan hebben beide personages na het inloggen hun XP, geld en voorwerpen nog
      En staat er geen voorwerp dubbel

  Regel: Een andere speler verstoort de wereld niet

    @TC-6.78 @auto
    Scenario: De wereld loopt door na het vertrek van een speler
      Gegeven een warrior gebruikt Intercept en logt daarna uit
      Als ik met een ander personage op dezelfde plek inlog en rondloop
      Dan bewegen en vechten de vijanden zonder haperen
      En staat er geen afgebroken tick in het log van de server

  Regel: Een dungeon of raid weigert niemand om level of groep

    @TC-8.1 @auto
    Scenario: Alleen en op level 8 een raid in
      Gegeven "Daredevil" op tester10 is level 8, heeft geen groep en staat voor het portaal van de Ruins of Ahn'Qiraj
      Als ik door het portaal loop
      Dan laden de Ruins of Ahn'Qiraj
      En komt er geen melding over mijn level of een raidgroep
      En word ik er na een minuut niet uitgezet

    @TC-8.2 @auto
    Scenario: Heroic kiezen onder level 70
      Gegeven ik sta met "Daredevil" buiten een dungeon
      Als ik "/script SetDungeonDifficulty(2)" typ
      Dan meldt de chat dat de moeilijkheid Heroic is

  Regel: Iedereen rijdt vanaf level 1 op een pony, zonder training

    @TC-6.430 @auto
    Scenario: Op level 1 op een pony rijden
      Gegeven "Donkeyrider" op tester23 is level 1 en staat buiten in Goldshire
      Als ik op Travel Pony op de actiebalk klik en 3 seconden stilsta
      Dan zit ik op een pony en ben ik van top tot teen te zien
      En loop ik 30 procent sneller dan te voet
      En staat Travel Pony in het spreukenboek en als buff, beide met naam
      Als ik "/dismount" typ
      Dan sta ik weer op de grond en loop ik zo snel als eerst

    @TC-6.527 @handmatig
    Scenario: De pony is een klein bruin paard
      Gegeven "Wayfarer" op tester23 staat ten noorden van Goldshire met "Outrider" als companion
      Als ik op Travel Pony klik en 3 seconden stilsta
      Dan zitten de companion en ik allebei op een bruine pony met een zadel, kleiner dan een gewoon paard
      En zijn wij zelf even groot als te voet

    @TC-6.431 @auto
    Scenario: Een gewoon paard blijft sneller
      Gegeven "Horserider" op tester23 is level 30 en heeft een Brown Horse Bridle in de tas
      Als ik eerst op de pony rijd en daarna op het paard
      Dan is de pony 30 procent en het paard 60 procent sneller dan te voet

    @TC-6.432 @handmatig
    Scenario: De pony uitzetten
      Gegeven het vinkje voor de travel pony op het tabblad Settings van de launcher staat uit
      En de worldserver is opnieuw gestart
      Als ik inlog met "Donkeyrider"
      Dan staat Travel Pony niet meer in het spreukenboek en niet op de actiebalk
      Als ik het vinkje weer aanzet en de worldserver opnieuw start
      Dan staat Travel Pony weer in het spreukenboek

    @TC-6.451 @auto
    Scenario: De pony blijft tot ik zelf afstijg
      Gegeven "Donkeyrider" op tester23 staat buiten in Goldshire
      Als ik op Travel Pony klik en daarna 2 minuten niets doe
      Dan zit ik nog op de pony
      Als ik daarna 2 minuten rondrijd
      Dan zit ik nog op de pony
      Als ik "/dismount" typ
      Dan sta ik op de grond

    @TC-6.452 @auto
    Scenario: Een companion rijdt mee
      Gegeven "Wayfarer" op tester23 staat ten noorden van Goldshire met "Outrider" als companion
      Als ik op Travel Pony klik en 3 seconden stilsta
      Dan zit ook de companion op een pony
      En blijft hij bij me als ik 20 seconden rijd
      Als ik "/dismount" typ
      Dan staat ook de companion op de grond

    @TC-6.453 @auto
    Scenario: Een companion vecht te voet
      Gegeven ik rijd als "Wayfarer" op de pony met "Outrider" als companion
      Als een vijand ons aanvalt
      Dan stijgt de companion af en vecht hij, terwijl ik blijf zitten
      En zit hij na het gevecht weer op een pony

    @TC-6.454 @handmatig
    Scenario: Companions zijn mee na een flight path
      Gegeven "Hearther" op tester25 staat in Sentinel Hill met "Voyager" als companion
      Als ik bij Thor, de flight master, naar Stormwind vlieg
      Dan staat de companion bij de landing naast mij
      En volgt hij mij als ik wegloop

    @TC-6.455 @handmatig
    Scenario: Uitloggen tijdens een flight path
      Gegeven ik vlieg als "Hearther" van Stormwind naar Sentinel Hill met "Voyager" als companion
      Als ik onderweg uitlog en daarna inlog met "Voyager"
      Dan staat "Voyager" bij de flight master van Sentinel Hill

  Regel: Bewuste afwijkingen van 2.4.3 hebben elk een vinkje in de launcher

    @TC-6.445 @auto @zonder-klik
    Scenario: Een derde beroep leren
      Gegeven "Threetrades" op tester31 kent Blacksmithing en Leatherworking en staat bij Lilyssia Nightbreeze in Stormwind
      Als ik Alchemy (Apprentice) koop
      Dan is de knop Train niet grijs en vraagt de client niet om een bevestiging
      En staat Alchemy naast de andere twee in mijn vaardigheden

    @TC-6.446 @auto @zonder-klik
    Scenario: Een smid leert iets bij een armorsmithtrainer
      Gegeven "Smithling" op tester31 is smid met vaardigheid 230 en staat bij Grumnus Steelshaper in Ironforge
      Als ik een gesprek met hem open en Truesilver Gauntlets kies
      Dan is de knop Train niet grijs
      En is Truesilver Gauntlets na het kopen grijs en ben ik kwijt wat het venster vroeg
      En blijft Truesilver Breastplate, voor vaardigheid 245, buiten bereik

    @TC-6.447 @handmatig
    Scenario: De vinkjes staan aan
      Als ik in de launcher het tabblad Settings open
      Dan staan onder "Different from 2.4.3" elf vinkjes, elk leesbaar
      En staan de eerste negen aan zonder dat ik iets heb ingesteld
      Als ik er een uitzet en de launcher opnieuw open
      Dan staat dat vinkje nog uit

    @TC-6.448 @handmatig
    Scenario: Met de limiet op beroepen aan
      Gegeven het vinkje "No limit on primary professions" staat uit en de worldserver is opnieuw gestart
      Als "Threetrades" op tester31 bij Lilyssia Nightbreeze de training opent
      Dan staat Alchemy (Apprentice) in het rood en is Train grijs
      Als ik Leatherworking afleer en de training opnieuw open
      Dan kan ik Alchemy leren, na een bevestiging

    @TC-6.449 @handmatig
    Scenario: Een zegel dat na Judgement verdwijnt
      Gegeven het vinkje "A seal stays after Judgement" staat uit en de worldserver is opnieuw gestart
      En "Sealspender" op tester31 staat bij een oefenpop
      Als ik Seal of Righteousness en daarna Judgement gebruik
      Dan doet Judgement schade en verdwijnt het icoon van het zegel
      En is Judgement grijs totdat ik een nieuw zegel gebruik

    @TC-6.450 @handmatig
    Scenario: Quests met een minimumlevel
      Gegeven het vinkje "Quests without a minimum level" staat uit en de worldserver is opnieuw gestart
      Als "Lowling" op tester31, level 1, naar Marshal Dughan in Goldshire kijkt
      Dan heeft hij een grijs uitroepteken en biedt hij geen quest aan
      Als ik het vinkje weer aanzet en de worldserver opnieuw start
      Dan heeft hij een geel uitroepteken en kan ik The Fargodeep Mine aannemen

    @TC-6.456 @auto @zonder-klik
    Scenario: Alle flight paths meteen bekend
      Gegeven "Fledgling" op tester31, level 1, staat bij Dungar Longdrink in Stormwind
      Als ik hem voor het eerst aanspreek en de kaart met flight paths open
      Dan toont de kaart alle flight paths van de Alliance op de Eastern Kingdoms, ook Booty Bay en Light's Hope Chapel
      En staat er geen punt van de Horde of zonder naam tussen
      Als ik naar Light's Hope Chapel vlieg
      Dan kom ik daar aan en betaal ik de prijs die de kaart toonde

    @TC-6.457 @handmatig
    Scenario: Zelf ontdekte flight paths, ook na opnieuw inloggen
      Gegeven het vinkje "All flight paths known" staat uit en de worldserver is opnieuw gestart
      Als "Wayfinder" op tester31 Thor op Sentinel Hill voor het eerst aanspreekt
      Dan meldt de client een nieuw flight path en komt er geen kaart
      Als ik uitlog, weer inlog en Thor aanspreek
      Dan toont de kaart alleen Sentinel Hill en Stormwind

    @TC-6.458 @auto @zonder-klik
    Scenario: Een flight master van de andere factie
      Gegeven "Defector" op tester31, een human, staat bij Doras in Orgrimmar en de facties zijn neutraal
      Als ik zijn kaart met flight paths wil openen
      Dan staat in de chat "Doras only flies for the Horde." en komt er geen kaart

    @TC-6.459 @auto @zonder-klik
    Scenario: Opstijgen in Area 52 als Horde
      Gegeven "Goblinfare" op tester31, een orc, staat bij Krexcil in Area 52
      Als ik zijn kaart met flight paths open
      Dan sta ik op de kaart bij Area 52 en kan ik naar Shattrath vliegen

    @TC-6.460 @auto
    Scenario: Rennen op de normale snelheid, in en buiten gevecht
      Gegeven "Stroller" op tester31 staat ten noorden van Goldshire
      Als ik een halve minuut rechtdoor ren
      Dan ren ik op de volle snelheid van 2.4.3, en springt mijn personage nooit terug
      Als ik een vijand aanval
      Dan ren ik in het gevecht en erna op dezelfde snelheid

    @TC-6.461 @auto
    Scenario: Wat voor reizen bedoeld is, houdt zijn snelheid
      Gegeven "Strider" op tester31, een hunter, staat ten noorden van Goldshire
      Als ik Aspect of the Cheetah aanzet
      Dan ren ik sneller dan een personage zonder deze instelling
      Als ik de pony oproep
      Dan rijd ik op dezelfde snelheid als voorheen

    @TC-6.462 @auto
    Scenario: Companions en de eigen pet houden de pas erin
      Gegeven "Rambler" op tester23, een warlock, heeft de eigen imp en "Outrider" als companion bij zich
      Als ik een halve minuut heen en weer ren
      Dan blijven beide naast of vlak achter mij, zonder telkens vooruit te schieten en te wachten

    @TC-6.470 @handmatig
    Scenario: Companions en de eigen pet zwemmen even snel mee
      Gegeven "Rambler" op tester23 heeft de eigen imp en "Outrider" als companion bij zich
      Als ik bij Crystal Lake een halve minuut rechtdoor zwem
      Dan zwemmen beide naast of vlak achter mij, zonder telkens vooruit te schieten en te wachten

    @TC-6.463 @handmatig
    Scenario: Het vinkje voor rustiger rennen uit
      Gegeven het vinkje "Custom running speed" staat uit en de worldserver is opnieuw gestart
      Als ik met "Stroller" op tester31 ten noorden van Goldshire ren
      Dan ren ik op de volle snelheid van 2.4.3

    @TC-6.481 @handmatig
    Scenario: Loop- en rensnelheid instellen in de launcher
      Als ik in de launcher het tabblad Settings open
      Dan staan er twee velden: lopen op 2.50 en rennen op 7.00
      Als ik lopen op 4.00 zet en rennen op 6.00, en de launcher opnieuw open
      Dan staan die waarden er nog
      Als ik het vinkje "Custom running speed" uitzet
      Dan is het veld voor rennen grijs en dat voor lopen niet

    @TC-6.482 @handmatig
    Scenario: Lopen en rennen op de ingestelde snelheid
      Gegeven lopen staat op 4.00 en rennen op 6.00, en de worldserver is opnieuw gestart
      Als ik met "Stroller" op tester31 ten noorden van Goldshire loop
      Dan gaat dat duidelijk sneller dan gewoon lopen, met de loopanimatie, en springt mijn personage nooit terug
      Als ik ren
      Dan gaat dat sneller dan lopen, en in een gevecht net zo snel

    @TC-6.483 @handmatig
    Scenario: Companions en de eigen pet lopen mee op de ingestelde snelheid
      Gegeven lopen staat op 4.00 en de worldserver is opnieuw gestart
      En "Rambler" op tester23 heeft de eigen imp en "Outrider" als companion bij zich
      Als ik een halve minuut rechtdoor loop
      Dan lopen beide naast of vlak achter mij, zonder te rennen en zonder telkens te wachten

  Regel: Wie op lopen staat, rent in gevecht vanzelf

    @TC-6.497 @auto
    Scenario: Lopen, rennen in het gevecht en weer lopen
      Gegeven "Stroller" op tester31 staat ten noorden van Goldshire op lopen
      Als ik in gevecht raak met de Defias Cutpurse
      Dan ren ik vanzelf op de normale snelheid
      Als het gevecht voorbij is
      Dan loop ik weer

    @TC-6.498 @auto
    Scenario: Het vinkje in het spel
      Gegeven "Ambler" op tester35 staat ten noorden van Goldshire op lopen
      Als ik bij Interface Options, AddOns, "Run in Combat" het vinkje uitzet en een vijand aanval
      Dan blijf ik lopen
      Als ik het vinkje weer aanzet, W ingedrukt houd en zo een vijand tegenkom
      Dan ga ik onder het lopen over op rennen, zonder te stoppen of terug te springen
      Als ik uitlog en weer inlog
      Dan staat het vinkje zoals ik het achterliet

    @TC-6.499 @handmatig
    Scenario: Het vinkje in de launcher
      Gegeven in de launcher staat "A walking character runs in combat" uit en de worldserver is opnieuw gestart
      Als ik met "Stroller" op tester31 lopend een vijand aanval
      Dan blijf ik lopen
      En is het vinkje bij Interface Options, AddOns, "Run in Combat" grijs

  Regel: Rennen ziet eruit als rennen, ook met een hoge loopsnelheid

    @TC-6.529 @auto
    Scenario: Een trinket werkt ook als iedereen alles mag dragen
      Gegeven FreeEquipment.Enable staat op 1 en ik draag een trinket met "Use:"
      Als ik het trinket gebruik
      Dan werkt het, zonder "You do not have the required proficiency for that item."

    @TC-6.521 @handmatig
    Scenario: De renanimatie bij rennen en de loopanimatie bij lopen
      Gegeven in de launcher staat lopen op 4.50 en rennen op 7.00 en de worldserver is opnieuw gestart
      Als ik met "Rambler" op tester23 en "Outrider" als companion ren
      Dan zie ik bij beiden de gewone renanimatie
      Als ik op lopen overschakel
      Dan zie ik bij beiden de loopanimatie
      Als ik lopend een vijand aanval
      Dan ga ik over op de renanimatie

  Regel: Companions reizen mee met de Hearthstone van hun baas

    @TC-6.433 @auto
    Scenario: Hearthstone op hetzelfde continent
      Gegeven "Hearther" op tester25 staat op Sentinel Hill met "Porter" en "Pathmate" als companions
      En "Porter" staat op Stay, buiten zicht
      Als ik de Hearthstone gebruik
      Dan sta ik in Northshire Abbey en staan beide companions daar bij mij
      En staat "Porter" nog op Stay en volgt "Pathmate" mij

    @TC-6.434 @auto
    Scenario: Hearthstone naar een ander continent
      Gegeven "Voyager" op tester25 staat in Theramore met "Porter" en "Pathmate" als companions
      Als ik de Hearthstone gebruik en het laadscherm voorbij is
      Dan sta ik in Northshire Abbey en staan beide companions daar bij mij
      En werken de petbalk en de portretten van de companions
      En hebben zij dezelfde buffs en rol als ervoor, zonder dat ik hen opnieuw opriep

    @TC-6.435 @auto
    Scenario: Hearthstone terwijl een companion vecht
      Gegeven "Bailer" op tester25 staat in Theramore en "Porter" vecht daar met een Theramore Combat Dummy
      Als ik de Hearthstone gebruik zonder zelf te vechten
      Dan staat "Porter" bij mij in Northshire Abbey en vecht hij niet meer

  Regel: NPC's luisteren naar Lua-scripts, zonder build

    @TC-6.440 @auto
    Scenario: Makasgar groet terug
      Gegeven de worldserver draait met Scripts.Enable = 1
      En "Scripted" op tester26 staat op 12 yards van Makasgar
      Als ik Makasgar selecteer en /wave gebruik
      Dan zwaait Makasgar terug
      En zegt hij "Makasgar see you, Scripted. Come closer, mon."

    @TC-6.441 @auto
    Scenario: Makasgar vecht volgens zijn script
      Gegeven "Scripted" op tester26 staat bij Makasgar en Scripts.Enable = 1
      Als ik hem aanval zonder hem meteen te doden
      Dan roept hij "You be sorry you came to my island!"
      En toont hij binnen 7 seconden een balk voor Lightning Bolt die mij raakt
      En roept hij onder 40 procent health eenmaal "Makasgar not done with you yet!"
      En zegt hij bij zijn dood "The spirits... they laughing..."

    @TC-6.442 @handmatig
    Scenario: Een script wijzigen terwijl de server draait
      Gegeven "Scripted" op tester26 staat bij Makasgar en Scripts.Enable = 1
      Als ik in content/scripts/makasgar.lua de groet wijzig en in de chat .reload scripts typ
      Dan meldt de chat hoeveel scripts zijn geladen
      En geeft Makasgar op /wave de nieuwe groet
      Als ik in het bestand een haakje weghaal en weer .reload scripts typ
      Dan noemt de chat het bestand en de regel van de fout
      En geeft Makasgar nog steeds de laatste goede groet

    @TC-6.443 @handmatig
    Scenario: Met scripts uit verandert er niets
      Gegeven de worldserver draait zonder Scripts.Enable
      Als "Scripted" op tester26 naar Makasgar zwaait en hem aanvalt
      Dan zegt en roept hij niets en gebruikt hij geen Lightning Bolt
      En meldt .reload scripts dat scripts uit staan

    @TC-6.444 @handmatig
    Scenario: Arugal in Lua vecht als de Arugal van de server
      Gegeven de worldserver draait met Scripts.Enable = 1
      En content/script-trials/arugal.lua is gekopieerd naar content/scripts
      En "Shadowport" op tester5 staat in de kamer van Arugal
      Als ik .reload scripts typ en hem op ongeveer 20 yards aanval
      Dan meldt world.log dat het script het standaardgedrag van boss_arugal vervangt
      En roept hij "You, too, shall serve!" met zijn stem en blijft hij op afstand
      En werpt hij elke 3 tot 5 seconden Void Bolt en verspringt hij na ongeveer 25 seconden

    @TC-6.464 @auto @zonder-klik
    Scenario: Een gesprek met Shav Cutiss uit een script
      Gegeven de worldserver draait met Scripts.Enable = 1
      En "Haircut" op tester26 staat in Orgrimmar voor Shav Cutiss
      Als ik een gesprek met hem open
      Dan opent een venster met "Welcome, Haircut! My knife is sharp and my hand is steady. Mostly.", drie keuzes en de quest "The Barber's Riddle"
      Als ik "What would suit me?" kies
      Dan begint de volgende tekst in hetzelfde venster met "You are young, Haircut."
      Als ik "About something else..." kies en daarna "A trim, please."
      Dan sluit het venster en zegt Shav Cutiss "There. You look splendid, Haircut."

    @TC-6.464b @handmatig
    Scenario: De buiging van Shav Cutiss, en een gewijzigde tekst zonder herstart
      Gegeven de worldserver draait met Scripts.Enable = 1
      En "Haircut" op tester26 staat in Orgrimmar voor Shav Cutiss
      Als ik hem met rechts aanklik en "A trim, please." kies
      Dan buigt hij
      Als ik in content/scripts/shav_cutiss.lua de welkomsttekst wijzig, .reload scripts typ en hem weer aanklik
      Dan toont het venster de nieuwe tekst

    @TC-6.465 @auto @zonder-klik
    Scenario: Een eigen quest uit een bestand, met een script
      Gegeven de worldserver draait met Scripts.Enable = 1
      En "Haircut" op tester26 staat in Orgrimmar voor Shav Cutiss
      Als ik een gesprek met hem open en de quest "The Barber's Riddle" aanneem
      Dan opent meteen een venster met "What has many teeth, and never bites?"
      Als ik "A saw." kies
      Dan zegt het venster "No, no. That one bites."
      En staat de quest nog open in het questlogboek
      Als ik hem weer aanspreek en "About your riddle..." en "A comb." kies
      Dan zegt hij "A comb!" en is de quest voltooid
      Als ik de quest inlever
      Dan zie ik "A comb. So simple, and so few who find it. Here, you earned this." en krijg ik 5 silver

    @TC-6.465b @handmatig
    Scenario: De tekens boven Shav Cutiss, en een quest die verdwijnt
      Gegeven de worldserver draait met Scripts.Enable = 1
      En "Haircut" op tester26 staat in Orgrimmar voor Shav Cutiss
      Dan heeft Shav Cutiss een geel uitroepteken
      Als ik de quest "The Barber's Riddle" aanneem en "A comb." kies
      Dan juicht hij en heeft hij een geel vraagteken
      Als ik content/scripts/shav_cutiss.yaml tijdelijk ergens anders neerzet en .reload scripts typ
      Dan biedt Shav Cutiss de quest niet meer aan

    @TC-6.475 @auto @zonder-klik
    Scenario: Een NPC die te ver weg of dood is, opent geen venster
      Gegeven "Shunned" op tester34 staat in Ratchet bij Brewmaster Drohn, met Grazlix achter een muur op negen yards
      Als ik Grazlix van daaraf aanspreek
      Dan opent er geen venster, omdat hij te ver weg is
      Als ik Brewmaster Drohn versla en zijn lijk aanspreek
      Dan opent er geen venster, omdat hij dood is
      Als ik naar Grazlix loop en hem aanspreek
      Dan opent zijn winkel wel

    @TC-6.492 @handmatig
    Scenario: Een personage komt na een herstart compleet terug
      Gegeven een eigen personage met items, quests, spells en een ingerichte actiebalk
      Als ik uitlog, de worldserver herstart en weer inlog
      Dan heb ik dezelfde items, quests, spells en actiebalk
      En staat er in logs/world.log geen regel met "is not loaded"

    @TC-6.493 @handmatig
    Scenario: Een nieuw personage erft niets van een verwijderd personage
      Gegeven mijn nieuwste personage is een wegwerppersonage met een brief in de postbus
      Als ik dat personage verwijder, de worldserver herstart en een nieuw personage maak
      Dan is de postbus van het nieuwe personage leeg
      En heeft het geen vrienden, quests of spells van het oude personage

    @TC-6.493b @auto
    Scenario: Een nieuw gemaakt testpersonage krijgt de post van zijn voorganger niet
      Gegeven "Bidder" op tester13 heeft in TC-6.178 iets gekocht, en na opnieuw inloggen staat de brief bij de minimap
      Als de worldserver opnieuw start en alle testpersonages opnieuw maakt
      En ik met de nieuwe "Bidder" inlog
      Dan staat er geen brief bij de minimap
      En staat er in logs/world.log geen regel met "is not loaded"

    @TC-6.500 @auto @warlock
    Scenario: De imp van een trainer is vriendelijk en van het level van de trainer
      Gegeven "Newling" op tester35, level 1, staat in Northshire Abbey bij Dane Winslow
      Als ik wacht tot de Imp Minion van Dane Winslow verschijnt
      Dan heeft de imp een groene naam en level 8
      En valt hij mij niet aan, ook niet als ik naast hem ga staan
      En staat er na een halve minuut nog steeds precies één imp

  Regel: Een companion neemt aan wat ik op hem laat vallen

    @TC-6.508 @handmatig
    Scenario: Een item op het lichaam van een companion laten vallen
      Gegeven "Almsgiver" op tester38 heeft Haversack opgeroepen, die naast hem staat en ruimte in zijn tassen heeft
      Als ik Roasted Quail uit mijn rugzak sleep en op Haversack in de wereld loslaat
      Dan is het voedsel uit mijn rugzak verdwenen en hangt er niets meer aan de cursor
      Als ik het ruilvenster met Haversack open
      Dan ligt het voedsel in de tassen van Haversack
      Als ik Super Healing Potion oppak met een klik en daarna op Haversack klik
      Dan heeft Haversack ook de drankjes

    @TC-6.508b @handmatig
    Scenario: De chat meldt wat een companion heeft gekregen
      Gegeven "Almsgiver" op tester38 heeft Haversack en Packmule opgeroepen
      Als ik Runecloth Bag op Haversack laat vallen
      Dan staat er in de chat "Traded [Runecloth Bag] with Haversack." met een item waarop ik kan klikken
      Als ik Roasted Quail op Haversack laat vallen
      Dan staat er "Traded [Roasted Quail]x20 with Haversack."
      Als ik Super Healing Potion op Packmule laat vallen
      Dan zegt Packmule dat er geen ruimte is en staat er geen regel met "Traded"

    @TC-6.509 @auto
    Scenario: Een item of een deel van een stapel op het portret laten vallen
      Gegeven "Almsgiver" op tester38 heeft Haversack opgeroepen
      Als ik Roasted Quail op het portret van Haversack loslaat
      Dan is het voedsel uit mijn rugzak verdwenen en ligt het bij Haversack
      Als ik met Shift en een klik twee Super Healing Potions afsplits en die op het portret loslaat
      Dan houd ik er drie over en heeft Haversack er twee
      En meldt de chat bij allebei een keer wat Haversack heeft gekregen, met een item waarop ik kan klikken

    @TC-6.510 @auto
    Scenario: Een companion met volle tassen weigert
      Gegeven "Almsgiver" op tester38 heeft Packmule opgeroepen, wiens rugzak vol Soul Shards zit
      Als ik Roasted Quail op Packmule of op zijn portret loslaat
      Dan zegt Packmule in de groepschat "No room in my bags for that."
      En ligt het voedsel nog in mijn rugzak

    @TC-6.511 @auto
    Scenario: Het ruilvenster zegt het ook, en ruilt uit een extra tas
      Gegeven "Almsgiver" op tester38 heeft Packmule opgeroepen
      Als ik in het ruilvenster Roasted Quail aan Packmule aanbied en de ruil accepteer
      Dan zegt Packmule "No room in my bags for that." en houd ik het voedsel
      Als ik Runecloth Bag aandoe, het voedsel daarin leg, Haversack oproep en het hem in het ruilvenster aanbied
      Dan staat het voedsel in het venster en niet de tas
      Als ik de ruil accepteer
      Dan heeft Haversack het voedsel en draag ik de tas nog

  Regel: Voorwerpen in de wereld werken ook op een nieuwe wereld

    @TC-6.513 @handmatig
    Scenario: Kisten, aders en brievenbussen op een nieuwe Docker-wereld
      Gegeven een wereld die Docker nieuw heeft gemaakt, met een personage bij de Goldshire Inn
      Als ik de brievenbus voor de herberg aanwijs
      Dan staat er "Mailbox" bij de muis
      Als ik erop klik
      Dan gaat het postvenster open
      En hebben Copper Veins buiten Goldshire een naam bij de muis

  Regel: Companions gebruiken wat in hun tassen zit

    @TC-6.501 @auto @companion
    Scenario: Een companion drinkt een potion in nood
      Gegeven personage "Barkeep" op tester37 heeft companion "Swiller" met twee Healing Potions, op 24 yard van een Hulking Mountain Lion
      Als ik Swiller laat aanvallen en niet genees
      Dan drinkt Swiller een Healing Potion zodra zijn health onder 35 procent komt, en dat staat in het gevechtslog
      En drinkt hij de tweede pas na de cooldown, met de melding "Swiller drinks the last Healing Potion."

    @TC-6.502 @auto @companion
    Scenario: Een companion neemt voor het gevecht een elixer en stat food
      Gegeven personage "Provider" op tester37 staat bij Brother Danil
      Als ik companion "Rucksack" oproep en vijf seconden stilsta
      Dan heeft Rucksack de buff van Elixir of Ogre's Strength en gaat hij zitten eten
      En heeft hij na tien seconden Well Fed en staat hij op

    @TC-6.531 @auto @companion
    Scenario: Een companion eet niet in het water
      Gegeven personage "Bather" op tester40 staat aan de gracht van Stormwind, naast de brug naar de poort
      Als ik naar diep water zwem, daar companion "Picnicker" oproep en veertien seconden stil lig
      Dan drinkt Picnicker zijn elixer wel, maar gaat hij niet zitten eten
      Als ik terugzwem naar de oever
      Dan gaat Picnicker zitten eten

    @TC-6.503 @auto @companion
    Scenario: Een companion trekt betere gear aan en laat die zien
      Gegeven personage "Provider" op tester37 heeft companion "Rucksack", die een Tarnished Chain Vest draagt
      Als ik hem via Trade in het menu van zijn portret de Polished Scale Vest geef
      Dan lees ik "Rucksack puts on Polished Scale Vest."
      En zie ik het nieuwe vest op zijn lichaam zonder hem opnieuw op te roepen

    @TC-6.504 @auto @companion
    Scenario: Gear die soulbound wordt, wacht op mijn toestemming
      Gegeven personage "Provider" op tester37 heeft Rucksack net de Polished Scale Vest gegeven
      Als ik hem de Shining Silver Breastplate geef
      Dan lees ik dat hij die kan gebruiken, maar dat die soulbound wordt, en houdt hij zijn vest aan
      Als ik Wear upgrades kies in het menu van zijn portret
      Dan draagt hij de Shining Silver Breastplate

    @TC-6.505 @auto @companion
    Scenario: Companions verkopen hun grijze spullen als ik een vendor open
      Gegeven personage "Provider" op tester37 heeft companion "Rucksack" met twaalf grijze voorwerpen
      Als ik het venster van Brother Danil open
      Dan lees ik "Rucksack sells 12 gray items for 26 silver 47 copper."
      En is mijn eigen geld gelijk gebleven

    @TC-6.514 @auto @companion
    Scenario: Een companion houdt zijn geld en zijn gear na opnieuw inloggen
      Gegeven "Rucksack", de companion van "Provider" op tester37, heeft zijn grijze voorwerpen verkocht en het Shining Silver Breastplate aangetrokken
      Als ik opnieuw inlog, Rucksack oproep en het ruilvenster open
      Dan heeft Rucksack 60 health meer dan voordat hij het borststuk aantrok
      En heeft hij nog de 26 silver en 47 copper van zijn verkoop

    @TC-6.506 @handmatig @companion
    Scenario: Soulbound buit gaat naar wie er het meest aan heeft
      Gegeven een eigen personage met companions van andere rollen in een dungeon
      Als een baas gear laat vallen die bij oprapen bindt
      Dan krijgt de companion die er het meest aan heeft het voorwerp en trekt het na het gevecht aan
      En blijft het op het lijk liggen, met een melding, als ik er zelf het meest aan heb

    @TC-6.532 @auto @companion
    Scenario: Ik loot elk lijk zelf, niet om de beurt met mijn companion
      Gegeven personage "Gleaner" op tester41 staat bij de kobolds in Northshire
      Als ik companion "Hauler" oproep en vier kobolds dood
      Dan lees ik bij elk lijk "Gleaner loots", ook voor het geld
      En nooit "Hauler loots"

    @TC-6.536 @auto @companion
    Scenario: Ik vil een beest dat vanzelf is geloot
      Gegeven personage "Flenser" op tester41 staat bij de Mangy Wolves in Elwynn, met Skinning
      Als ik companion "Hauler" oproep, een wolf dood en wacht tot die is geloot
      En ik Skinning op de wolf gebruik
      Dan opent het lootvenster en krijg ik het leer

    @TC-6.507 @auto
    Scenario: Ik word zelf Well Fed
      Gegeven personage "Provider" op tester37 heeft Spicy Crawdad
      Als ik die eet en tien seconden blijf zitten
      Dan heb ik Well Fed, met 30 stamina en 20 spirit, voor een mens 22

  Regel: Binnen een gebouw rijdt niemand

    @TC-6.523 @auto @companion
    Scenario: Binnen stijgt iedereen af
      Gegeven "Donkeyrider" op tester23 zit op de pony voor de Inn van Goldshire, met "Outrider" als companion
      Als ik de Inn binnenrijd
      Dan staan de companion en ik allebei op de grond
      Als ik weer naar buiten loop
      Dan blijf ik te voet tot ik zelf opstijg

    @TC-6.524 @auto
    Scenario: Binnen kan ik niet opstijgen
      Gegeven "Donkeyrider" op tester23 staat in de Inn van Goldshire
      Als ik op Travel Pony klik
      Dan meldt het spel "You can't mount here."

    @TC-6.525 @auto
    Scenario: In een stad onder een dak blijf ik zitten
      Gegeven "Ringrider" op tester23 staat in Ironforge bij de bank
      Als ik op de pony stijg en een stuk door de stad rijd
      Dan blijf ik op de pony
      Als ik de bank binnenrijd
      Dan sta ik op de grond

  Regel: Wisselen van personage met Play laat alles van het nieuwe personage zien

    @TC-6.522 @auto @companion
    Scenario: De action bar wisselt mee met het personage
      Gegeven "Playactor" op tester38 heeft zes spells op de action bar en companion "Understudy" heeft er twee andere
      Als ik in het menu van zijn portret Play kies
      Dan staan de twee spells van Understudy op de action bar en geen enkele van Playactor
      Als ik Arcane Intellect op twee lege knoppen zet en terugwissel
      Dan staan de zes spells van Playactor op dezelfde knoppen en geen enkele van Understudy
      Als ik nog een keer naar Understudy wissel
      Dan staat Arcane Intellect nog op die twee knoppen

    @TC-6.526 @auto
    Scenario: Een verplaatste knop blijft staan na een reis naar een andere map
      Gegeven "Rearranger" op tester38 staat in Theramore en heeft zes spells op de action bar
      Als ik Demon Skin van knop 2 naar knop 8 verplaats en Immolate van knop 3 haal
      En ik met de Hearthstone naar Northshire ga
      Dan staat Demon Skin nog op knop 8 en niet op knop 2
      En knop 3 is nog leeg

  Regel: Elk punt in een beroep is meteen te zien

    @TC-6.530 @auto
    Scenario: Drie oranje gerechten geven Cooking 4
      Gegeven "Skillet" op tester38 heeft Cooking 1 en tien Stringy Wolf Meat, en vecht niet
      Als ik een kampvuur maak en drie keer Charred Wolf Meat bereid
      Dan staat na elk gerecht in de chat "Your skill in Cooking has increased to", met 2, 3 en 4
      En staat de balk in het venster van Cooking op 4/75, zonder opnieuw in te loggen

  Regel: Zelfgemaakte voorwerpen tellen voor een quest

    @TC-6.537 @auto
    Scenario: Vier keer Roasted Boar Meat maakt The Boar Hunter compleet
      Gegeven "Roaster" op tester43 staat bij Talin Keeneye en heeft vijf Chunk of Boar Meat en vier Ruined Leather Scraps
      Als ik een kampvuur maak en vier keer Roasted Boar Meat bereid
      Dan toont het scherm na elk gerecht "Roasted Boar Meat", met 1/4, 2/4, 3/4 en 4/4
      En krijgt Talin Keeneye een geel vraagteken
      En kan ik The Boar Hunter bij Talin Keeneye inleveren

  Regel: Questvoorwerpen tellen voor de hele groep

    @TC-6.533 @auto @companion
    Scenario: Het questlog toont het totaal van de groep
      Gegeven "Chandler" op tester42 heeft de quest Kobold Candles en 5 van de 8 Large Candles
      En companion "Candlemaid" heeft er 2 en companion "Waxwright" heeft er 1
      Als ik beide companions oproep en het questlog open
      Dan staat bij de quest "Large Candle: 8/8" en "(Complete)"

    @TC-6.534 @auto @companion
    Scenario: De groep levert de voorwerpen samen in
      Gegeven Chandler staat met Candlemaid en Waxwright bij William Pestle in Goldshire
      Als ik William Pestle aanspreek en de quest Kobold Candles kies
      Dan opent meteen het venster met de beloning
      Als ik op Complete Quest klik
      Dan is de quest uit het questlog verdwenen
      En heeft niemand van de drie nog een Large Candle

    @TC-6.535 @auto @companion
    Scenario: Een weggestuurde companion neemt zijn deel mee
      Gegeven Chandler heeft de quest nog en beide companions zijn opgeroepen
      Als ik Waxwright wegstuur
      Dan staat in het questlog "Large Candle: 7/8" en niet meer "(Complete)"
      En William Pestle neemt de quest niet aan

  Regel: Een companion oproepen kan ook midden in een gevecht

    @TC-6.540 @auto @companion
    Scenario: Een companion komt tijdens een gevecht meteen in de balk
      Gegeven personage "Alarmist" op tester45 vecht met een Mangy Wolf in Elwynn
      Als ik companion "Rescuer" oproep
      Dan staat Rescuer meteen in de balk en opent een rechtsklik zijn menu
      En volgt Rescuer het bevel Stay op
      En verschijnt nergens "Interface action failed because of an AddOn"
      En zijn na het gevecht de balk en het portret voor een eigen pet weg

    @TC-6.541 @auto @companion
    Scenario: Een klik op het portret selecteert de companion, ook in een gevecht
      Gegeven "Clicker" op tester45 heeft companion "Sitter" bij zich en vecht niet
      Als ik links op het portret van Sitter klik
      Dan is Sitter mijn doelwit
      Als ik daarna met een Mangy Wolf vecht en weer links op het portret klik
      Dan is Sitter opnieuw mijn doelwit

  Regel: Na een logout is alles er nog

    @TC-6.538 @auto @companion
    Scenario: Speler en companion houden na opnieuw inloggen wat ze hadden
      Gegeven "Hoarder" op tester44 staat bij Auctioneer Chilton en roept companion "Satchel" op
      Als ik Satchel een borstharnas geef en hij het aantrekt
      En ik een ander wapen pak, een knop verplaats en een quest opgeef
      En ik een steen te koop zet en de veiling weer intrek
      En ik uitlog en opnieuw inlog
      Dan zijn mijn geld, uitrusting, tassen, knoppen, questlog en plaats nog dezelfde
      En wacht er nog een brief
      Als ik daarna met Satchel zelf inlog
      Dan draagt die het borstharnas en heeft die zijn eigen geld, tassen, knoppen en questlog

  Regel: Een companion helpt en is op te roepen tijdens een gevecht

    @TC-6.539 @auto @companion
    Scenario: Een companion helpt ook tegen de tweede vijand
      Gegeven personage "Paddler" op tester40 zwemt voor de kust van Tirisfal en slaat zelf niet
      En minstens twee murlocs vallen Paddler tegelijk aan
      Als ik companion "Lifeguard" oproep
      Dan doodt Lifeguard de eerste murloc
      En valt hij meteen daarna de tweede aan, zonder dat ik iets doe
      En blijft hij helpen tot de laatste, ook vanuit een kuil onder water of achter een rots
      En is het gevecht voorbij als er geen murloc meer over is

  Regel: Gedode vijanden komen terug, twaalf keer zo laat als in 2.4.3

    @TC-6.543 @handmatig
    Scenario: Een leeg kamp is na de terugkeertijd weer vol
      Gegeven ik sta in het kobold-kamp van Northshire, waar een Kobold Vermin na 36 minuten terugkomt
      Als ik de kobolds dood en wegga
      Dan is het kamp na tien minuten nog leeg
      En staan de kobolds er na 37 minuten weer

  Regel: Een gedode vijand komt terug op zijn eigen plek

    @TC-6.544 @auto
    Scenario: Een vijand die ver van zijn plek sterft, komt toch terug
      Gegeven personage "Drover" op tester41 staat ten zuiden van Northshire Abbey, naast een Young Wolf
      Als ik de wolf één klap geef, hem tachtig yards naar het westen lok tot bij (-8985, -268) en hem daar versla
      En ik meteen terugloop, zijn plek voorbij, tot bij (-8850, -272)
      Dan staat er binnen drie en een halve minuut na zijn dood weer een Young Wolf rond (-8903, -272)
      En kan ik die wolf selecteren en aanvallen

  Regel: Vijanden dragen wat een quest vraagt

    @TC-6.542 @auto @companion
    Scenario: Een voorwerp dat alleen voor een quest valt
      Gegeven personage "Tollman" op tester41 heeft de quest Brotherhood of Thieves en staat tussen de Defias Thugs
      Als ik companion "Bagman" oproep en samen vier Defias Thugs versla
      Dan komen er Red Burlap Bandanas in mijn tas
      En telt het questlog ze mee
      En krijgt Bagman er geen
