# language: nl
@p0_client @dungeon @deadmines
Functionaliteit: De Deadmines als eigen dungeon

  Achtergrond:
    Gegeven personage "Deadmines" (level 70) staat voor het portaal van de Deadmines

  Regel: Bosses openen de weg

    @TC-3.1 @handmatig
    Scenario: De Mysterious Chest
      Als ik naar binnen loop en linksvoor kijk
      Dan staat de Mysterious Chest ongeveer 20 yard verderop
      En is "Your Fortune Awaits You..." daar in te leveren

    @TC-3.2 @handmatig
    Scenario: Rhahk'Zor
      Als ik Rhahk'Zor aanval en versla
      Dan roept hij bij het begin van het gevecht
      En gaat na zijn dood de deur zichtbaar open en blijft die open
      En komt er een patrouille van een Overseer en een Evoker

    @TC-3.4 @handmatig
    Scenario: Sneed
      Als ik Sneed's Shredder versla
      Dan verschijnt Sneed ruim 3 seconden later en valt hij aan
      En gaat de deur pas na zijn dood open

    @TC-3.5 @handmatig
    Scenario: Gilnid
      Als ik Gilnid versla
      Dan gaat de deur van de smelterij open
      En komt er een patrouille

    @TC-3.6 @handmatig
    Scenario: Een hendel gebruiken
      Als ik de hendel naast een bossdeur gebruik
      Dan beweegt de hendel zichtbaar en springt hij na ongeveer 3 seconden terug

    @TC-3.7 @handmatig
    Scenario: Het kanon
      Gegeven de ijzeren deur blijft dicht als ik erop klik
      Als ik Defias Gunpowder op het kanon gebruik
      Dan vliegt de deur open en roept Smite
      En komen bewakers naar de deur
      En roept Smite na 15 seconden een tweede keer

  Regel: Mr. Smite wisselt op 66% en 33% health van wapen

    @TC-3.8 @auto
    Scenario: De fasen van Mr. Smite
      # Zijn twee Defias Blackguards vechten altijd mee: de server koppelt ze aan hem (creature_linking).
      Gegeven ik vecht met Mr. Smite en zijn twee Defias Blackguards
      Als ik Mr. Smite onder 66% en later onder 33% health breng
      Dan ben ik beide keren gestund en loopt hij naar zijn kist, waar hij knielt
      En deel ik geen klappen uit zolang ik gestund ben
      En vecht hij eerst met twee bijlen en later met een hamer

    # Nog geen script. Bij TC-3.8 staat de speler zo na het inloggen (D-101).
    @TC-6.512 @handmatig
    Scenario: Een vijand op een vloer boven je slaat niet door die vloer heen
      Gegeven ik vecht met Mr. Smite en hij staat op het dek, 7 yard boven mij
      Als ik onder hem blijf staan, zo dat ik hem niet kan raken
      Dan raakt hij mij ook niet
      En komt hij langs een begaanbare weg naar me toe, of hij geeft het gevecht op

    @TC-3.9 @auto @companion
    Scenario: Mr. Smite met een companion
      Gegeven ik heb companion "Execute" opgeroepen
      Als ik Mr. Smite onder 66% health breng
      Dan is ook de companion gestund en vecht die daarna verder
      En staat de companion stil en deelt die geen klappen uit zolang de stun duurt

  Regel: VanCleef krijgt hulp

    @TC-3.10 @auto
    Scenario: VanCleef onder 50%
      Als ik VanCleef onder 50% health breng
      Dan roept hij en vallen twee Defias Blackguards mij aan

  Regel: De dungeon onthoudt zijn stand tot een reset

    @TC-3.11 @handmatig
    Scenario: Terugkeren
      Gegeven ik heb bosses verslagen en deuren geopend
      Als ik naar buiten en weer naar binnen loop, en daarna binnen opnieuw inlog
      Dan blijven verslagen bosses dood en open deuren open

    @TC-3.12 @handmatig
    Scenario: Sterven in de dungeon
      Gegeven ik ben binnen gestorven
      Als ik Release Spirit kies en als geest teruggelopen ben
      Dan stond de lijkmarkering bij de ingang
      En sta ik binnen op met de helft van mijn health en mana

    @TC-3.13 @handmatig
    Scenario: De dungeon resetten
      Als ik binnen "Reset all instances" kies
      Dan krijg ik een foutmelding
      Als ik buiten "Reset all instances" kies
      Dan staat er "The Deadmines has been reset" en leeft alles weer

  Regel: Niemand slaat door een vloer

    @TC-6.512b @handmatig
    Scenario: De bemanning op de loopplank raakt mij niet op de richel eronder
      Gegeven "Bilgerat" op tester25 valt bij het inloggen van de loopplank van het schip op de richel eronder
      En Mr. Smite en zijn bemanning staan ruim zes yard hoger en hebben mij gezien
      Als ik een halve minuut op de richel blijf staan
      Dan krijg ik na de val geen klappen meer
      En gaan de vijanden na ongeveer tien seconden terug naar hun plek, of komen ze eerst naar mij toe
