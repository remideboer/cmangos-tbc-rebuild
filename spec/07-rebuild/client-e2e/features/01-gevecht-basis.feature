# language: nl
@p0_client @gevecht
Functionaliteit: Basisregels van gevechten
  Als speler wil ik dat klappen, aanvalskracht en de gevechtsstatus kloppen,
  zodat gevechten verlopen zoals in de 2.4.3-client bedoeld is.

  Regel: Klappen kunnen missen, ontweken worden en critten

    @TC-6.1a @handmatig
    Scenario: Execute critt vaak op de oefendummy
      Gegeven personage "Execute" (level 70) staat voor een Theramore Combat Dummy van level 1
      Als ik tien keer Execute gebruik terwijl de dummy onder 20% health is
      Dan is ongeveer 7 van de 10 treffers een crit met dubbele schade
      En mist geen enkele klap

    @TC-6.1b @handmatig
    Scenario: Een laag personage mist soms
      Gegeven personage "Overpower" (level 8) staat voor een oefendummy
      Als ik enkele minuten gewone klappen geef
      Dan toont het gevechtslog af en toe een miss of een dodge, elk ongeveer 1 op 28 klappen

    @TC-6.1c @handmatig
    Scenario: Armor verlaagt fysieke schade
      Gegeven een eigen personage vecht met een vijand van level 8 tot 10
      Als ik gewone klappen geef
      Dan is de schade per klap duidelijk lager dan de schade op het karakterscherm

  Regel: Aanvalskracht volgt uit level, strength en agility

    @TC-6.48 @handmatig
    Scenario: Attack Power staat op het karakterscherm
      Gegeven personage "Bulwark" heeft het karakterscherm open
      Als ik de hamer uittrek en weer aandoe
      Dan is Attack Power ruim boven 0
      En daalt de schade zonder hamer
      En staat met hamer dezelfde schade er weer als daarvoor

  Regel: De gevechtsstatus volgt de vijanden die nog vechten

    @TC-6.12 @auto
    Scenario: Een aanval zet de speler zichtbaar in gevecht
      Gegeven een vijand valt mijn personage aan
      Als ik naar mijn portret kijk en probeer uit te loggen
      Dan staat het gevechtsicoon meteen bij mijn portret
      En wordt uitloggen geweigerd
      En verdwijnt het icoon na het gevecht

    @TC-6.50 @auto
    Scenario: De speler blijft in gevecht zolang een tweede vijand slaat
      Gegeven personage "Victory" vecht met twee vijanden
      Als ik een vijand dood en de andere laat doorslaan
      Dan blijf ik in gevecht
      En komt er geen health terug
      En ga ik pas na de dood van de tweede vijand uit gevecht
      En stijgt mijn health daarna weer

    @TC-6.98 @handmatig @paladin
    Scenario: Een teruggekeerde vijand houdt de speler niet in gevecht
      Gegeven personage "Hammer" staat bij een Young Forest Bear
      Als ik de beer dood
      Dan ga ik binnen een seconde uit gevecht
      Als ik wacht tot de beer terug is en in zijn buurt een andere vijand dood
      Dan ga ik weer binnen een seconde uit gevecht
      En gebeurt hetzelfde als een companion meevecht en de laatste klap geeft

    @TC-6.70 @auto
    Scenario: Wie aangevallen wordt, slaat niet vanzelf terug
      Gegeven personage "Idler" wordt geslagen door een Venture Co. Logger
      Als ik niets doe
      Dan sta ik in gevecht maar slaat mijn personage niet
      Als ik Fireball gebruik
      Dan slaat mijn personage na de cast nog steeds niet
      Als ik met rechts op de Logger klik
      Dan begint mijn personage te slaan

    @TC-3.3 @handmatig
    Scenario: Een extra vijand wijzigt mijn doelwit niet
      Gegeven personage "Deadmines" slaat op een vijand
      Als een tweede vijand bij het gevecht komt
      Dan blijf ik op mijn eigen doelwit slaan
