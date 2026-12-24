# language: nl
@p0_client @spells
Functionaliteit: Spells van de priest en de warlock

  Regel: Shadow Word: Death kaatst schade terug als het doelwit overleeft

    @TC-6.44a @auto @priest
    Scenario: Terugslag van Shadow Word: Death
      Gegeven personage "Backlash" heeft een Servant of Allistarj als doelwit
      Als ik Shadow Word: Death gebruik en het doelwit overleeft
      Dan verlies ik ongeveer een seconde later evenveel health als de spell deed

    @TC-6.44b @handmatig @priest
    Scenario: Geen terugslag als het doelwit sterft
      Gegeven personage "Backlash" heeft een zwakke vijand als doelwit
      Als ik het doelwit met Shadow Word: Death dood
      Dan verlies ik geen health door terugslag

  Regel: Power Word: Shield vangt schade op tot het schild op is

    @TC-6.45 @auto @priest
    Scenario: Het schild vangt de terugslag op
      Gegeven personage "Backlash" heeft Power Word: Shield op zichzelf
      Als ik Shadow Word: Death gebruik en het doelwit overleeft
      Dan vangt het schild de terugslag op
      En meldt het gevechtslog de schade als geabsorbeerd

    @TC-6.49 @auto @priest
    Scenario: Het schild vangt gewone klappen op
      Gegeven personage "Mender" heeft Power Word: Shield op zichzelf
      Als een vijand mij slaat
      Dan daalt mijn health niet zolang het schild staat
      En meldt het gevechtslog absorptie
      En verdwijnt het icoon zodra het schild op is

  Regel: Stenen en rituelen verbruiken soul shards

    @TC-2.5a @auto @warlock
    Scenario: Een Healthstone en Soulshatter kosten elk een soul shard
      Gegeven personage "Lifetap" heeft minstens twee soul shards
      Als ik een Healthstone maak en daarna Soulshatter gebruik
      Dan heb ik na elke spell een soul shard minder

    @TC-2.5b @auto @warlock
    Scenario: De cooldown van de Healthstone staat op het icoon
      Gegeven personage "Lifetap" heeft een Healthstone en is gewond
      Als ik de Healthstone gebruik
      Dan loopt er een cooldown van 2 minuten op het icoon

  Regel: Soulshatter halveert de dreiging

    @TC-2.5c @auto @warlock
    Scenario: Soulshatter op een vijand met dreiging
      Gegeven personage "Lifetap" heeft dreiging opgebouwd bij een oefendummy
      Als ik Soulshatter gebruik
      Dan toont ".threat" de helft van het eerdere getal

  Regel: Life Tap zet health om in mana

    @TC-2.5d @handmatig @warlock
    Scenario: Life Tap
      Gegeven personage "Lifetap" heeft minder dan volle mana
      Als ik Life Tap gebruik
      Dan daalt mijn health en stijgt mijn mana

  Regel: Groepsheals bereiken de hele groep

    @TC-6.65 @handmatig @priest @companion
    Scenario: Prayer of Healing en Holy Nova met een companion
      Gegeven personage "Massprayer" heeft "Frostring" als companion opgeroepen
      Als ik Prayer of Healing zonder doelwit gebruik
      Dan verschijnt een heal bij mij en bij de companion
      Als ik Holy Nova gebruik
      Dan krijgen de dummies om mij heen schade
      En verschijnt een heal bij mij en bij de companion

  Regel: Prayer of Mending geneest bij de volgende klap en springt verder

    @TC-6.90 @handmatig @priest @companion
    Scenario: Prayer of Mending springt naar een companion
      Gegeven personage "Mending" heeft "Traveller" als companion bij zich
      Als ik Prayer of Mending op mezelf gebruik
      Dan staat de buff er met 5 ladingen
      Als een vijand mij slaat
      Dan krijg ik 800 health terug
      En staat de buff met 4 ladingen op de companion
