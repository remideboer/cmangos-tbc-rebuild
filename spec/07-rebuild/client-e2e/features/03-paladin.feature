# language: nl
@p0_client @spells @paladin
Functionaliteit: Spells en aura's van de paladin

  Regel: Holy Shock geneest een bondgenoot en beschadigt een vijand

    @TC-2.6a @auto
    Scenario: Holy Shock op jezelf en op een vijand
      Gegeven personage "Holyshock" heeft minder dan volle health
      Als ik mezelf selecteer en Holy Shock gebruik
      Dan stijgt mijn health met het bedrag van de heal
      Als ik een vijand selecteer en Holy Shock gebruik
      Dan verliest de vijand health

    @TC-2.6b @auto
    Scenario: Holy Shock op een companion met volle health
      Gegeven personage "Holyshock" heeft companion "Execute" opgeroepen en die heeft volle health
      Als ik de companion selecteer en Holy Shock gebruik
      Dan toont de client het volledige bedrag van de heal en niet 0

    @TC-2.6d @auto @companion
    Scenario: Holy Shock op een gewonde companion
      Gegeven "Shocker" op tester28 heeft "Bruised" als companion bij zich, die een Hulking Mountain Lion aanvalt en gewond raakt
      Als ik de companion selecteer en Holy Shock gebruik
      Dan staat de heal in het gevechtslog
      En stijgt de health van de companion

  Regel: Righteous Defense haalt vijanden weg bij een bondgenoot

    @TC-2.6c @auto
    Scenario: Righteous Defense neemt een vijand over
      Gegeven een vijand valt companion "Execute" aan
      Als ik de companion selecteer en Righteous Defense gebruik
      Dan kiest de vijand mij als doelwit

    @TC-2.6e @auto
    Scenario: Righteous Defense zonder aanvaller
      Gegeven niemand valt companion "Execute" aan
      Als ik de companion selecteer en Righteous Defense gebruik
      Dan toont de client "Target is in combat"
      En verandert geen enkel doelwit

  Regel: Heals tonen altijd het volledige bedrag

    @TC-6.32 @auto
    Scenario: Holy Shock en Holy Light op volle health
      Gegeven personage "Holyshock" heeft volle health
      Als ik Holy Shock en daarna Holy Light op mezelf gebruik
      Dan toont het gevechtslog beide keren het volledige bedrag
      En staat er alleen "critically heals" bij een echte crit

  Regel: Hammer of Justice verlamt vijanden die daar vatbaar voor zijn

    @TC-6.18 @auto
    Scenario: Hammer of Justice op een beer
      Gegeven personage "Hammer" vecht met een beer die terugslaat
      Als ik Hammer of Justice gebruik
      Dan staat de beer 3 seconden stil en slaat hij niet
      En vecht hij daarna verder

    @TC-6.22 @auto
    Scenario: Hammer of Justice op een immune golem
      Gegeven personage "Golemite" heeft een Harvest Golem als doelwit
      Als ik Hammer of Justice gebruik
      Dan verschijnt "Immune" in beeld
      En vecht de golem gewoon door

  Regel: Elke aura staat een keer op de houdingsbalk

    @TC-6.23a @auto
    Scenario: Geen dubbele aura's bij het inloggen
      Gegeven de extra actiebalk linksonder staat aan voor personage "Holyshock"
      Als ik inlog
      Dan staat elke aura precies een keer op de balk
      En verschijnt er geen Lua-fout

    @TC-6.23b @auto
    Scenario: Rangen in het spreukenboek
      Gegeven personage "Hallowed" heeft het spreukenboek open
      Als ik de aura's en Holy Light bekijk
      Dan staat van elke aura alleen de hoogste rang in het boek
      En staan van Holy Light alle rangen in het boek

  Regel: Consecration verbrandt wie op de gewijde grond staat

    @TC-6.68 @auto
    Scenario: Consecration tussen de dummies
      Gegeven personage "Hallowed" staat tussen de zes Theramore Combat Dummies
      Als ik Consecration gebruik
      Dan licht de grond onder mij acht seconden op
      En krijgen de dummies om mij heen elke seconde 64 schade
      En stopt de schade als het licht dooft
