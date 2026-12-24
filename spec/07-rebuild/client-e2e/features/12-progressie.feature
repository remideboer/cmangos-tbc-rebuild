# language: nl
@p0_client @custom @progressie
Functionaliteit: XP-progressie en de Hero-trainer

  Regel: Rares en elites geven meer XP

    @TC-4.1 @handmatig
    Scenario: XP van een rare
      Gegeven personage "Rare" en companion "Helper" staan bij Blackmoss the Fetid
      Als wij hem doden nadat ik de eerste klap gaf
      Dan krijg ik 6 XP

    @TC-4.2 @handmatig
    Scenario: XP van een elite
      Gegeven personage "Elite" en companion "Helper" staan bij Hogger
      Als wij hem doden nadat ik de eerste klap gaf
      Dan krijg ik 9 XP

    @TC-4.3 @handmatig
    Scenario: XP van een gewone vijand
      Gegeven personage "Elite" staat bij een gele gnoll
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
