# language: nl
@p0_client @custom @progressie
Functionaliteit: XP-progressie en de Hero-trainer

  Regel: Rares en elites geven meer XP

    @TC-4.1 @auto
    Scenario: XP van een rare
      Gegeven personage "Rare" en companion "Helper" staan bij Blackmoss the Fetid
      Als wij hem doden nadat ik de eerste klap gaf
      Dan krijg ik 6 XP

    @TC-4.2 @auto
    Scenario: XP van een elite
      Gegeven personage "Elite" en companion "Helper" staan bij Old Icebeard
      Als wij hem doden nadat ik de eerste klap gaf
      Dan krijg ik 9 XP

    @TC-4.3 @auto
    Scenario: XP van een gewone vijand
      Gegeven personage "Ordinary" staat bij een gele gnoll
      Als wij de gnoll doden nadat ik de eerste klap gaf
      Dan krijg ik 3 XP

  Regel: Een Hero betaalt tiers en spells met XP

    @TC-4.6 @handmatig
    Scenario: De lijst van de trainer
      Gegeven personage "Herotrain" heeft 500 XP
      Als ik de training van Ilsa Corbin open
      Dan staan er alleen spells tot level 9
      En noemt de regel boven de lijst mijn XP, de prijs per spell en de volgende tier

    @TC-4.7 @handmatig
    Scenario: Een tier kopen
      Gegeven personage "Herotrain" heeft 500 XP
      Als ik de tier voor level 10 tot 19 koop en bevestig
      Dan heb ik 400 XP
      En toont de lijst ook spells van level 10 tot 18

    @TC-4.8 @handmatig
    Scenario: Een spell kopen
      Gegeven personage "Herotrain" heeft de tier voor level 10 tot 19 en 400 XP
      Als ik Battle Shout rang 2 leer
      Dan heb ik 376 XP en is er geen koper betaald
      En blijven de tier en de XP na opnieuw inloggen bewaard

    @TC-4.9 @handmatig
    Scenario: Te weinig XP
      Gegeven personage "Heropoor" heeft 60 XP
      Als ik de tier van 100 XP kies
      Dan staat er "Levels 10-19 cost 100 XP; you have 60."
      En gaat er geen XP af

    @TC-4.10 @handmatig
    Scenario: Betalen op level 70
      Gegeven personage "Herocap" is level 70
      Als ik de tier voor level 10 tot 19 en daarna een spell koop
      Dan betaal ik 10 gold voor de tier en de gewone koperprijs voor de spell

  Regel: Met vrij dragen draagt iedereen alles, en training maakt het bruikbaar

    @TC-6.358 @handmatig
    Scenario: Een mage van level 1 draagt een zwaard en een schild
      Gegeven "Everyone wears everything, with proficiency" staat aan en de wereld is daarna gestart
      En "Novice" op tester17 is level 1
      Als ik de Espadon, en daarna Shortsword en Worn Wooden Shield uit de rugzak aantrek
      Dan weigert het spel geen van de drie en staat geen item in het rood om zijn soort
      En staat Swords met 1/5 in het skillvenster, en Two-Handed Swords ook

    @TC-6.359 @handmatig
    Scenario: De weapon master leert elke klasse alles vanaf level 1
      Gegeven de clientpatch is opnieuw geïnstalleerd en "Novice" staat bij Woo Ping
      Als ik de training open
      Dan staan er zwaarden, polearms, Shield en Wands in de lijst, hoewel ik een mage ben
      En kan ik One-Handed Swords en Shield elk voor 10 silver leren, en staan ze daarna in mijn spreukenboek

    @TC-6.360 @handmatig
    Scenario: Een ongetraind wapen blijft op 5 en geeft geen crits
      Gegeven "Dabbler" op tester17 is level 6 en draagt Shortsword
      Als ik kobolds sla tot Swords op 5 staat, en daarna nog twintig klappen
      Dan blijft Swords op 5/5 en is geen klap een crit
      En staat Shoot in het spreukenboek zodra ik Worn Shortbow aantrek

    @TC-6.361 @handmatig
    Scenario: Een mage met een schild cast pas na War Caster
      Gegeven "Shieldmage" op tester17 is level 40 en draagt Worn Wooden Shield
      Als ik Frost Armor gebruik
      Dan mislukt dat met "You cannot cast with a shield before you learn War Caster."
      En lukt het nadat ik War Caster voor 1 gold bij Jennea Cannon leer

    @TC-6.362 @handmatig
    Scenario: Plate kost een mage hit, crit en schade
      Gegeven "Ironmage" op tester17 staat bij de oefenpop
      Als ik Scorch twintig keer gebruik zonder en twintig keer met Imperial Plate Chest
      Dan doet Scorch met plate ongeveer driekwart van de schade
      En toont het personagevenster nog een vijfde van de crit

    @TC-6.363 @handmatig @companion
    Scenario: Een companion volgt dezelfde regels
      Gegeven "Ironmage" draagt Imperial Plate Chest, en "Ironhelper" op tester17 roept Ironmage op als companion
      Als de companion de oefenpop aanvalt
      Dan doen zijn spells ongeveer driekwart van de schade die ze zonder plate doen
