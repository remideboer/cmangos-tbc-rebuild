# language: nl
@p0_client @vijanden
Functionaliteit: Gedrag van vijanden en NPC's

  Regel: Sommige vijanden vluchten bij weinig health

    @TC-6.7 @auto
    Scenario: Een Razormane Water Seeker vlucht
      Gegeven personage "Runaway" vecht met een Razormane Water Seeker
      Als zijn health onder 15% komt
      Dan meldt hij dat hij wil vluchten
      En rent hij ongeveer 10 seconden weg zonder te slaan
      En komt hij daarna terug

    @TC-6.7b @auto
    Scenario: Een Venture Co. Logger vlucht
      Gegeven personage "Mender" vecht met een Venture Co. Logger
      Als zijn health onder 15% komt
      Dan rent hij ongeveer 10 seconden weg zonder aan te vallen
      En komt hij daarna terug

    @TC-6.14 @auto
    Scenario: De Water Seeker vlucht ook in een later gevecht
      Gegeven de Water Seeker is in een eerder gevecht al gevlucht en daarna gedood
      Als ik hem na zijn respawn weer onder 15% health breng
      Dan vlucht hij opnieuw

  Regel: Vijanden kiezen hun aanval naar de situatie

    @TC-6.15 @auto
    Scenario: Een caster houdt afstand
      Gegeven een Defias Rogue Wizard valt personage "Keepaway" op afstand aan
      Als ik blijf staan
      Dan schiet hij Frostbolts tot zijn mana op is
      En loopt hij daarna naar mij toe om te slaan

    @TC-6.17 @auto
    Scenario: Een vijand geneest zijn bondgenoot
      Gegeven personage "Ogreheal" vecht met een Mo'grosh Enforcer en een Mo'grosh Mystic
      Als de Enforcer door Shadow Word: Pain minstens 149 health mist
      Dan geneest de Mystic hem een keer met minstens 129 health

    @TC-6.41 @auto
    Scenario: Backstab komt alleen van achteren
      Gegeven een Defias Highwayman slaat personage "Backstab"
      Als ik hem aankijk
      Dan staat er geen Backstab in het gevechtslog
      Als ik mijn rug naar hem toe draai
      Dan staat Backstab wel in het gevechtslog

    @TC-6.42 @auto
    Scenario: Shield Bash wordt bewaard tot de speler cast
      Gegeven een Bloodscalp Warrior slaat personage "Pummeled"
      Als ik Fireball cast
      Dan gebruikt hij pas dan Shield Bash
      En wordt Fireball onderbroken

    @TC-6.53 @auto
    Scenario: Fire Shield van een elementaal
      Gegeven een Blazing Elemental slaat personage "Hotplate" en ik sla niet terug
      Als het gevecht duurt
      Dan krijg ik elke 3 seconden een beetje vuurschade
      En gaat dat door tot het gevecht voorbij is, ook na 30 seconden
      En verliest het elementaal zelf geen health

  Regel: Vijanden roepen of krijgen hulp

    @TC-6.43 @handmatig
    Scenario: Een Screecher roept een soortgenoot
      Gegeven personage "Screech" vecht met een van twee Sunscale Screechers
      Als die onder 30% health komt
      Dan valt de tweede Screecher mij aan

    @TC-6.46a @auto
    Scenario: De Dockmaster roept lijfwachten op
      Gegeven personage "Bodyguard" heeft de drie Defias Dockworkers gedood en is uitgerust
      Als ik de Defias Dockmaster aanval
      Dan verschijnen na anderhalve seconde drie Defias Bodyguards die mij aanvallen

    @TC-6.46b @handmatig
    Scenario: De lijfwachten verdwijnen weer
      Gegeven drie Defias Bodyguards zijn opgeroepen en het gevecht is voorbij
      Als er ongeveer twee minuten voorbij zijn
      Dan zijn de lijfwachten verdwenen

  Regel: Niet elke NPC valt uit zichzelf aan

    @TC-6.27 @auto
    Scenario: Een defensieve vijand vecht alleen terug
      Gegeven personage "Defensive" staat enkele seconden voor een Winterfall Runner
      Dan valt hij mij niet aan
      Als ik hem met Shadow Word: Pain raak
      Dan slaat hij terug

    @TC-6.13a @auto
    Scenario: De Servant of Allistarj blijft op 1 health
      Gegeven personage "Shackle" vecht met een Servant of Allistarj
      Als ik hem tot 1 health sla en nog doorsla
      Dan blijft hij op 1 health staan en slaat hij terug

    @TC-6.13b @handmatig
    Scenario: De Stone of Binding doodt de Servant
      Gegeven een Servant of Allistarj staat op 1 health
      Als ik op de Stone of Binding klik
      Dan sterft hij, telt hij mee voor "The Stones That Bind Us" en is hij te looten

  Regel: NPC's leven zichtbaar in de wereld

    @TC-6.40 @handmatig
    Scenario: Een generaal reageert op emotes
      Gegeven personage "Salute" heeft General Marcus Jonathan geselecteerd
      Als ik "/salute" typ
      Dan salueert hij terug
      Als ik "/wave" typ
      Dan antwoordt hij met een tekst

    @TC-6.47 @handmatig
    Scenario: Een groep loopt samen
      Gegeven personage "Schooltrip" loopt mee met Miss Danna in Stormwind
      Als ik een paar minuten kijk
      Dan blijven de zeven kinderen om haar heen lopen zonder te haperen

    @TC-6.51 @handmatig
    Scenario: Een slapende leeuwin staat op
      Gegeven personage "Sleepers" ziet drie slapende en twee lopende Savannah Prowlers
      Als ik een slapende aanval
      Dan staat zij op en vecht zij normaal

    @TC-6.52 @handmatig
    Scenario: Een leeuwin gaat weer slapen
      Gegeven een aangevallen Savannah Prowler keert terug naar haar plek
      Dan gaat zij daar weer slapen
      En slaapt zij na een respawn ook weer

    @TC-6.54 @handmatig
    Scenario: Een wachter met een eigen regel gebruikt ook de aanvallen van zijn soort
      Gegeven personage "Gatekeeper" staat bij Scarshield Sentry op de trap naar Blackrock Spire
      Als ik hem aanval
      Dan gebruikt hij in het gevecht Shoot, Slowing Poison of Multi-Shot
      En slaat hij niet alleen gewoon

    @TC-6.55 @auto
    Scenario: Een vijand houdt de buff die hij bij zijn verschijnen krijgt
      Gegeven een Searing Ghoul slaat personage "Scorcher" en ik sla niet terug
      Als het gevecht langer dan 40 seconden duurt
      Dan brandt zijn Fire Shield mij elke 3 seconden
      En verliest hij zelf geen health

    @TC-6.55b @handmatig
    Scenario: Een vijand krijgt zijn buff na een respawn terug
      Gegeven personage "Scorcher" heeft een Searing Ghoul gedood
      Als hij na ruim een uur weer verschijnt en ik met hem vecht
      Dan brandt zijn Fire Shield mij elke 3 seconden

    @TC-O.1 @handmatig
    Scenario: Namen en modellen van vijanden
      Als ik langs gnolls en murlocs in Elwynn en Defias in Westfall loop
      Dan heeft elke vijand de juiste naam en het juiste model

    @TC-O.2 @handmatig
    Scenario: Triggers zijn onzichtbaar
      Als ik langs de kanalen van Stormwind loop
      Dan zie ik geen trigger-NPC's en valt er geen enkele aan

    @TC-O.3 @handmatig
    Scenario: Een lopende NPC hervat zijn route
      Gegeven ik val een NPC met een looproute aan
      Als ik ontsnap
      Dan hervat de NPC zijn route
