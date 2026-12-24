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
