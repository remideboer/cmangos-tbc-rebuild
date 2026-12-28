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

    @TC-4.6 @auto @zonder-klik
    Scenario: De lijst van de trainer
      Gegeven personage "Herotrain" heeft genoeg XP voor de eerste tier
      Als ik de training van Ilsa Corbin open
      Dan staan er alleen spells tot level 9
      En noemt de regel boven de lijst mijn XP, de prijs per spell en de volgende tier

    @TC-4.7 @auto @zonder-klik
    Scenario: Een tier kopen
      Gegeven personage "Herotrain" heeft genoeg XP voor de eerste tier
      Als ik de tier voor level 10 tot 19 koop en bevestig
      Dan gaat er 100 XP af en geen koper
      En toont de lijst ook spells van level 10 tot 18

    @TC-4.8 @auto @zonder-klik
    Scenario: Een spell kopen
      Gegeven personage "Herotrain" heeft de tier voor level 10 tot 19
      Als ik Battle Shout rang 2 leer
      Dan gaat er 24 XP af en is er geen koper betaald
      En blijven de tier en de XP na opnieuw inloggen bewaard

    @TC-4.9 @auto @zonder-klik
    Scenario: Te weinig XP
      Gegeven personage "Heropoor" heeft minder dan 100 XP
      Als ik de tier van 100 XP kies
      Dan staat er "Levels 10-19 cost 100 XP; you have", met daarachter mijn eigen XP
      En gaat er geen XP af

    @TC-4.10 @auto @zonder-klik
    Scenario: Betalen op level 70
      Gegeven personage "Herocap" is level 70
      Als ik de tier voor level 10 tot 19 en daarna een spell koop
      Dan betaal ik 10 gold voor de tier en de gewone koperprijs voor de spell

  Regel: Met vrij dragen draagt iedereen alles, en training maakt het bruikbaar

    @TC-6.358 @auto
    Scenario: Een mage van level 1 draagt een zwaard en een schild
      Gegeven "Everyone wears everything, with proficiency" staat aan en de wereld is daarna gestart
      En "Novice" op tester17 is level 1
      Als ik de Espadon, en daarna Shortsword en Worn Wooden Shield uit de rugzak aantrek
      Dan weigert het spel geen van de drie en staat geen item in het rood om zijn soort
      En staat Swords met 1/5 in het skillvenster, en Two-Handed Swords ook

    @TC-6.359 @auto @zonder-klik
    Scenario: Elke weapon master leert elke klasse alle wapensoorten vanaf level 1
      Gegeven de clientpatch is opnieuw geïnstalleerd en "Novice" staat bij Woo Ping
      Als ik de training open
      Dan staan alle wapensoorten en Shield in de lijst, hoewel ik een mage ben, ook maces, axes, bows, guns en wands, die Woo Ping in 2.4.3 niet heeft
      En kan ik One-Handed Swords, One-Handed Maces en Shield elk voor 10 silver leren
      En staan Swords en Maces daarna in mijn vaardigheden, want de client toont deze spreuken niet in het spreukenboek

    @TC-6.360 @auto
    Scenario: Een ongetraind wapen blijft op 5 en geeft geen crits
      Gegeven "Dabbler" op tester17 staat bij een oefenpop en leerde nooit een zwaard gebruiken
      Als ik Shortsword aantrek, op de pop sla tot Swords op 5 staat, en daarna nog twintig klappen
      Dan blijft Swords op 5/5 en is geen klap een crit
      En toont het personagevenster 0 procent kans op een crit zolang ik het zwaard draag
      En komt er een Shoot bij in het spreukenboek zodra ik Worn Shortbow aantrek

    @TC-6.361 @auto
    Scenario: Een mage met een schild kan niet casten
      Gegeven "Shieldmage" op tester17 is level 40 en draagt Worn Wooden Shield
      Als ik Frost Armor gebruik
      Dan mislukt dat met "You cannot cast with a shield before you learn War Caster."
      En lukt het nadat ik het schild heb uitgetrokken

    @TC-6.368 @auto
    Scenario: Met War Caster cast een mage met een schild
      Gegeven "Warcaster" op tester17 is level 40, kent War Caster en draagt Worn Wooden Shield
      Als ik Frost Armor gebruik
      Dan lukt dat
      En staat War Caster in het spreukenboek

    @TC-6.369 @auto @zonder-klik
    Scenario: De class trainer leert War Caster vanaf level 40
      Gegeven "Shieldmage" op tester17 staat bij Jennea Cannon en heeft 5 gold
      Als ik War Caster voor 1 gold leer en Worn Wooden Shield aantrek
      Dan lukt Frost Armor met het schild

    @TC-6.362 @auto
    Scenario: Plate kost een mage hit, crit en schade
      Gegeven "Ironmage" op tester17 staat bij de oefenpop
      Als ik Scorch twintig keer gebruik zonder en twintig keer met Imperial Plate Chest
      Dan doet Scorch met plate ongeveer driekwart van de schade
      En toont het personagevenster nog een vijfde van de crit

    @TC-6.363 @auto @companion
    Scenario: Een companion volgt dezelfde regels
      Gegeven "Ironhelper" op tester17 roept de gelijke mages "Platemage", die Imperial Plate Chest draagt, en "Clothmage" op
      Als zij samen met mij de oefenpop aanvallen
      Dan doen de spells van Platemage ongeveer driekwart van de schade die dezelfde spells van Clothmage doen
