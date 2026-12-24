# language: nl
@p0_client @spells @warrior
Functionaliteit: Abilities en houdingen van de warrior

  Regel: Execute werkt alleen op doelwitten onder 20% health en verbruikt alle rage

    @TC-2.1 @auto
    Scenario: Execute onder 20% health
      Gegeven personage "Execute" heeft rage en een oefendummy als doelwit
      Als de health van de dummy onder 20% zakt
      Dan licht de knop van Execute op, terwijl die boven 20% niet bruikbaar was
      Als ik Execute gebruik
      Dan doet Execute meer schade naarmate ik meer rage heb
      En is mijn rage daarna 0

  Regel: Charge brengt de warrior naar het doelwit

    @TC-2.4a @auto
    Scenario: Charge naar een oefendummy
      Gegeven personage "Execute" staat 10 tot 25 yard van een oefendummy
      Als ik Charge gebruik
      Dan ren ik naar de dummy en stop ik op slagafstand
      En begin ik vanzelf te slaan

    @TC-2.4b @auto
    Scenario: Een dodelijke klap herstelt de oefendummy
      Gegeven personage "Execute" slaat op een oefendummy
      Als een klap dodelijk zou zijn
      Dan staat de dummy meteen weer op volle health
      En is hij niet te looten
      En slaat hij niet terug

    @TC-2.4c @auto
    Scenario: Een oefendummy herstelt na rust
      Gegeven personage "Execute" heeft een oefendummy beschadigd
      Als ik 10 seconden niet sla
      Dan heeft de dummy weer volle health

  Regel: Last Stand geeft tijdelijk extra health

    @TC-2.4d @handmatig
    Scenario: Last Stand
      Gegeven personage "Execute" staat klaar bij de oefendummy's
      Als ik Last Stand gebruik
      Dan stijgt mijn health en mijn maximale health tijdelijk

  Regel: Reactieve knoppen zijn alleen kort na hun aanleiding bruikbaar

    @TC-6.3 @auto
    Scenario: Overpower na een dodge
      Gegeven personage "Overpower" slaat op een oefendummy en de knop is niet bruikbaar
      Als de dummy een klap ontwijkt
      Dan licht de knop van Overpower op
      En dooft de knop na 4 seconden of na gebruik

    @TC-6.4 @auto
    Scenario: Revenge na een dodge, parry of block
      Gegeven personage "Revenge" staat in Defensive Stance en wordt geslagen door een Defias Bandit
      Als ik een klap ontwijk, pareer of blok
      Dan licht de knop van Revenge op
      En dooft de knop na 4 seconden, ook als ik Revenge in die tijd gebruik

    @TC-6.5 @auto
    Scenario: Victory Rush na een kill
      Gegeven personage "Victory" vecht met een vijand die ervaring geeft
      Als ik de vijand dood
      Dan licht de knop van Victory Rush op
      En dooft de knop na 20 seconden of na gebruik

  Regel: Een gekozen houding is meteen zichtbaar en blijft staan

    @TC-6.39a @auto
    Scenario: Van Battle Stance naar Defensive Stance
      Gegeven personage "Bulwark" staat in Battle Stance
      Als ik Defensive Stance kies
      Dan toont de houdingsbalk alleen Defensive Stance als actief
      En staat Defensive Stance na een minuut nog steeds aan

    @TC-6.39b @auto
    Scenario: De houding blijft na opnieuw inloggen
      Gegeven personage "Bulwark" is uitgelogd in Defensive Stance
      Als ik opnieuw inlog
      Dan staat alleen Defensive Stance aan

  Regel: Een spell die een tweede spell start, geeft ook het gevolg daarvan

    @TC-6.56 @handmatig
    Scenario: Intercept verdooft het doelwit
      Gegeven personage "Interceptor" staat in Berserker Stance en heeft minstens 10 rage
      En een Theramore Combat Dummy staat op 8 tot 25 yards
      Als ik Intercept op de dummy gebruik
      Dan sta ik bij de dummy en krijgt die schade
      En staat de verdoving van Intercept 3 seconden op de dummy

    @TC-6.57 @handmatig
    Scenario: Bloodrage kost health en blijft rage geven
      Gegeven personage "Interceptor" heeft volle health en geen rage
      Als ik Bloodrage gebruik
      Dan verlies ik meteen ongeveer 711 health
      En heb ik meteen 10 rage
      En komt er in de volgende 10 seconden 10 rage bij

  Regel: Whirlwind en Cleave raken meer dan één vijand

    @TC-6.63 @handmatig
    Scenario: Whirlwind raakt vier vijanden en Cleave twee
      Gegeven personage "Whirler" staat in Berserker Stance tussen de zes Theramore Combat Dummies
      En heeft minstens 25 rage
      Als ik Whirlwind gebruik
      Dan verschijnt bij vier dummies schade of een misser
      En verlies ik zelf geen health
      Als ik een dummy aanval en Cleave gebruik
      Dan raakt de volgende klap die dummy en de dummy ernaast
