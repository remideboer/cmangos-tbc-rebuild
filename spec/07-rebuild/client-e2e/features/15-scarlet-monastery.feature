# language: nl
@p0_client @dungeon @scarlet-monastery
Functionaliteit: Scarlet Monastery als eigen dungeon

  Regel: Vier vleugels vormen één dungeon

    @TC-9.1 @handmatig
    Scenario: De vier portalen
      Gegeven personage "Pilgrim" op tester27 staat voor het portaal van de Graveyard
      Als ik naar binnen ga, weer naar buiten loop en daarna de portalen van Library, Armory en Cathedral neem
      Dan kom ik telkens in de juiste vleugel aan
      En blijft een vijand die ik in de Graveyard heb gedood daar dood liggen of weg

    @TC-9.2 @auto
    Scenario: De dood van Interrogator Vishas
      Gegeven personage "Inquest" op tester27, van de Horde, staat in de Graveyard bij Vorrel Sengutz
      Als ik Interrogator Vishas dood
      Dan zegt Vorrel "Finally. The bastard got what he deserved."

    @TC-9.15 @handmatig
    Scenario: De gesloten deuren van Armory en Cathedral
      Gegeven personage "Pilgrim" heeft The Scarlet Key
      Als ik de gesloten deur van de Armory en die van de Cathedral aanklik
      Dan gaan beide open

  Regel: Herod vecht en wordt gewroken

    @TC-9.3 @auto
    Scenario: Het gevecht met Herod
      Gegeven personage "Challenger" op tester27 staat in de zaal van Herod
      Als ik hem aanval
      Dan roept hij met zijn stem "Ah - I've been waiting for a real challenge!"
      En gebruikt hij na ongeveer 7 seconden Cleave
      En draait hij na ongeveer 15 seconden rond met Whirlwind en roept hij "Blades of light!"
      En wordt hij onder 30 procent health eenmaal woest, met een oranje regel en "Light, give me strength!"

    @TC-9.4 @auto
    Scenario: De trainees van Herod
      Gegeven personage "Challenger" vecht met Herod
      Als ik hem dood
      Dan roept een Scarlet Trainee "The master has fallen!  Avenge him, my brethren!"
      En rennen twintig trainees binnen 6 seconden na elkaar de zaal in en vallen zij mij aan

  Regel: Arcanist Doan laat zijn bibliotheek ontploffen

    @TC-9.5 @auto
    Scenario: De bubbel en de ontploffing
      Gegeven personage "Bookworm" op tester27 vecht met Arcanist Doan
      Als zijn health onder 50 procent komt
      Dan krijgt hij een bubbel en roept hij een seconde later "Burn in righteous fire!"
      En toont hij een balk voor Detonation en doet hij tot het einde daarvan niets anders
      En krijg ik schade als ik blijf staan en niet als ik de zaal uit ren
      En gebeurt dit maar eenmaal

    @TC-9.6 @auto
    Scenario: Silence en Polymorph
      Gegeven "Bookworm" vecht met "Postulant" als companion tegen Doan, en Doan slaat Postulant
      Dan kan ik na ongeveer 8 seconden door Silence even geen spells gebruiken
      En verandert Doan mij na ongeveer 15 seconden in een schaap

  Regel: Mograine en Whitemane

    @TC-9.7 @auto
    Scenario: Mograine roept de kapel op
      Gegeven personage "Penitent" op tester33 staat in de kapel met "Verger", "Almoner", "Chaplain" en "Sexton" als companions
      Als ik Scarlet Commander Mograine aanval
      Dan roept hij "Infidels! They must be purified!"
      En komen de Scarlets uit de kapel op mij af
      En gebruikt hij Crusader Strike en Hammer of Justice

    @TC-9.8 @auto
    Scenario: Mograine valt
      Gegeven "Penitent" vecht met Mograine
      Als ik hem versla
      Dan ligt hij op de grond, stopt mijn aanval en kan ik hem niet selecteren of looten
      En blijf ik in gevecht
      En gaat de deur achter hem open en roept Whitemane "Mograine has fallen? You shall pay for this treachery!"
      En rent zij naar de kapel en valt zij mij aan met Holy Smite

    @TC-9.9 @auto
    Scenario: Whitemane brengt Mograine terug
      Gegeven Mograine ligt op de grond en ik vecht met High Inquisitor Whitemane
      Als haar health onder 50 procent komt
      Dan val ik in slaap en rent zij naar Mograine
      En roept zij "Arise, my champion!" en toont zij een balk voor Scarlet Resurrection
      En staat Mograine op met vrijwel volle health, roept hij "At your side, milady!" en geneest hij haar volledig
      En vechten daarna beiden

    @TC-9.10 @auto
    Scenario: Beiden verslaan
      Gegeven "Penitent" vecht met zijn vier companions, en Mograine en Whitemane vechten beiden na de opstanding
      Als ik eerst Whitemane en dan Mograine dood
      Dan blijven zij dood, heeft ieder een eigen buit en blijft de deur open

    @TC-9.11 @auto
    Scenario: Dominate Mind
      Gegeven "Penitent" vecht met vier companions na de opstanding tegen Whitemane
      Als het gevecht een minuut of langer duurt
      Dan neemt zij mij een keer over met Dominate Mind en krijg ik daarna de besturing terug
      Maar doet zij dat niet als ik alleen ben

    @TC-6.528 @handmatig
    Scenario: Na Dominate Mind kan ik weer aanvallen
      Gegeven "Penitent" slaat Whitemane met zijn wapen
      Als zij mij met Dominate Mind overneemt en ik daarna de besturing terugkrijg
      En ik weer aanval
      Dan slaat mijn personage weer met zijn wapen

    @TC-9.12 @handmatig
    Scenario: Een verloren gevecht
      Gegeven Mograine is gevallen en Whitemane vecht
      Als ik sterf en na een halve minuut terugkom
      Dan staan beiden weer op hun plek met volle health
      En is de deur van Whitemane dicht
      En begint het gevecht van voren af aan

  Regel: De Corrupted Ashbringer

    @TC-9.13 @auto
    Scenario: De kapel knielt
      Gegeven personage "Ashbearer" op tester27 staat bij de ingang van de kathedraal met de Corrupted Ashbringer in de hand
      Als ik binnenkom en door de tuin naar de kapel loop
      Dan gaat de deur van de kapel open en roept Mograine "Bow down! Kneel before the Ashbringer!"
      En zijn de Scarlets in de kapel vriendelijk

    @TC-9.14 @auto
    Scenario: Highlord Mograine
      Gegeven de kapel heeft geknield
      Als "Ashbearer" bij Commander Mograine gaat staan
      Dan spreekt hij mij binnen 10 seconden aan over het zwaard van zijn vader en knielt hij
      En loopt Highlord Mograine vanaf de deur naar hem toe
      En praten zij met elkaar en doodt de Highlord zijn zoon
