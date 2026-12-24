# language: nl
@p0_client @quests @reizen
Functionaliteit: Quests, gesprekken, reizen en het spreukenboek

  Regel: Het inleveren van een quest start zijn script

    @TC-2.2 @handmatig
    Scenario: Scalding Mornbrew Delivery
      Gegeven personage "Mornbrew" kan "Scalding Mornbrew Delivery" inleveren
      Als ik de quest inlever
      Dan praat de NPC na 2 seconden en volgt een emote na 6 seconden
      En roept hij na 8 seconden "Oooooo hot hot hot!"

    @TC-2.3 @handmatig
    Scenario: The Defias Brotherhood
      Gegeven personage "Defias" kan "The Defias Brotherhood" inleveren bij Gryan Stoutmantle
      Als ik de quest inlever
      Dan zegt hij na 1 seconde iets

    @TC-6.8 @handmatig
    Scenario: Post na een quest
      Gegeven personage "Fisher" levert "The Family and the Fishing Pole" in bij Gubber Blump
      Als ik de brievenbus van Auberdine open
      Dan ligt er een leesbare brief met een Shiny Bauble
      En ligt de Shiny Bauble na het pakken meteen in mijn tas

    @TC-6.9 @handmatig
    Scenario: Get the Gnomes Drunk
      Gegeven personage "Pitcrew" kan "Get the Gnomes Drunk" inleveren
      Als ik de quest inlever bij de Gnome Pit Boss
      Dan zegt hij iets en worden de gnomes om hem heen na 1 seconde dronken

  Regel: Een gespreksoptie volgt haar voorwaarde

    @TC-2.10 @handmatig
    Scenario: De optie naar Theramore
      Gegeven personage "Gossip" heeft de quest "Return to Jaina" en ziet bij Archmage Malin de optie naar Theramore
      Als ik de quest verlaat
      Dan is de optie verdwenen

  Regel: Vluchten volgen hun route

    @TC-6.10 @handmatig
    Scenario: Vliegen op de Nether Drake
      Gegeven personage "Netherdrake" staat bij de Nether Drake
      Als ik "I'm ready to fly! Take me up, dragon!" kies
      Dan vlieg ik een ronde zonder zelf te sturen
      En sta ik aan het eind weer los op de grond

    @TC-6.11 @handmatig
    Scenario: Vliegen via een flight master
      Gegeven ik heb zonder uit te loggen met twee flight masters gepraat
      Als ik terugvlieg
      Dan volgt de vlucht de echte route
      En gaat het bedrag van mijn geld af

  Regel: Een hogere rang vervangt de oude rang

    @TC-6.24 @handmatig
    Scenario: Een hogere rang kopen
      Gegeven een ability met een lagere rang staat op mijn actiebalk
      Als ik bij mijn class trainer de hogere rang koop
      Dan verdwijnt de oude rang uit het spreukenboek
      En wordt de knop op mijn balk de nieuwe rang

    @TC-O.9 @handmatig
    Scenario: Het maximum van wapenskills
      Gegeven een nieuw personage
      Als ik enkele levels stijg
      Dan is het maximum van elke wapenskill meteen level maal 5
