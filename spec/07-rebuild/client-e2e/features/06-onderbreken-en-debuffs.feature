# language: nl
@p0_client @spells @auras
Functionaliteit: Casts onderbreken, buffs en debuffs

  Regel: Een onderbroken cast stopt en blokkeert de spreukschool

    @TC-2.11 @auto
    Scenario: Snap Kick onderbreekt een heal
      Gegeven personage "Knocked" cast Holy Light tijdens een gevecht met een Defias Bandit
      Als de Bandit Snap Kick gebruikt
      Dan stopt de cast en staat "Interrupted" rood in beeld
      En komt de heal niet

    @TC-2.11b @handmatig
    Scenario: Snap Kick gooit de speler omver
      Gegeven personage "Knocked" vecht met een Defias Bandit
      Als de Bandit Snap Kick gebruikt
      Dan valt mijn personage zichtbaar om

    @TC-6.25 @auto
    Scenario: Kick onderbreekt een vijand
      Gegeven een Defias Rogue Wizard cast Frostbolt op personage "Kicker" en toont een castbalk
      Als ik Kick gebruik en raak
      Dan stopt de castbalk
      En cast de wizard 5 seconden geen Frostbolt
      En slaat hij mij in die tijd

    @TC-6.26 @auto
    Scenario: Pummel blokkeert vuurspells van de speler
      Gegeven personage "Kicked" cast Fireball tijdens een gevecht met een Defias Knuckleduster
      Als de Knuckleduster Pummel gebruikt
      Dan stopt de cast met "Interrupted"
      En zijn alle vuurspells 5 seconden geblokkeerd
      En is Frostbolt wel bruikbaar

    @TC-6.16 @auto
    Scenario: Silence laat een caster vechten met zijn wapen
      Gegeven een Defias Rogue Wizard schiet een Frostbolt op personage "Hush"
      Als ik Silence gebruik
      Dan stopt de wizard met casten
      En loopt hij naar mij toe om te slaan

  Regel: Vijandelijke effecten staan bij de debuffs en eindigen vanzelf

    @TC-6.28 @auto
    Scenario: Frostbolt vertraagt de speler
      Gegeven personage "Chilled" is geraakt door een Frostbolt van een Defias Rogue Wizard
      Als ik wegloop
      Dan loop ik langzamer dan normaal
      En staat Frostbolt bij de debuffs en niet bij de buffs
      En loop ik na afloop weer op volle snelheid

    @TC-6.29 @auto
    Scenario: Sunder Armor stapelt
      Gegeven personage "Sundered" vecht met een Stonesplinter Digger
      Als Sunder Armor meerdere keren raakt
      Dan daalt mijn armor met 90 per stapel
      En toont het icoon het aantal stapels
      En is mijn armor na afloop weer het oude getal

    @TC-6.31 @handmatig
    Scenario: Debuffs verdwijnen bij de dood
      Gegeven personage "Sundered" heeft een debuff
      Als ik sterf en daarna herrijs
      Dan zijn de debuffs meteen weg en komen ze niet terug

  Regel: Een buff vernieuwen telt niet dubbel

    @TC-6.30 @auto
    Scenario: Dezelfde buff twee keer casten
      Gegeven ik heb mijn attack power of armor genoteerd
      Als ik Battle Shout of Frost Armor twee keer na elkaar cast en laat aflopen
      Dan stijgt de waarde een keer
      En is de waarde na afloop precies als voorheen

    @TC-O.7 @auto @companion
    Scenario: Een companion vernieuwt een weggehaalde buff
      Gegeven companion "Shifter" heeft "Stances" Mark of the Wild gegeven
      Als ik die buff wegklik
      Dan vernieuwt de companion hem, eerst op zichzelf en dan op mij
