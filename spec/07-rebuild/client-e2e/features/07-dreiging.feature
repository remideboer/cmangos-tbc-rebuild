# language: nl
@p0_client @dreiging
Functionaliteit: Dreiging (threat)
  Het commando ".threat" toont de dreigingslijst van de geselecteerde vijand.

  Regel: ".threat" toont elke aanvaller

    @TC-4.4 @auto
    Scenario: Dreigingslijst van een vijand
      Gegeven ik vecht samen met een companion en heb de vijand geselecteerd
      Als ik ".threat" typ
      Dan staat er per aanvaller een regel met naam, aantal en percentage
      En staat "has aggro" bij het doelwit van de vijand
      En heet mijn eigen regel "You"

    @TC-4.5 @auto
    Scenario: Dreigingslijst via een companion
      Gegeven mijn companion vecht met een vijand en ik heb de companion geselecteerd
      Als ik ".threat" typ
      Dan zie ik de lijst van de vijand waartegen de companion vecht

  Regel: Genezing geeft de helft van de echte winst als dreiging

    @TC-6.33 @auto
    Scenario: Jezelf genezen
      Gegeven personage "Mender" vecht met een Servant of Allistarj en is gewond
      Als ik Flash Heal op mezelf gebruik
      Dan stijgt mijn dreiging met de helft van de health die erbij kwam
      En stijgt mijn dreiging niet door een heal op volle health

    @TC-6.34 @auto @companion
    Scenario: Een companion genezen
      Gegeven personage "Votary" op tester32 heeft companion "Comforter", die met een Hulking Mountain Lion vecht, en ik heb niet geslagen
      Als ik Flash Heal op Comforter gebruik
      Dan staat "You" in de lijst met de helft van de genezen health

    @TC-6.35 @auto @companion
    Scenario: Een genezende companion krijgt dreiging
      Gegeven personage "Backlash" heeft companion "Mender" met de rol healer
      Als Mender mij tijdens het gevecht geneest
      Dan staat Mender in de lijst met de helft van de health die ik erbij kreeg

  Regel: Houdingen en buffs vermenigvuldigen dreiging

    @TC-6.36 @auto
    Abstract Scenario: Sunder Armor per houding
      Gegeven personage "Bulwark" staat in <houding>
      Als ik Sunder Armor op een Servant of Allistarj herhaal tot hij een keer raakt
      Dan is de dreiging van Sunder Armor <dreiging>, afgezien van eigen klappen

      Voorbeelden:
        | houding          | dreiging |
        | Defensive Stance | 390      |
        | Battle Stance    | 240      |

    @TC-6.37 @auto
    Abstract Scenario: Holy Shock en Righteous Fury
      Gegeven personage "Zealous" heeft Righteous Fury <stand>
      Als ik Holy Shock gebruik op een Servant of Allistarj
      Dan is de dreiging <factor> keer de schade

      Voorbeelden:
        | stand | factor |
        | uit   | 1,0    |
        | aan   | 1,6    |

    @TC-6.38 @handmatig @companion
    Abstract Scenario: Een tankende companion
      Gegeven companion "Bulwark" is uitgelogd in <houding> en heeft de rol tank
      Als Bulwark enkele klappen geeft
      Dan is zijn dreiging <factor> keer de schade uit het gevechtslog

      Voorbeelden:
        | houding          | factor |
        | Defensive Stance | 1,3    |
        | Battle Stance    | 0,8    |
