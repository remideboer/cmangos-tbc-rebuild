# language: nl
@p0_client @custom @worldsim
Functionaliteit: WorldSim, een levend wolvengebied en een wachtwissel

  Regel: Het wolvengebied telt en herstelt zijn dieren

    @TC-5.1 @auto
    Scenario: De stand opvragen
      Gegeven personage "Wolves" staat in het wolvengebied bij de Tower of Azora
      Als ik ".habitat" typ
      Dan staat er dat 25 van de 25 wolven leven

    @TC-5.2 @handmatig
    Scenario: Meldingen bij verlies
      Als ik als "Wolves" de wolven om mij heen dood
      Dan komt er een chatregel bij 12 levende wolven en een als er geen meer zijn

    @TC-5.3 @handmatig
    Scenario: Langzaam herstel
      Gegeven er zijn wolven dood en hun lijken zijn verdwenen
      Als ik ruim 100 yard weg ben en na 10 minuten terugkom
      Dan is er precies een wolf bij gekomen

    @TC-5.4 @handmatig
    Scenario: Geen herstel in zicht
      Gegeven er zijn wolven dood
      Als ik 10 minuten in het gebied blijf staan
      Dan verschijnt er geen wolf binnen 40 yard van mij

    @TC-5.5 @handmatig
    Scenario: Snel herstel met een commando
      Gegeven er zijn wolven dood en hun lijken zijn verdwenen
      Als ik ".habitat recover" typ
      Dan verschijnt er meteen een wolf die rondloopt en aan te vallen is

    @TC-5.6 @handmatig
    Scenario: De stand blijft na een herstart
      Gegeven ik heb enkele wolven gedood
      Als de worldserver herstart en ik ".habitat" typ
      Dan is de stand dezelfde als daarvoor

    @TC-5.7 @auto
    Scenario: Andere dieren tellen niet mee
      Als personage "Bearslayer" op tester33 een Young Forest Bear in de buurt doodt
      Dan verandert de stand van ".habitat" niet

    @TC-5.8 @handmatig
    Scenario: Wolven houden afstand
      Gegeven ik heb ".habitat reset" getypt en sta 50 tot 80 yard van de roedel
      Als ik enkele minuten kijk
      Dan verspreiden de wolven zich

    @TC-5.9 @handmatig
    Scenario: Jagen en terugkeren
      Als ik een wolf aanval en ontsnap
      Dan jaagt hij, keert hij terug en loopt hij daarna weer rond

  Regel: Twee wachten in Goldshire wisselen elkaar af

    @TC-5.10 @handmatig
    Scenario: De beginstand
      Als ik als "Sentry" op het plein van Goldshire kijk
      Dan staat een wacht naast Marshal Dughan en zit de andere voor de herberg

    @TC-5.11 @handmatig
    Scenario: De wissel met een commando
      Als ik ".guardpost relieve" typ
      Dan loopt de zittende wacht naar de post en salueren beiden
      En gaat de eerste wacht bij de herberg zitten

    @TC-5.12 @handmatig
    Scenario: De wissel op tijd
      Gegeven ".guardpost" noemt de minuten tot de wissel
      Als die minuten voorbij zijn
      Dan wisselen de wachten zonder commando

    @TC-5.13 @handmatig
    Scenario: De wissel buiten zicht
      Gegeven ik ben ruim 100 yard weg tijdens de wissel
      Als ik terugkom
      Dan staat de andere wacht op de post en verspringt niemand in beeld
