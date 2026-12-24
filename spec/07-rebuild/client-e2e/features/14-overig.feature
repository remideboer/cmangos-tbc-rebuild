# language: nl
@p0_client @overig
Functionaliteit: Overig werk zonder eigen testpersonage

  Regel: Beroepen, log en prestaties

    @TC-O.4 @handmatig
    Scenario: Ertsaders wisselen van plek
      Gegeven een personage met mining loopt een mijnroute in Elwynn of Westfall
      Als ik een ader mijn
      Dan verschijnt de volgende ader op dezelfde of een andere plek

    @TC-O.5 @handmatig @companion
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

    @TC-6.64 @handmatig @shaman
    Scenario: Chain Lightning springt naar drie dummies
      Gegeven personage "Chainbolt" heeft een Theramore Combat Dummy als doelwit
      Als ik Chain Lightning gebruik
      Dan krijgen drie dummies schade
      En doet elke sprong ongeveer 70% van de vorige, tenzij een klap een crit is

  Regel: Een gedragen item is van zijn drager

    @TC-6.76 @handmatig
    Scenario: Soulbound na het aantrekken
      Gegeven ik heb een wapen met "Binds when equipped" in mijn tas
      Als ik het aantrek
      Dan staat er "Soulbound" in de tooltip
      En vraagt gif op dat wapen niet of het item gebonden mag worden

  Regel: Bonussen en enchants van gedragen items tellen mee

    @TC-6.91 @handmatig @mage
    Scenario: Spell damage van een ring
      Gegeven personage "Spellpower" draagt een ring met 1000 en een ring met 33 spell damage
      En heeft een Theramore Combat Dummy als doelwit
      Dan toont het karaktervenster 1033 Bonus Damage bij Spell
      Als ik Fire Blast gebruik
      Dan doet die ongeveer 1100 tot 1230 schade, of anderhalf keer zoveel bij een crit
      Als ik de ring met 1000 uittrek en Fire Blast opnieuw gebruik
      Dan toont het karaktervenster 33 Bonus Damage
      En doet Fire Blast ongeveer 680 tot 800 schade

    @TC-6.92 @handmatig @warrior
    Scenario: Crusader op een zwaard
      Gegeven personage "Crusader" draagt Grand Marshal's Longsword
      Als ik Enchant Weapon - Crusader op het zwaard gebruik
      Dan staat "Crusader" in groen in de tooltip van het zwaard
      Als ik een paar minuten op een dummy sla
      Dan krijg ik af en toe 15 seconden de buff Holy Strength met 100 strength

    @TC-6.93 @handmatig @warrior
    Scenario: Een slijpsteen en een enchant na uitloggen
      Gegeven het zwaard van "Crusader" heeft de enchant Crusader
      Als ik Adamantite Sharpening Stone op het zwaard gebruik
      Dan stijgt de schade in het karaktervenster met 12
      Als ik uitlog en weer inlog zonder de server te herstarten
      Dan heeft het zwaard beide enchants nog
      En loopt de tijd van de slijpsteen door waar die was gebleven

  Regel: Het venster van een gedood doelwit sluit

    @TC-6.77 @handmatig @companion
    Scenario: Een vijand doden met een companion erbij
      Gegeven ik vecht met een companion en heb de vijand als doelwit
      Als de vijand sterft
      Dan blijft zijn venster niet staan met de laatste health
      En kan ik een nieuw doelwit met Escape loslaten, ook in gevecht
