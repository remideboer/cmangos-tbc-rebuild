Feature: 8606 companion identity feasibility fixture (wire only)
  @tp-comp-swap-001
  Scenario: Offline replay of the original round trip checks the wire only
    Given the original offline wire replay with a warrior and summoned mage
    When the lab presents the mage as the new player
    Then the client receives the mage's private fields and spell bar without leaving the map
    When the mage clears the first action button and the lab returns to the warrior
    Then the client receives the warrior's private fields and original action bar
    And only the mage saved the cleared button

  @tp-comp-swap-002
  Scenario: The one-way lab retains the previous player on the client
    Given an isolated warrior with a summoned mage and distinct wallets
    When the lab presents the mage as the new player
    Then the only object destroyed is the summoned pet and the mage becomes self
    And the human warrior is replaced by a female gnome with Fireball only in slot six
    And the lab refuses a return to the retained warrior without sending packets

  @tp-comp-swap-003
  Scenario: The interactive lab refuses the unsafe swap before dismissing Beryl
    Given Alder has summoned Beryl on the login-backed lab
    When the one-way replay is requested on the interactive lab
    Then the lab refuses without sending packets
    And Alder can still dismiss the original summoned Beryl

  @tp-comp-swap-004
  Scenario: Switch to a companion through normal logout and character selection
    Given Alder has summoned Beryl on the login-backed lab
    When Alder logs out to the character list with Beryl still summoned
    Then the summoned body is removed before logout completes
    When I select Beryl from the character list
    Then Beryl loads at her companion position with her own bags and spellbook
    And the human warrior is replaced by a female gnome with Fireball only in slot six
    When Beryl adds Fireball to slot one and logs out
    And I select Alder from the character list
    Then Alder loads with his own bags and original buttons
    And only Beryl has the extra Fireball button on a subsequent login

  @tp-comp-swap-005
  Scenario: Switch to a companion through loading transfer without character selection
    Given an isolated warrior with a summoned mage and distinct wallets
    When the lab begins a loading transfer into the mage
    Then the client receives transfer pending and new world without logout
    When the client acknowledges the worldport
    Then the client learns Beryl's name before any unit is created
    And Beryl is the local player with her bags and spellbook at the companion position
    And Alder is summoned as a companion
    And the human warrior is replaced by a female gnome with Fireball only in slot six
    And the client is told Beryl's name after her action bar

  @tp-comp-swap-006
  Scenario: Playing as the left companion keeps the lineup
    Given an isolated warrior with a summoned mage on the left and a priest on the right
    When the lab begins a loading transfer into the mage
    And the client acknowledges the worldport
    Then Beryl stands where she was, Alder is on her right, and the priest is still right of Alder
    And the client is told Beryl's name after her action bar
