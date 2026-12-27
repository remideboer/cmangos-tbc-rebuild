# language: nl
@p0_client @spells
Functionaliteit: Spells van rogue, mage, hunter en druid

  Regel: Gif op een wapen werkt bij een rake klap

    @TC-2.7a @auto @rogue
    Scenario: Shiv met gif op de offhand
      Gegeven personage "Shiv" heeft een poison op de offhand gesmeerd
      Als Shiv een oefendummy raakt
      Dan staat de debuff van het gif op de dummy

    @TC-6.2 @auto @rogue
    Scenario: Instant Poison en Crippling Poison
      Gegeven personage "Shiv" heeft Instant Poison op de mainhand en Crippling Poison op de offhand
      Als ik doorsla en Shiv gebruik
      Dan geeft de mainhand nu en dan natuurschade
      En staat Crippling Poison na elke rake Shiv op het doelwit

  Regel: Resetspells maken cooldowns weer vrij

    @TC-2.7b @auto @rogue
    Scenario: Preparation
      Gegeven personage "Shiv" heeft Vanish of Sprint gebruikt
      Als ik Preparation gebruik
      Dan zijn die cooldowns weer vrij

    @TC-2.8a @auto @mage
    Scenario: Cold Snap
      Gegeven personage "Coldsnap" heeft een vorstspell met een lopende cooldown
      Als ik Cold Snap gebruik
      Dan is die cooldown weer vrij

    @TC-2.8b @auto @hunter
    Scenario: Readiness
      Gegeven personage "Readiness" heeft een ability met een lopende cooldown
      Als ik Readiness gebruik
      Dan is die cooldown weer vrij

  Regel: Sap en Gouge houden een vijand stil tot de volgende klap

    @TC-6.21a @auto @rogue
    Scenario: Sap vanuit Stealth
      Gegeven personage "Sapper" is in Stealth bij een Defias Rogue Wizard die niet vecht
      Als ik Sap gebruik
      Dan staat de wizard stil tot ik hem sla

    @TC-6.21b @auto @rogue
    Scenario: Sap tijdens een gevecht
      Gegeven personage "Sapper" vecht met een Defias Rogue Wizard
      Als ik Sap gebruik
      Dan wordt Sap geweigerd

    @TC-6.21c @auto @rogue
    Scenario: Gouge
      Gegeven personage "Sapper" vecht en de automatische aanval staat uit
      Als ik Gouge gebruik
      Dan staat de vijand stil tot de volgende klap

  Regel: Een buff verandert het karakterscherm meteen, en zijn einde ook

    @TC-6.105 @auto @rogue
    Scenario: Evasion verhoogt de dodge in het karakterscherm
      Gegeven personage "Quickblade" op tester9 heeft het karakterscherm open op Defenses
      Als ik Evasion gebruik
      Dan stijgt Dodge meteen met 50%
      En daalt Dodge weer als Evasion afloopt

  Regel: Polymorph verandert een vijand in een schaap tot hij schade krijgt

    @TC-6.20 @auto @mage
    Scenario: Polymorph en daarna een Fireball
      Gegeven personage "Sheepish" heeft een beer met een Fireball geraakt en de beer komt op mij af
      Als ik Polymorph gebruik
      Dan valt de beer niet aan zolang hij een schaap is
      Als ik een tweede Fireball gebruik
      Dan eindigt Polymorph en komt de beer weer op mij af

    @TC-7.15 @handmatig @mage
    Scenario: Het model van een schaap
      Gegeven personage "Sheepish" heeft een vijand als doelwit
      Als ik Polymorph gebruik
      Dan ziet de vijand eruit als een schaap

  Regel: Entangling Roots houdt een vijand op zijn plek

    @TC-6.19 @auto @druid
    Scenario: Entangling Roots op een beer
      Gegeven personage "Rooter" staat op afstand van een beer
      Als ik Entangling Roots gebruik
      Dan komt de beer niet naar mij toe zolang de root werkt
      En komt hij binnen 15 seconden na de root naar mij toe en slaat hij

  Regel: Kill Command vraagt een crit en een pet

    @TC-6.6 @handmatig @hunter
    Scenario: Kill Command na een crit
      Gegeven personage "Killcommand" vecht samen met een getemde beer
      Als ik een crit maak
      Dan licht de knop van Kill Command op
      En geeft de beer na gebruik een extra klap
      En is de knop zonder pet niet bruikbaar

    @TC-O.8 @handmatig @hunter
    Scenario: Een nieuw dier temmen
      Gegeven personage "Readiness" heeft zijn pet weggestuurd
      Als ik een beest tem en daarna Call Pet gebruik
      Dan kloppen het portret, de petbalk en de Pet-tab
      En brengt Call Pet hetzelfde dier terug

  Regel: Racial spells hebben effect

    @TC-2.9 @auto
    Scenario: Cannibalize
      Gegeven "Gravebite" op tester28 heeft een Scarlet Warrior gedood en zichzelf met Life Tap ver onder volle health gebracht
      Als ik Cannibalize gebruik
      Dan loopt er een balk
      En stijgt mijn health elke 2 seconden, samen met ongeveer een derde

    @TC-O.6 @handmatig @companion
    Scenario: Een companion gebruikt Gift of the Naaru
      Gegeven een draenei companion verliest health in een gevecht
      Als het gevecht enkele minuten duurt
      Dan gebruikt de companion Gift of the Naaru hoogstens eens per 3 minuten

  Regel: Wie zich verbergt, wordt niet vanzelf aangevallen

    @TC-6.58 @auto @rogue
    Scenario: Stealth langs een vijand
      Gegeven personage "Vanisher" staat in Stealth
      Als ik vlak langs een Plaguehound Runt loop en blijf staan
      Dan valt hij mij niet aan
      En valt hij mij wel aan zodra ik Stealth uitzet

    @TC-6.59 @auto @rogue
    Scenario: Vanish beëindigt het gevecht
      Gegeven personage "Vanisher" vecht met de Searing Ghoul
      Als ik Vanish gebruik
      Dan ben ik uit gevecht en sta ik in Stealth
      En loopt de Searing Ghoul terug naar zijn plek
      En valt hij mij niet opnieuw aan zolang ik in Stealth blijf

  Regel: Een nieuwe hunter kan meteen schieten

    @TC-6.61 @auto @hunter
    Scenario: Munitie van een nieuwe hunter
      Gegeven ik maak een nieuwe night elf hunter
      Als ik voor het eerst inlog
      Dan staan er 200 Rough Arrows in het munitievak
      En werkt Auto Shot zonder dat ik iets versleep

  Regel: Een spell met een prijs in procenten kost mana

    @TC-6.60 @auto @mage
    Scenario: Blink kost mana
      Gegeven personage "Blinker" heeft volle mana
      Als ik Blink gebruik
      Dan daalt mijn mana meteen met ongeveer 470

    @TC-6.104 @auto @mage
    Scenario: Blink verplaatst de mage
      Gegeven personage "Blinker" op tester7 kijkt over open terrein
      Als ik Blink gebruik
      Dan sta ik meteen ongeveer 20 yards verder in mijn kijkrichting en kan ik gewoon doorlopen
      Als ik vlak voor een muur sta en Blink gebruik
      Dan sta ik niet achter de muur

  Regel: Een spell rond de mage raakt alle vijanden dichtbij en nooit de mage zelf

    @TC-6.62 @auto @mage
    Scenario: Frost Nova en Arcane Explosion tussen zes dummies
      Gegeven personage "Frostring" staat tussen de zes Theramore Combat Dummies
      Als ik Frost Nova gebruik
      Dan krijgen alle zes de dummies schade en zitten ze vast in ijs
      En kan ik zelf gewoon weglopen
      Als ik Arcane Explosion gebruik
      Dan krijgen alle zes de dummies schade
      Als ik Cone of Cold gebruik
      Dan krijgen alleen de dummies voor mij schade

  Regel: Een kanaalspell duurt zolang de balk loopt en stopt als de speler loopt

    @TC-6.66 @auto @mage
    Scenario: Arcane Missiles
      Gegeven personage "Stormcaller" heeft een Theramore Combat Dummy als doelwit
      Als ik Arcane Missiles gebruik en stil blijf staan
      Dan loopt de balk vijf seconden leeg en raken vijf projectielen de dummy
      En verlies ik zelf geen health
      Als ik Arcane Missiles opnieuw gebruik en halverwege een stap zet
      Dan stopt de balk en komen er geen projectielen meer

    @TC-6.67 @handmatig @mage
    Scenario: Blizzard en Flamestrike op een gekozen plek
      Gegeven personage "Stormcaller" ziet de Theramore Combat Dummies
      Als ik Blizzard op de dummies richt
      Dan valt daar acht seconden lang ijs en krijgen de dummies in de cirkel elke seconde schade
      En verlies ik zelf geen health
      Als ik Flamestrike op de dummies richt
      Dan krijgen ze meteen schade en daarna elke twee seconden zolang de grond brandt

    @TC-6.69 @auto @mage
    Scenario: Klappen vertragen een cast
      Gegeven personage "Distracted" wordt geslagen door een Plaguehound Runt
      Als ik Fireball gebruik
      Dan springt de castbalk bij elke klap een stukje terug
      En is die sprong bij de eerste klap een seconde en daarna steeds kleiner
      Als ik Arcane Missiles gebruik
      Dan wordt de balk bij elke klap korter en komen er minder dan vijf projectielen
      Als ik Hearthstone gebruik
      Dan breekt de eerste klap de cast af

    @TC-6.143 @auto @mage
    Scenario: Nog eens drukken tijdens een cast
      Gegeven ik ben ingelogd als "Pyromancer" op tester10 en heb een Theramore Combat Dummy als doelwit
      Als ik tijdens de cast van Fireball nog een paar keer op Fireball druk
      Dan loopt de castbalk gewoon door en komt de cast na de gewone tijd af
