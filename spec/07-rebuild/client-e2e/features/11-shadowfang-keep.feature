# language: nl
@p0_client @dungeon @shadowfang
Functionaliteit: Shadowfang Keep als eigen dungeon

  Regel: Arugal verschijnt eenmaal bij de ingang

    @TC-7.1a @auto
    Scenario: De scène bij binnenkomst
      Gegeven personage "Shadowfang" staat voor het portaal van een nieuwe dungeon
      Als ik naar binnen ga
      Dan verschijnt Arugal bij Vincent en spreekt hij vier zinnen
      En is hij na ongeveer 35 seconden verdwenen

    @TC-7.1b @auto
    Scenario: De scène herhaalt zich niet
      Gegeven de scène van de ingang is in deze dungeon al geweest
      Als ik opnieuw inlog
      Dan verschijnt Arugal niet

    @TC-7.6 @handmatig
    Scenario: Deathstalker Vincent
      Gegeven de scène van de ingang is voorbij
      Dan ligt Vincent op de grond en is hij niet te looten
      Als ik hem als Alliance-personage aanval en versla
      Dan zegt hij "Arrrgh!" en gaat hij weer liggen

  Regel: Gevangenen openen de deur van de binnenplaats

    @TC-7.2 @handmatig
    Scenario: De hendels van de cellen
      Gegeven personage "Shadowfang" staat bij de cellen
      Als ik de hendel naast de cel van Ashcrombe of Adamant gebruik
      Dan gaat die celdeur open

    @TC-7.3 @handmatig
    Scenario: Sorcerer Ashcrombe
      Gegeven de cel van Ashcrombe is open
      Als ik "Please unlock the courtyard door." kies
      Dan loopt hij na 2,5 seconden naar de deur van de binnenplaats
      En gaat de deur ongeveer 5 seconden na zijn spell open
      En biedt Adamant de optie daarna niet meer aan

    @TC-7.4 @handmatig
    Scenario: Deathstalker Adamant
      Gegeven een nieuwe dungeon waarin de cel van Adamant open is
      Als ik hem vraag de deur te openen
      Dan werkt hij 6 seconden aan het slot en gaat de deur open
      En rent hij de dungeon uit

    @TC-7.5 @auto
    Scenario: De dood van Rethilgore
      Gegeven personage "Jailbreaker" op tester32 staat voor Rethilgore
      En beide gevangenen zitten nog in hun cel
      Als ik Rethilgore dood
      Dan zeggen beiden een zin

  Regel: Fenrus en Nandos openen de weg naar Arugal

    @TC-7.7 @auto
    Scenario: De dood van Fenrus
      Gegeven personage "Wolfslayer" op tester32 staat in de zaal van Fenrus
      Als ik Fenrus the Devourer dood en blijf staan
      Dan verschijnt Arugal en roept hij "Who dares interfere with the Sons of Arugal?"
      En staan er na de lichtflits vier voidwalkers

    @TC-7.8 @handmatig
    Scenario: De vier voidwalkers
      Gegeven de vier voidwalkers lopen als groep de trap af en op
      Als ik ze een voor een dood
      Dan krijgt een gewonde health van een andere voidwalker
      En gaat de deur pas na de vierde open

    @TC-7.9 @handmatig
    Scenario: Wolf Master Nandos
      Gegeven ik heb Nandos zelf niet aangevallen
      Als ik zijn vier wolven dood
      Dan roept hij "I can't believe it!" en rent hij naar beneden
      En gaat na zijn dood Arugals deur open

  Regel: Arugal vecht op afstand en teleporteert

    @TC-7.10 @auto
    Scenario: Arugal op afstand
      Gegeven personage "Shadowport" staat ongeveer 11 yard van Arugal
      Als ik hem aanval en op afstand blijf
      Dan werpt hij elke 3 tot 5 seconden een Void Bolt met een casttijd van 3 seconden
      En teleporteert hij niet eerder dan 22 seconden na het begin van het gevecht

    @TC-7.11 @auto
    Scenario: Thundershock van dichtbij
      Als ik naast Arugal sta tijdens het gevecht
      Dan ben ik 5 seconden gestund, hooguit eens per 30 seconden
      En deel ik in die 5 seconden geen klappen uit

    @TC-7.12 @auto @companion
    Scenario: Arugal's Curse
      Gegeven ik heb companion "Packmate" opgeroepen
      Als wij minstens 40 seconden met Arugal vechten
      Dan roept hij "Release your rage!"
      En is een van ons 10 seconden een worgen die niets kan doen

  Regel: De dungeon onthoudt zijn stand tot een reset

    @TC-7.13 @handmatig
    Scenario: Terugkeren
      Gegeven ik heb bosses verslagen en deuren geopend
      Als ik naar buiten en weer naar binnen loop
      Dan blijven verslagen bosses dood en open deuren open
      En herhaalt de scène van de ingang zich niet

    @TC-7.14 @handmatig
    Scenario: De dungeon resetten
      Als ik buiten "Reset all instances" kies
      Dan staat er "Shadowfang Keep has been reset" en leeft alles weer
