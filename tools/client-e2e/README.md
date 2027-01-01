# Automated client tests

Runs rows of the client test list in the real 8606 client: starts `wowme.exe`, logs in, enters with the character of the
test, presses its normal action buttons and compares what the client shows with the expectation.

```powershell
powershell -ExecutionPolicy Bypass -File tools\client-e2e\run-client-test.ps1 -Test 2.1 -Runs 3
```

`-DryRun` shows login, character, keys and plan of a test and starts nothing.

Needs: auth and world running, `TestAccount.Enable = 1`, `DebugMcp.Enable = 1`, no client open and nobody online.
The running world must have the commit that the test names; the script stops otherwise. It also stops when the world runs
without `tbcnav.dll`, or when `world.log` says `Navigation: NOT loaded` after its last start: then enemies do not walk around
obstacles. A world from before 32a2c66c writes no such line; for that one only the library counts. `start-world.ps1` starts the
world with it and checks that. Do not start the world from Git Bash yourself: its own libraries keep `tbcnav.dll` out.

| Part | Does |
|---|---|
| `tests/<name>.ps1` | One test: character, steps with their keys, what to watch, expected result, what it does not prove |
| `run-client-test.ps1` | Start, login, key messages to the window, cleanup. Results in `logs/client-e2e/<run>/` |
| `write-plan.ps1` | Turns a test into the plan of the add-on |
| `ClientE2E/` | Observer add-on: records facts, takes the pictures. Presses nothing, judges nothing |
| `evaluate.ps1` | Compares the record with the test: `PASS`, `FAIL` or `INCONCLUSIVE` |
| `start-world.ps1` | Starts the world with the path library and checks that it is loaded |
| `start-auth.ps1` | Starts auth; like the world, it stays when the Claude app ends or updates |
| `detached.ps1` | Starts a program outside the Windows job of the Claude app, used by both |
| `walk-up.ps1`, `cooldown-reset.ps1`, `kill-xp.ps1`, `dummies.ps1` | Parts that several tests share |
| `pace.ps1` | How long the runner holds `W`, `Q` and `E`: `W:1400` is the distance of 1.4 seconds at 7 yards a second, whatever `runSpeed` of `inspect_player` is |
| `company.ps1` | For a test with `Company = $true`: what the world says of the companions twice a second (yards away, mount, in a fight), behind the packets |
| `raid-of-ten.ps1` | The first steps of `6.415` to `6.417`: four companions, a raid, five more |
| `scenarios.csv`, `scenario.ps1` | What each test needs from the world, and the refusal of a test that failed the check before a round |
| `navigation.ps1` | Reads the `Navigation:` line of the last start |
| `setting.ps1` | Reads the `Setting:` line of the last start; a test with `Setting` refuses to run when that is not on |
| `blows.ps1` | Which packets are new since the last look, for a test that compares the combat log with the server |
| `tick-errors.ps1` | Counts the ticks that the world broke off during a run. A test then gives no verdict; one with `Ticks` fails |
| `check.lua`, `evaluate-check.ps1` | Test the observer and every evaluation without a game |

| Test | Checks | Seconds | Again without a world restart |
|---|---|---|---|
| `2.1` | Execute below 20%, rage to 0, more rage is more damage | 300 (estimate) | yes |
| `2.4` | Charge: run, stop, own swing; dummy whole after a lethal blow and after 10 quiet seconds, never hits back | 240 | yes |
| `2.5-healthstone` | Making a Healthstone costs a shard | 65 | no, the stone stays |
| `2.5-cooldown` | A used Healthstone heals; the next one shows a cooldown of 2 minutes | 60 | yes, after 2 minutes |
| `2.5-threat` | Soulshatter costs a shard and halves `.threat` | 110 | yes, after 5 minutes |
| `2.6-alone` | Holy Shock on an enemy and on yourself | 110 | no |
| `2.6-companion` | Holy Shock on a whole companion and a whole paladin shows the full heal; Righteous Defense takes its enemy over | 120 | yes |
| `2.7-preparation`, `2.8-coldsnap`, `2.8-readiness` | Preparation, Cold Snap and Readiness make other spells ready again | 25 | after 10 minutes |
| `2.11` | Snap Kick stops the cast, "Interrupted" on the screen, no heal | 60 to 190 | no, if the character died |
| `4.1`, `4.2`, `4.3` | Experience for a rare (6), an elite (9) and an ordinary (3) yellow enemy; the companion Helper kills it. In `4.1` also row 6.149: Helper walks around the hill to the enemy by itself (D-31) | 50 | after the respawn; the rare after a new start of the world |
| `6.2` | Rows 6.2 and 2.7a: Shiv puts Crippling Poison on the target at once. Row 6.76: the worn weapon is soulbound and the poison asks nothing | 100 | yes |
| `6.3` | Overpower lights up after a dodge of the dummy, goes out by itself and after use | 200, at most 600 | yes |
| `6.4` | Revenge lights up after an own dodge, parry or block, goes out by itself after 4 seconds, and using it does not change that | 130 | after the respawn of the bandit |
| `6.5` | Victory Rush lights up after a kill, goes out after use and by itself after 20 seconds. Row 6.50: a kill does not end the fight with the second enemy | 130 | after the respawn of both |
| `6.7` | An enemy runs away at 15% health, strikes nobody meanwhile and comes back | 140 | after 5 minutes |
| `6.7-logger` | Row 6.7b: the same with the Venture Co. Logger, whose rule is in the database snapshot of November | 100 | yes, it stays alive |
| `6.12` | Swords in the portrait with the first blow, no logout, and gone after the fight | 60 | after the respawn of the Logger |
| `6.13` | Row 6.13a: the Servant of Allistarj stays at 1 health and strikes on | 100 | yes |
| `6.14` | The same enemy runs away again in the next fight | 140 | only after `6.7` |
| `6.15` | The wizard keeps its distance until its mana is gone, then walks up and strikes. Row 6.242: its Frostbolt does 17 to 26 | 330 | after the respawn of the wizard |
| `6.16` | Silence stops a cast, 5 seconds without a spell, the wizard walks up | 110 | after the respawn of the wizard |
| `6.17` | A Mystic heals the wounded Enforcer for 129 or more | 120 | yes, if the Enforcer lives |
| `6.18` | Hammer of Justice: 3 seconds without blows or steps, then the bear fights on | 130 | after the respawn of the bear |
| `6.19` | Entangling Roots: the bear stays away, and comes afterwards | 120 | after the respawn of the bear |
| `6.20` | Polymorph: no blows as a sheep, damage ends it, the bear fights on | 110 | after the respawn of the bear |
| `6.21` | Rows 6.21a to c: Sap from Stealth, Sap refused in the fight, Gouge | 140 | after the respawn of the wizard |
| `6.22` | Hammer of Justice shows "Immune" on a golem, which strikes on | 110 | after the respawn of the golem |
| `6.25` | Cast bar of the wizard, Kick, 5 seconds without Frostbolt | 130 | after the respawn of the wizard |
| `6.26` | Pummel stops Fireball, fire waits 5 seconds, Frostbolt works | 130 | no, if the character died |
| `6.27` | A Winterfall Runner attacks only after it is struck | 60 | no, the character dies |
| `6.28` | Frostbolt is a debuff, halves the speed, full speed afterwards | 150 | after the respawn of the wizard |
| `6.29` | Sunder Armor is a debuff, takes 90 armor each time, up to five times, with Seal of Righteousness on, and the old armor comes back | 240 | after the respawn of the enemy |
| `6.30` | Bloodrage puts 10 rage on the bar; Battle Shout twice counts once, and the attack power is the old one afterwards | 155 | yes |
| `6.33` | A heal raises threat for half of the health gained, at full health for nothing | 150 | after the respawn of the enemy |
| `6.36` | Threat of Sunder Armor: 240 in Battle Stance and 390 in Defensive Stance | 190 | yes |
| `6.41` | The Highwayman uses Backstab only from behind | 75 | after the respawn |
| `6.42` | The Bloodscalp Warrior keeps Shield Bash until a cast, and stops it | 80 | after the respawn |
| `6.44` | Rows 6.44 and 6.45: Shadow Word: Death costs the priest as much a second later; Power Word: Shield takes that | 90 | yes, after 30 seconds |
| `6.37` | Righteous Fury: 1.6 times the threat for holy damage, once for a swing | 160 | when Righteous Fury is gone |
| `6.39` | A stance stays highlighted for a minute | 150 | yes |
| `6.39-relog` | and is still there after a new login | 60 | only right after `6.39` |
| `6.46` | A Defias Dockmaster calls three bodyguards after the pull, and they attack | 210 | after 5 minutes |
| `6.49` | A small Power Word: Shield takes blows, the log says absorbed, the icon goes when it is used up | 45 | yes |
| `6.53` | Fire Shield of a Blazing Elemental burns its enemy every 3 seconds, not itself | 100 | yes |
| `6.55` | The same of a Searing Ghoul, which casts it at its spawn: it still burns after 45 seconds | 140 | yes |
| `6.56`, `6.57` | Intercept stuns for 3 seconds; Bloodrage costs 711 health and gives 10 rage and then 10 more | 80, 60 | `6.57` first; `6.56` moves the character |
| `6.58` | Rows 6.58 and 6.59: Stealth past a Plaguehound Runt, and Vanish out of the fight. Row 6.121 first: the cooldown of Stealth begins when it ends | 170 | no, it moves the character |
| `6.60` | Blink costs 470 mana and moves the mage 20 yards, who walks on from there. Row 6.104; right after `6.56` also 6.78 and 6.106 | 55 | no, it moves the character |
| `6.61` | A new hunter has 200 Rough Arrows in the slot and shoots at once | 80 | no, it moves the character |
| `6.62` to `6.65`, `6.68` | The number of targets of Frost Nova, Arcane Explosion, Cone of Cold, Whirlwind, Cleave, Chain Lightning, Prayer of Healing, Holy Nova and Consecration between six dummies | 65 to 90 | yes; `6.62` moves the character |
| `6.66` | Arcane Missiles: 5 seconds, five missiles, a step stops it | 75 | no, it moves the character |
| `6.69` | Blows move the bar of Fireball back, shorten Arcane Missiles and end the cast of the Hearthstone | 150 | yes; it first waits up to 6 minutes for its health |
| `6.70` | Who is attacked strikes back only after an order to attack | 80 | no, it moves the character |
| `6.71` | Teleport: Ironforge: a cast of 10 seconds, one rune, Ironforge | 70 | no, it moves the character |
| `6.74` | Shadowstep ends behind the target with the face to it: Backstab works at once | 60 | no, it moves the character |
| `6.77` | The window of the target closes after a kill, also while a second Dockworker fights on (D-25). Needs the add-on CompanionPartyBar | 185 | after the respawn of the Dockworkers, 5 minutes |
| `6.98` | The fight ends after a kill, also beside an enemy that came back after 3 minutes, and with a companion (D-26) | 360 | after half an hour |
| `6.99`, `6.102` | Aimed, Steady and Arcane Shot do the damage of the bow and take an arrow; Auto Shot waits while the hunter walks | 150, 165 | `6.99` after some minutes, for the mana; `6.102` moves the character |
| `6.100` | Throw does the damage of the thrown weapon, which wears | 140 | yes |
| `6.101` | A wand shoots every 1.7 seconds until another spell or a step | 150 | no, it moves the character |
| `6.103` | Heroic Strike of a Razormane Defender does 38 to 50 | 190 | yes |
| `6.107` | Sinister Strike with a fast sword. Row 6.105: Evasion adds 50% to Dodge | 170 | after 5 minutes |
| `6.110`, `6.111` | Thunderfury strikes by itself; Flurry Axe gives extra blows | 185, 250 | `6.110` first; `6.111` changes the weapon |
| `6.112` | Flurry comes with a critical blow, makes three blows faster and goes; Deep Wounds bleeds | 95 | yes |
| `6.114` | Lightning Shield strikes back three times and is gone | 70 | yes, when the character lives |
| `6.115` | Seal of Command strikes 2 to 13 times in a minute | 90 | yes |
| `6.116` | Rows 6.116, 6.117 and 6.143: the bars of Fireball and Frostbolt, Presence of Mind, Clearcasting, and pressing again during a cast (D-30) | 160 | after 3 minutes |
| `6.118` | Heroic Strike costs 12 rage | 55 | yes |
| `6.119` | Shadow Word: Pain lasts 24 seconds; Inner Focus makes one spell free | 75 | after 3 minutes |
| `6.120` | Cold Blood makes the next Eviscerate critical | 55 | after 3 minutes |
| `6.148` | An enemy that kills the companion goes on with the player and keeps its wounds (D-32) | 130 | no, the character can die |
| `8.1` | The Ruins of Ahn'Qiraj alone at level 8, a minute long. Row 8.2: heroic below level 70 | 205 | no, it stays inside |
| `3.8` | Rows 3.8 and 3.9: Mr. Smite stuns everybody below 66% and 33% and walks to his chest; a companion goes on afterwards | 165 | no |
| `3.10` | VanCleef calls two Blackguards below half his health | 130 | no |
| `7.11` | Rows 7.11 and 7.12: Thundershock for 5 seconds, once in 30; Arugal's Curse for 10 seconds. Some runs also show row 6.199: he fights on from afar | 160 | no |
| `9.3` | Rows 9.3 and 9.4: Herod with Cleave, Whirlwind and his rage below 30%; twenty trainees avenge him | 330 | no |
| `9.5` | Rows 9.5 and 9.6: Doan with Silence, Polymorph on who is not his target, and once Detonation below 50% | 340 | no |
| `9.7` | Rows 9.7, 9.8, 9.9 and 9.11: Mograine calls the chapel, falls, and Whitemane brings him back; Dominate Mind | 390 | no |
| `9.10` | Mograine and Whitemane die for good | 330 | no |
| `9.13` | Rows 9.13 and 9.14: the chapel kneels for the Corrupted Ashbringer, and the Highlord speaks with his son | 460 | no |
| `5.1` | `.habitat` says 25 of 25 wolves, and one less after a kill | 90 | after 10 minutes, when the wolf is back |
| `6.125` | Rows 6.125, 6.126 and 6.128: gems, the bonus of the sockets, a meta gem, the tooltip of a set | 110 | no, the gems are set |
| `6.135` | Pick Lock on a box in the bags, and a box that is too hard | 95 | no, the box is gone |
| `6.136` | A clam opens by itself and has its meat inside | 75 | no, the clam is gone |
| `6.139` | Pick Pocket from Stealth: money, no fight, empty the second time | 100 | after 10 minutes |
| `6.140` | Rows 6.140 and 6.141: Disenchant and Prospecting, and what they refuse | 135 | no, the knife and ore are gone |
| `6.170` | Rows 6.170 and 6.171: Dire Bear Form and Cat Form in the character window | 100 | yes, after leaving the form |
| `6.174` | At most 10 rage after a change of stance; damage and critical strike of each stance | 95 | yes, after a minute |
| `6.184` | Rows 6.186 and 6.184: a mount, `/dismount`, and what ends Stealth | 125 | after a minute |
| `6.189` | Rows 6.189 and 6.190: Divine Shield, Forbearance, Blessing of Protection | 185 | after 5 minutes |
| `4.4` | Rows 4.4 and 4.5: `.threat` names the player and the companion with a share, also with the companion selected | 130 | after a minute |
| `6.40` | General Marcus Jonathan answers a wave | 55 | yes |
| `6.43` | A Sunscale Screecher below 30% health calls the other one | 180 | after the respawn |
| `6.48` | Attack power, and the damage with and without the hammer | 70 | yes |
| `6.91` | The spell damage of two rings in the character window and in Fire Blast | 110 | after a minute |
| `6.90` | Prayer of Mending: five charges, 800 health at the first blow, and on to the companion with four | 120 | after the respawn |
| `6.92` | Crusader on a sword: the tooltip, strength for 15 seconds, 60 at level 70 (row 6.332). Row 6.93: a sharpening stone gives 12 damage | 330 | no, the sword is enchanted |
| `6.93` | The enchant and the stone are there after a new login | 45 | only right after `6.92` |
| `6.95` | Spell haste: Fireball and its bar take 3.2 seconds | 95 | after a minute |
| `6.96` | A quiver: a shot every 2.52 seconds | 110 | after a minute |
| `6.97` | Defense, dodge, parry and block, and less of it without the greaves | 55 | when the greaves are on again |
| `6.113` | Romulo's Poison and Haste of two trinkets, Haste not twice in 20 seconds | 320 | after a minute |
| `6.122` | A talent for daggers counts only with a dagger | 55 | when the sword is back |
| `6.123` | Demonic Embrace: 87 stamina, 4180 health | 50 | yes |
| `6.124` | The health of the talent is there at once after a new login | 50 | only right after `6.123` |
| `6.127` | Four parts of Gladiator's Battlegear: Intercept waits 25 seconds | 110 | after a minute |
| `6.132` | A helm "of the Champion": the tooltip, and what is lost without it | 55 | when the helm is on again |
| `6.151-preparation`, `6.151` | Talents learned, and still there after a new login; 61 points together | 65, 50 | in this order; the talent is learned once |
| `6.147` | A pole and a lure raise Fishing to 145; without a pole it refuses | 65 | after 10 minutes, with the pole back |
| `6.150` | Blackmoss comes to a hunter who shoots once and stands still, and does not heal | 110 | after the respawn |
| `6.172` | Travel Form is 40% faster, and gives the own speed and the mana bar back | 75 | yes |
| `6.173` | A druid that logs out as a cat comes back as one | 50 | only right after `6.172` |
| `6.177-preparation`, `6.177` | All the mana is there at once after a new login | 50, 50 | yes, in this order |
| `6.211` | Shield Block ends with the first blow it blocks | 170 | after the respawn; moves the character |
| `6.185` | The buff of food goes with the first step | 60 | yes |
| `6.191` | A fall of 41 yards takes half of the health | 60 | no, it moves the character |
| `6.191-slow` | The same fall with Slow Fall takes nothing | 70 | no, it moves the character |
| `6.192` | Lava burns for 600 every 2 seconds; Fire Ward takes the first burns | 75 | no, it moves the character |
| `6.193` | The bar for the breath, a fifth of the health when it is empty, and air at the surface | 120 | no, it moves the character |
| `6.195` | A Heckling Fel Sprite resists parts of Fireball, and nothing of Frostbolt | 95 | after the respawn |
| `6.196` | Row 6.196: an enemy six levels higher resists about half of the spells. Row 6.197: its blows are frost, and Frost Ward takes them | 110 | no, the character can die |
| `6.198` | Mark of the Wild gives 368 armor, 28 of it from agility | 65 | yes |
| `6.200` | Terrify: 4 seconds without control, without blows, and then the keys work again | 520 | no, it moves the character |
| `6.201` | Spell Reflection sends one Fireball back | 200 | no, it moves the character |
| `6.202` | The icon of Leader of the Pack stays in every form (D-40) | 70 | yes |
| `7.1` | Shadowfang Keep: Arugal appears at the entrance, speaks four lines in 15 seconds and leaves | 130 | after a new start of the world |
| `7.1-again` | On a second visit he stays away | 85 | only right after `7.1`, within half an hour |
| `7.10` | Archmage Arugal from a distance: Void Bolt every 3 to 5 seconds, a first teleport after 22 seconds or later, that stops the running bolt | 130 | after a new start of the world |
| `6.1b` | A character of level 8 misses now and then, and a dummy dodges now and then: 500 blows, counted by the client and by the server. The record keeps level, skill, hit rating, talents and what `inspect_player` says about the chance to miss | 790 | yes |
| `6.23b` | Every aura of a paladin once in the book, and Holy Light eleven times | 50 | yes |
| `6.35` | A companion that heals gets half of the health as threat | 130 | yes |
| `6.44b` | Shadow Word: Death does nothing to the priest when the target dies of it | 65 | after the respawn |
| `6.94` | 8% spell crit in the character window, and a critical spell does 1.5 times the damage | 170 | yes |
| `6.133` | Greaves of Regeneration give 18 health in 5 seconds in a fight | 95 | yes |
| `6.152` | Mangle gives the attack for the bear and for the cat | 120 | no, the talents stay learned |
| `6.204` | The imp comes, follows, throws Firebolt from a distance and takes the blows | 110 | yes |
| `6.205` | The voidwalker takes its place, walks to the tiger, strikes and comes back | 130 | yes |
| `6.208-preparation`, `6.208`, `6.208-gone` | The voidwalker is back after a login, and not after Dismiss | 185 | in this order, nobody else in between |
| `6.206` | A tiger that is tamed becomes the pet with full health, and follows | 110 | no, the tiger is gone |
| `6.212` | Level and class are looked at; a sword for two hands sends the shield to the bag; two swords fit | 60 | after a new start of the world |
| `6.213` | In a fight the trousers stay on, but the weapon can be changed | 90 | no, it leaves another sword in the hand |
| `6.214` | Rows 6.214 and 6.215: the icon of Lightning Shield counts 3, 2, 1; Earth Shield heals at most once in 3 seconds and counts from 6 | 140 | after the respawn |
| `6.306` | Sunder Armor can miss or be dodged: no stack, and most of the rage back. 6.364: never out of range on the slope | 290 | yes |
| `6.309` | Gas in Naxxramas hurts who only stands there, without a fight | 70 | no, the character dies |
| `6.315` | Rupture lasts 8 seconds with one combo point and 16 with five; Envenom lights up with Deadly Poison and uses it up | 220 | yes, with poison left |
| `6.316` | Conflagrate is dark without Immolate and takes it away | 85 | yes |
| `6.317` | Rows 6.317 and 6.318: Swiftmend needs a Rejuvenation; Ferocious Bite takes all the energy | 200 | yes |
| `6.321` | A Judgement leaves the Enduring Judgement of a trinket | 420 | after its mana |
| `6.323` | A dead pirate brings reputation with Booty Bay and costs some with the Bloodsail Buccaneers | 150 | after the respawn |
| `6.324` | The same reputation after a new login, right after `6.323` | 45 | yes |
| `6.327` | A mana potion gives 700 to 900, not always the same | 420 | no, it takes three of the five |
| `6.330` | Every Arcane Blast is faster and dearer, three times | 80 | yes |
| `6.310` | A warrior gains rage from the blows he takes | 130 | yes, when he lives |
| `6.311` | Shamanistic Rage gives mana back with some blows | 130 | after its cooldown |
| `6.312`, `6.312-relog` | A demon has a name of its own, and keeps it, also after a login | 250 | in this order |
| `6.313` | Rows 6.313 and 6.319: one seal at a time, and the Judgement of the last; Blessing of Light | 170 | yes |
| `6.329` | Devastate brings Sunder Armor and grows with it; Shield Slam counts the shield | 210 | yes |
| `6.331` | Hemorrhage gives a combo point and leaves its debuff | 80 | yes |
| `6.336` | Basic Campfire asks for no wood | 90 | yes |
| `6.340` | Earth Sapta at the Shaman Shrine gives Sapta Sight | 60 | yes, five times |
| `6.343` | The Dragonmaw disguise on Netherwing Ledge; nobody attacks | 60 | yes |
| `6.344` | The citizens of Caer Darrow only show with the Spectral Essence | 90 | yes |
| `6.350` | The combat log names each Judgement after its seal | 400 | after its mana |
| `6.221` | Four totems, one of each element; a second one of earth takes the place of the first | 80 | yes |
| `6.222` | The aura of a totem ends forty yards away, is there again nearby, and goes with the totem | 130 | yes |
| `6.224` | Windfury Totem now and then gives a second blow, with Flametongue Totem every blow burns | 190 | yes |
| `6.225` | Cleanse takes the slow of Frostbolt away before its 2 seconds are over, and leaves Blessing of Might | 220 | yes |
| `6.226` | The shaman puts a spell on the hammer: Windfury strikes twice more, Flametongue burns with every blow, Rockbiter makes it heavier | 300 | yes |
| `6.232` | Seed of Corruption bursts among a group: the curse goes, and everybody near takes shadow damage at once | 90 | yes |
| `6.236` | Reflective Shield: who strikes a Power Word: Shield gets half of what it took | 230 | yes |
| `6.246` | Health Funnel heals the demon and costs health every second | 220 | yes |
| `6.250` | Mana Feed: Life Tap gives the imp as much mana as the warlock | 130 | yes |
| `6.249` | A tiger that dies of Drain Soul gives experience, a Soul Shard and, with the talent, 15 percent of the mana | 270 | yes |
| `6.253` | Rampage comes after a critical blow, and the number on the buff grows with every next one, to 5 at most | 250 | yes |
| `6.259` | Fire Elemental Totem brings an elemental that fights along | 120 | once in 20 minutes |
| `6.259-earth` | The same for Earth Elemental Totem | 120 | once in 20 minutes, and 2 minutes after `6.259` |
| `6.264` | Aspect of the Viper gives mana every 5 seconds, and more the less there is. Without the Snake Trap: a dummy does not walk | 200 | yes |
| `6.265` | Touch of Weakness answers one blow and is gone; Shadowguard answers three, at most one in 3 seconds | 230 | yes |
| `6.266` | A campfire burns who stands in it, every 3 seconds, and stops when he leaves. 6.365: always the same amount | 90 | yes |
| `6.287` | Talbuk Strike throws the paladin back and ends the cast of Holy Light | 300 | yes |
| `6.288` | Holy Shield hurts the enemy with every block, and never with an own blow | 250 | yes |
| `6.337` | Noggenfogger and Savory Deviate Delight each change the player | 100 | yes |
| `6.339` | The axe that is thrown hurts and starts the fight. Row 6.338: the Shrink Ray makes the tiger small, or now and then something else | 190 | yes |
| `6.347` | Vial of the Sunwell saves up a little of every heal, and its use lets all of it go | 100 | yes |
| `6.351` | Enslave Demon: a Lesser Felguard walks along with its spells on the bar. 6.352: sent away, it attacks the warlock | 180 | yes |
| `6.355` | Mind Control: the keys move the wizard and not the priest; the client names the wizard as its mover | 230 | yes |
| `O.7-preparation` | Puts Mark of the Wild on the first button of `Shifter`, for `O.7`; proves nothing by itself | 40 | yes |
| `O.7` | A companion gives its buff again after the player took it away | 95 | after `O.7-preparation` |
| `6.216` | A second Polymorph sets the first sheep free, which comes for the mage | 150 | after the respawn of the bear |
| `6.217` | The voidwalker gains and loses the health of the gear of its warlock | 145 | yes |
| `6.218` | The imp learns Firebolt rank 4 from a grimoire | 80 | no, the book is used up |
| `6.219` | Also rows 6.218 and 6.304, right after `6.218`: the imp knows that after a login; Blood Pact and Fire Shield | 245 | no, the books are used up |
| `6.220` | A paladin has one aura and one blessing at a time | 90 | yes |
| `6.227` | Combustion grows and ends after three critical spells, which burn on and give mana back | 150 | after its cooldown |
| `6.228` | Shadow damage heals the priest and gives mana | 150 | after the respawn |
| `6.230` | Judgement of Wisdom gives mana and stays while the paladin strikes; Judgement of Light takes its place | 200 | yes |
| `6.231` | Seal of Blood costs a tenth of its damage; Holy Vengeance grows to five and the Judgement counts it | 270 | yes |
| `6.234` | Fire Vulnerability grows to five, and Fire Blast does 15% more | 190 | yes |
| `6.320` | Zandalarian Hero Charm: twelve applications, one for every spell; Six Demon Bag throws a random spell | 230 | yes, after the cooldown of the trinkets |
| `6.322` | Scorch does not do the same damage every time | 250 | yes |
| `6.235` | Hunter's Mark stays and makes Auto Shot stronger | 200 | yes |
| `6.239` | Mind Blast does 15% more in Shadowform | 130 | after the respawn |
| `6.240` | Master of Subtlety stays in Stealth and six seconds after it | 80 | yes |
| `6.241` | Every Fireball (Rank 1) is within its tooltip, and they differ (D-50) | 130 | after the respawn of the bear |
| `6.243-preparation` | Brings `Shifter` back beside the dummies after `O.7` or `6.303`; proves nothing by itself | 60 | yes |
| `6.243` | Cyclone lasts 6, 3 and 1.5 seconds, then "Immune", and 6 again after a pause | 160 | yes |
| `6.244` | Rows 6.244 and 6.284: three Lifebloom heal three times as much and end with a big heal; from bear to cat to Moonfire | 185 | yes |
| `6.245` | Curse of Agony does more with every four ticks | 120 | after the respawn |
| `6.248` | Conjure Water and Conjure Food put water and bread in the bag | 90 | yes |
| `6.256` | Shadowfiend strikes, gives mana with every blow and leaves after 15 seconds | 130 | after its cooldown |
| `6.258` | The Water Elemental has its bar, throws Waterbolts and leaves after 45 seconds | 140 | yes |
| `6.282` | Charge and Hamstring are refused in Defensive Stance; in Battle Stance Hamstring works | 150 | yes |
| `6.283` | A Fireball fails when the mage has turned away | 100 | yes |
| `6.297` | The client draws the portrait of a companion again and again, and stays (D-46) | 110 | yes |
| `6.300` | Half an hour of fighting beside a companion: the client stays (D-47) and the combat log goes on (row O.5) | 1930 | yes |
| `6.303-preparation`, `6.303` | A companion takes over the changed action bar, and a spell that stays keeps its autocast. Right after `O.7` | 100 | in this order |
| `6.358` | A mage of level 1 wears a sword for two hands, and a sword and a shield; the skills begin at 1 of 5 | 60 | after a new start of the world |
| `6.360` | A weapon that nobody taught stops at 5 and never crits; a bow brings its Shoot | 380 | after a new start of the world |
| `6.361` | A mage with a shield cannot cast and hears why; without it Frost Armor works | 80 | yes |
| `6.362` | In plate Scorch does three quarters of its damage and a fifth of the critical chance is left | 330 | yes |
| `6.363` | Of two equal mages as companions the one in plate does three quarters of the damage | 240 | yes |
| `6.368` | A mage that knows War Caster casts with a shield | 60 | yes |
| `6.254` | A Soulstone in the window after a death: up on the same place, with 400 health and 700 mana | 260 | after a new start of the world |
| `6.255` | Reincarnation: up with a fifth of the health, and the Ankh is gone | 140 | after a new start of the world |
| `6.280` | A hunter as companion shoots Arcane Shot every time that it is ready | 150 | yes |
| `6.281` | A rogue as companion saves five combo points for Eviscerate | 180 | yes |
| `6.285` | A mage as companion: five Arcane Missiles, and nothing else in between | 150 | yes |
| `6.290` | A warrior as companion: Execute below 20 percent, for all its rage | 220 | yes |
| `6.291` | A rogue as companion interrupts a wizard with Kick, and only then | 150 | after the respawn of the wizard |
| `6.292` | Life Tap from the bar of a companion, and never by itself | 160 | yes |
| `6.328` | Mangle gives a combo point, and Shred on it does 30% more | 200 | yes |
| `6.341` | A ghost falls 40 yards and keeps its 1 health (D-51) | 160 | after a new start of the world |
| `6.377` | Five logouts: no slow tick for the save, no lost save, and the same place, money and items after each login | 75 a run | yes, with `-Runs 5` |

Times are estimates. In a client these passed: `2.1`, `2.4`, `2.6-alone`, `2.7-preparation`, `2.8-coldsnap`, `2.8-readiness`, `6.3`,
`6.15`, `6.16`, `6.18`, `6.19`, `6.20`, `6.22`, `6.25`, `6.26`, `6.28`, `6.29`, `6.33`, `6.36`, `6.37`, `6.39`, `6.39-relog`, `6.41`, `6.44`,
`6.46`, `6.49`, `7.1`, `7.1-again`, `7.10`, and row 6.50 within `6.5`.

The round of 24 December on a4bda200 gave no pass on the others. Server faults, which the scripts now catch or avoid:

| Test | Fault of the server |
|---|---|
| `6.53` | Fire Shield goes out after 30 seconds (D-20), repaired in 7bdd38d4 |
| `2.5-cooldown` | A new Healthstone shows no cooldown (D-21), repaired in aec49411 |
| `6.30` | Bloodrage does not send the new rage (D-22), repaired in d19462ae; the script checks it and gets the rage for the shouts from blows |

Script faults, repaired since but not yet run in a client:

| Test | Why | Changed |
|---|---|---|
| `6.2` | The client asked whether the poison may bind the weapon (D-24, repaired in aec49411) | The key also answers a question |
| `6.5` | The second enemy was of level 1 and gave a level 8 no experience, or stood too far away | Victory is of level 5; the script walks up to the second enemy; a kill without experience gives no verdict |
| `6.7-logger` | It fled within 10 yards, and only the distance was measured | The emote is recorded; no blows without distance gives no verdict |
| `6.12` | The fight began in the loading screen, before the first key | More time for the logout, also a refusal in the chat; a fail needs the request on the server |
| `4.2`, `4.3` | Nobody within range | The character walks up |
| `4.1` | Two enemies killed the character in the loading screen | A start place on the other side of Blackmoss |
| `6.17` | A wall stood between the character and the Mystic | A start place between the Mystic and an Enforcer |
| `6.21` | The wizard was not found in front | Smaller turns, with a step forward now and then |
| `6.27` | The Runner had walked off | The character walks up to it |
| `6.42` | The mage died before the step with the cast | The quiet part is now the loading screen |

After the round of 24 December on c5d0cfce, every place and level below was tried outside the client first:

| Test | What went wrong | Now |
|---|---|---|
| `4.1` | The hunter of level 4 died of Blackmoss (13), and had no arrows in the slot | Level 13; the slot is filled |
| `4.2` | Hogger is at one of six places, chosen at the start of the world | Old Icebeard in Dun Morogh, who walks past |
| `4.3` | Shared the mage and the place of `4.2` | A character of its own, Ordinary, at a gnoll that stands alone |
| `6.5` | Victory Rush was dodged once | It is pressed again; level 7 with mail |
| `6.12` | The Logger was still fighting after `6.7-logger` | A character of its own, Brawler, at another Logger |
| `6.14` | `6.7` left the character with its back to the enemy | It walks up first |
| `6.17`, `6.55` | Two ogres killed a level 30, the Ghoul a level 40 | Level 60 with plate; level 70 |
| `6.21` | The wizard saw the rogue of level 10 | Level 20, behind it |
| `6.27` | The Runners walk a route and were gone | The character waits on the route; plate |
| `6.42` | The login failed once | The runner starts the client a second time |
| `2.5`, `2.6-alone`, `6.53` | Another enemy can join | Lifetap at the dummies; Holyshock and Hotplate at a quieter place |
| `2.11`, `6.4`, `6.22`, `6.25`, `6.28`, `6.42` | The character could come close to death | Higher level or mail |

An attacked character no longer strikes back by itself (fe786336). Every script that needs a blow presses `/startattack`; `2.4` uses
that Charge starts the attack. Blows push a cast back (bbce5674), so `2.11` asks for its heal every 5 seconds.

`2.6-companion` ran once on 3ae64f82 and failed on a heal of 0 for a whole companion; 807f08b5 repairs that.

Order after a start of the world: place Holyshock, `2.6-companion`, `2.5-healthstone`, `2.5-threat`, `2.4`,
`2.1`, `2.11`, `6.3`, `6.18`, `6.26`, `6.25`, `6.19`. `6.18` and `6.19` share a bear: leave time for a respawn. `2.6-alone` needs
Holyshock at its own enemies: run it after another start of the world, before Holyshock is placed.

### Ready for the next round

Round twenty-four: `6.249` and `6.406`, on a world that has just started. `6.408-self` comes right before `6.408`, and `6.409-on`,
`6.409-off` and `6.409` follow each other: the second login reads what the first one left.
`6.377` needs `-Runs 5`; the runner counts in `world.log` what the saves did.
In `6.341`, `6.255` and `6.254` the player has to die. `Watch.life` makes the observer go on after that: it records alive, dead or ghost,
health and mana, whether the player falls, and the two buttons of the window (`popup`). The conditions are `dead`, `ghost` and `alive`.
The three stand near a Magma Elemental in Searing Gorge; the first two are dead within ten seconds after the login.
The world has `FreeEquipment.Enable = 1` and the client the patch with War Caster; write that with each result.
`6.212` stays out: with the setting on it fails rightly.

A character keeps the place and the view where it stopped, until the world starts again. A repeat in the same round begins there, with the health and
the mana that were left. That works for who stands still, and seldom for who walks up to an animal.

An animal that was killed comes back after an hour (a Young Stranglethorn Tiger, a Quillfang Ravager, a Lesser Felguard, a talbuk), so in one
round it is there once. Around the old place live three tigers, for the Demonist and the Embracer; the Totemic and the Tinkerer now stand 24 yards
from another one. A client that is closed in a fight leaves its character in the world, where it can die: of two tests of one
character the fight without a logout comes last.

`walk-up.ps1 -Ahead` is for an animal that walks about 20 to 35 yards ahead. Played against the server without a client it finds the
tiger 59 of 60 times; turning on the spot found it 4 of 24 times.

`6.253` waits: two critical blows with enough rage before the tiger dies are luck. `6.356` first asks for a tamed animal, `6.357` can only
be seen, `6.353` asks for an administrator and `6.354` for an hour.

The quests with an escort (`6.370` to `6.375`) stay manual: they begin when the player takes the quest, for that the NPC has to be
clicked, and a quest that is in the log at the login has no NPC that walks. `6.293` (both hands) stays manual too: the combat log
does not tell with which hand a blow was struck. `6.294` and `6.296` wait: alone in the rehearsal the shaman put down one totem only.

The Scarlet Monastery (step 9): `9.1` (a portal to another wing), `9.12` (to die and come back) and `9.15` (a click on a door) stay manual,
and of the scripts everything in `NotProven`. `Penitent` and `Bookworm` have level 42 and 40: every level beyond the second above the boss
makes seven percent more of its spells miss, so a level 70 never sees Silence, Polymorph or Dominate Mind. In `9.7` more than forty Scarlets
join the two leaders. `Penitent` lives through that with two healers, as long as Consecration and Righteous Fury keep them off the healers.

### New in round twenty-eight

The world needs a new start before the round; most of these can be done once.

| Test | What | Seconds | Place in the round |
|---|---|---|---|
| `6.476` | A companion does not appear behind a wall (D-86): Holy Light reaches her, at the wall and on the square | 130 | |
| `6.477` | Of two healers one heals a light wound, both heal a heavy one; Life Tap makes the wounds | 150 | |
| `6.478` | A tiger that is called Cat is named Mimi, once, and stays Mimi after Dismiss Pet and Call Pet (D-87) | 100 | last, after `6.420` and `6.421` |
| `6.273`, `6.273-relog` | A wolf in the stable of Erma, out of it and in again; still there after a login | 220, 90 | behind each other |
| `6.274` | A companion that comes and goes leaves the own pet as it was | 110 | after `6.273-relog` |
| `6.178-preparation` | Haggler offers baubles, cloth and a gem in the auction house | 130 | before the next two |
| `6.181` | Bidder looks only for Trade Goods, and turns the order of the prices around | 100 | before `6.178` |
| `6.178` | Bidder buys the baubles for 1 gold and gets mail | 90 | |
| `6.325` | Gunther Weller gives five percent off to who is Friendly | 130 | |
| `6.153` | Loganaar takes the talents back for 1 gold, and asks 5 gold the next time | 150 | |
| `6.108` | Piter Verance repairs a sword and a breastplate | 80 | |
| `6.24` | Heroic Strike rank 2 takes the place of rank 1 on the bar and in the book | 90 | |
| `6.471` | Shadow Word: Death costs a companion as much as the dummy, and never under half of its health | 130 | |
| `6.379` | Calvin Montague gives up instead of dying, and has the reward | 140 | |
| `6.10` | The Nether Drake flies a round and puts the player down again | 170 | |

New for round 29:

| Test | What | Seconds | Order |
|---|---|---|---|
| `6.479` | Two healers take turns for 45 seconds; Life Tap makes the wounds | 140 | |
| `6.487` | Divine Spirit brings mana back faster, and a fight without spells does not slow it down (D-88) | 170 | |
| `6.488` | Frenzied Regeneration turns at most 10 rage a second into health (D-89) | 230 | |
| `6.421` | Also row 6.489: the wild tiger that `6.420` tamed is back (D-90) | 200 | an hour or more after `6.420` |

The column `round` of `scenarios.csv` has the order of round 29: what round 28 did not decide and `6.379`, with `6.420` and
`6.178-preparation` for what comes after them. `6.369` needs the client patch of D-91 and is left out without it. `6.421` needs an hour after `6.420`. A round is at most an hour and a half. During this round a second client with somebody
else was open, see "After round twenty-nine".

New for round 30:

| Test | What | Seconds | Order |
|---|---|---|---|
| `6.493b-before`, `6.493b` | Bidder has the letter of 6.178, and after a new start of the world the new Bidder has none (D-95) | 30 and 30 | the last before the second start, and after it |
| `6.491` | Two clients. Defender fights on in Theramore while Horizon logs in where nobody was since the start and rides 700 yards (D-93) | 430 | first, before anybody comes to the Shimmering Flats |

Round 30 is the first one on the split spell code and with the normal run of 7 yards a second, so it goes through every system once. `6.473`, `6.107`, `6.115` and
`6.487` made room for the three tests of the run and for `6.172`, without which `6.173` says nothing; they passed before. The column `round` of `scenarios.csv` has the order:

1. `6.491` and what round 29 did not decide: `6.472`, `7.7`, `9.7`, `6.325`. The first four need a new start of the world.
2. Away from Theramore, while `6.300` plays in Theramore as if it were the player (see "Playing during a round"): spells `6.225`, `6.214`; companions `6.476`,
   `6.479`; a pet `6.206`; quests `6.464`, `6.465`, `6.379`; a trainer `6.24`; auction house and mail `6.178-preparation`, `6.181`, `6.178`; the Deadmines `3.8`.
3. The normal run: `6.460`, `6.461` and who follows, `6.462`. In Theramore fights and spells: `2.1`, `6.63`, `6.301`; login and logout `6.172`, `6.173` and `6.377 -Runs 5`; the hearthstone `6.433`.
4. `6.409-on`, `6.409-off`, `6.493b-before`, a new start of the world, `6.409`, `6.493b`: what the login of a player has comes from the database then, and a
   character that was made anew does not get the mail of the one before it (D-95).

`building-files.ps1` reads for `6.491` what `world.log` says since the test began: which files were read and for whom, whether the world itself had to wait
for one, and slow ticks that were more than half for creatures, sessions or companions. A definition with `Files = $true` gets that. A pause that only the client saw is
`INCONCLUSIVE`: another client that starts takes the disk and the processor.

New for round 31:

| Test | What | Seconds | Order |
|---|---|---|---|
| `6.500` | The imp of a warlock trainer is friendly and does not strike (D-97) | 100 | |
| `6.512b` | Bilgerat falls from the gangway and nobody strikes through the floor (D-101) | 60 | |
| `6.494` | Also `6.495`: a healer that is attacked goes to the tank, and the tank takes over | 140 | needs the whole chapel: after a second start of the world, never after `9.7` |
| `6.496` | Threat goes down with Fade and comes back after ten seconds (D-96) | 150 | |
| `6.497`, `6.498` | A walking character runs in a fight; with the box of `RunInCombat` off it does not | 200 and 180 | one of them after the second start: both fight the same Defias Cutpurse |
| `6.501` | A companion in need drinks a potion | 330 | |
| `6.502`, `6.503`, `6.505` | An elixir and food; better gear, also row 6.504; the junk of a companion | 90, 110, 90 | in this order, once after a start |
| `6.507` | The player gets Well Fed, with stamina and spirit (D-98, D-102) | 70 | once an hour |
| `6.510`, `6.511`, `6.509` | A companion with full bags refuses; the trade window; giving on the portrait | 90, 130, 90 | once after a start; `6.509` only without `6.511` before it, for both give the same food away |

Round 31 has these and the five that round 30 did not decide: `6.472`, `7.7`, `9.7` with row 9.10, `3.8` and `6.377 -Runs 5`. It begins with `6.491` (D-93), and after a second start of the
world come `6.494` and `6.498`; those two have no place in the column `round`, because the check of the round does not know a second start.
`6.498` needs the add-on `RunInCombat`. `6.503`, `6.509`, `6.510` and `6.511` need the `CompanionPartyBar` of `content/addons`. Without them these say `INCONCLUSIVE`.
By hand stay `6.499` (the launcher), `6.504` and `6.508` as far as they need the mouse, `6.506` (loot of a boss) and `6.512`.

**Nine out of ten.** A script that has to win its fight (`strike` in `scenarios.csv`) is played ten times by `ClientScenarioTest`, each time with other
blows and with the pace of the runner, and has to win nine of them. Round 27 lost the chapel of `9.7` after two rehearsals that went well: without
Consecration the group loses there ten times out of ten, with it seven out of ten were won, and since the warrior has Mortal Strike and Whirlwind ten
out of ten. `mvn -f pom.xml test -pl tbc-tests -am -Dtest=ClientScenarioTest -Dclient.rows=9.7,7.7` plays the rows you name.
The same seed does not always give the same fight; why is not found yet.

The rehearsal walks around walls like the running server when it finds the navigation library: `-Djava.library.path=<folder of tbcnav.dll>` in
`JAVA_TOOL_OPTIONS`, and on Windows without the `mingw64/bin` of Git in the PATH. Its line `REHEARSAL` says which of the two it is. Only for this class: `MMapManagerTest` expects that the library is not there. Without those paths the
chapel is easier than in the client: fourteen of the 42 Scarlets go home after ten seconds. A script that has to win its fight needs nine of ten with paths.
`-Dclient.pace=0.6` also walks as slowly as the runner does among many enemies.

### New in round twenty-seven

Conversations; the world needs a new start before the round, because most of them can be done once. `Scripts.Enable = 1` for `6.464` and `6.465`,
`FreeEquipment.Enable = 1` for `6.359` and `6.369`, `Hero.TrainerXp.Enable = 1` for `4.6` to `4.10`.

| Test | What | Seconds | Order |
|---|---|---|---|
| `2.10` | The option to Theramore of Archmage Malin goes away with the quest | 100 | |
| `4.6` | The list of the trainer before a tier is bought | 70 | first of the four |
| `4.7` | The tier of level 10 to 19 for XP | 80 | after `4.6` |
| `4.8`, `4.8-relog` | Battle Shout rank 2 for XP, and all of it is there after a new login | 80, 70 | after `4.7` |
| `4.9` | Not enough XP for the tier | 80 | |
| `4.10` | On level 70 tier and spell cost copper | 90 | |
| `6.326` | A quartermaster refuses who is Neutral | 70 | |
| `6.359` | A mage of level 1 learns weapons and Shield from Woo Ping | 100 | after `6.358` |
| `6.369` | War Caster from the class trainer, and Frost Armor with a shield | 100 | after `6.361` |
| `6.389`, `6.389-relog` | Alchemy with its first recipes | 80, 50 | |
| `6.392` | Wool once, Runecloth again and again | 150 | |
| `6.445` | A third profession without a question of the client | 70 | |
| `6.456` | The whole flight map of the Alliance, and the flight to Light's Hope Chapel | up to 780 | |
| `6.458` | A flight master of the other side says why he does not fly | 60 | |
| `6.459` | From Area 52 to Shattrath as a Horde character | up to 480 | |
| `6.464` | The conversation with Shav Cutiss from a script | 100 | first of the two |
| `6.465` | His riddle, a quest from a file | 150 | after `6.464` |
| `6.466`, `6.466-relog` | A paladin learns Judgement and two ranks of Seal of Righteousness | 110, 80 | |
| `6.467`, `6.467-relog` | Journeyman Miner | 70, 30 | |
| `6.472` | VanCleef does not notice somebody behind the wall of his cabin, does at the open side, and follows around the corner | 130 | after a new start of the world |
| `6.473` | Fireball and the wand of a mage do not go through that wall, and do arrive from the open side | 150 | after a new start of the world |
| `6.474` | The familiars in the cave of the Valley of Trials follow around corners and up a slope | 150 | after a new start of the world |
| `6.475` | An NPC that is too far away, hostile or dead opens no window (D-82), and a shop from nearby does | 210 | after a new start of the world |
| `6.446` | A blacksmith learns the Truesilver Gauntlets from Grumnus Steelshaper | 80 | after a new start of the world |
| `6.421` | The tiger attacks on its order while Outfitter stays, and the other way round; the pet bar stays of the tiger | 200 | after `6.206`, which tames the tiger without Outfitter, so that no earlier test can lose the companion; at least an hour later, for the wild tiger is back then: the first and the last of the round |

Again, with another script since round 26: `6.34`, `6.251`, `6.439`, `6.468`, `6.469`, `7.5`, `7.7`, `9.13` and `9.7`, each after a new start of the world.

A case with a `-relog` script passes only when both pass. The second refuses to judge when another login came in between.

### New in round twenty-six

| Test | What | Seconds | Again without a restart |
|---|---|---|---|
| `5.7` | A dead bear changes nothing in `.habitat` | 200 | after the respawn of the bear |
| `6.34` | Who heals a companion is on the list of the enemy, for half of the health | 150 | yes |
| `6.54` | A Scarshield Sentry uses Shoot, Slowing Poison or Multi-Shot | 90 | no, if the character died |
| `6.279` | Two orders on the bar of a companion: Vampiric Embrace on the enemy, then Power Word: Shield on me | 110 | after half a minute |
| `6.295`, `6.296`, `6.298` | On a click a companion lays Explosive Trap, enchants its weapon, and calls Blizzard over several enemies | 100, 120, 100 | yes |
| `6.299` | Rows 6.299 and 6.302: Prayer of Healing of a companion heals us both, on a click and by itself as healer | 160 | yes |
| `6.439` | Blessing of Sacrifice on a companion hurts the paladin, until Divine Shield | 150 | after 5 minutes |
| `6.468` | A bite of a lion sets the cast bar of a companion back, and between the bites it gets casts done | 120 | yes |
| `6.469` | A lion five levels higher crushes a companion, which hits it with glancing blows | 130 | yes |
| `7.5`, `7.7` | Both prisoners speak when Rethilgore dies; Arugal calls when Fenrus dies, and four voidwalkers come | 140, 220 | no |
| `9.2` | Vorrel is glad that Vishas is dead | 160 | no |
| `9.7` | Rows 9.7 to 9.11, now with four companions and to the end. `9.10` has no script of its own any more | 520 | no |

`6.251` has a character of its own, so it fits in one round with `6.294`. `6.415` types `.companion raid on`; `6.416` and `6.417` send what the menu sends.
In `scenarios.csv` a last column names the companions that come along in the check before a round, with their role.
Since D-79 (nobody dodges or parries a blow in the back) somebody between several enemies is hit harder: `Shipmate` of `3.8` got plate.

With `targetCasts` the add-on writes the cast bar of the target, and a blow of or on the watched companion tells `glancing` and `crushing`.

`6.462` runs again with a stricter rule. On build eb8a8af it passed on the distance alone, and in the client the companion ran and stood still by
turns (D-80). With `Company = 'pace'` the runner asks the world for the places of everybody some seven times a second, with the time on the clock
of the world, and `KeepsPace` fails when somebody stands still for half a second while the player runs, or goes at less than half or more than
1.4 times the pace in over a tenth of the looks. `checks/6.462-eb8a8af.txt` is that walk played on the old build: another speed in 77 and 81% of the
looks for the companion, and 0% for the imp, whose place `inspect_player` now tells too.
`checks/6.462-8cbb7c25.txt` is the same walk on the repair, and passes.

### New in round twenty-three

| Test | What | Seconds | Again without a restart |
|---|---|---|---|
| `6.407` | The critical strike rating on the gear of a companion counts: 93 percent of the blows of Sharpeye are critical on a dummy of level 1, against 75 without the rating | 250 | yes |
| `6.408-self`, `6.408` | A companion has the health of its talents, and that of Blessing of Kings | 40, 200 | yes, both |
| `6.409-on`, `6.409-off`, `6.409` | The tips for new players stay off after a new login. The first two show that a tip does come when they are on | 50, 90, 90 | yes, all three |

A definition with `WorldLog` counts the new lines of `world.log` with that text, and the judge finds `server log new=` in the packets.

`6.410` (the reputation on the experience bar after a restart of the server) stays manual. For a script the add-on would write down
`GetWatchedFactionInfo()` in one login and compare it in the next, with a restart of the world in between; the characters of the lab accounts are
made anew at that restart, so it also asks for a character of one's own. `6.411` (Heroic after a restart) has the same two obstacles.

`6.223`, `6.249` and `6.423` have left the tigers, which walk about: each has a Hulking Mountain Lion of its own that stands still, 24 yards
straight ahead. Before a place is chosen, look whether the enemy can walk to it: one lion on a ledge stayed there and gave up the fight.

### Round thirty-three, prepared on 31 December

One start of the world, 16 scripts in the order of the column `round`, some 45 minutes after the start. It needs the new add-on `CompanionPartyBar`
and the client patch with Travel Pony. The results are below.

| Test | What it looks at |
|---|---|
| `6.533`, with rows 6.535 and 6.534 | The quest log shows what the group has together, one who is sent away takes its share along, and they hand in together |
| `6.537` | Four cooked meals count on the screen, and the quest can be handed in |
| `6.532` | Four corpses beside a companion: all for the player |
| `6.536` | A wolf that was looted without a click can be skinned |
| `6.523`, with row 6.524 | Donkeyrider rides onto the porch of the inn of Goldshire: off the pony, the companion too, and no pony indoors |
| `6.525` | Ringrider stays on the pony in the street of Ironforge and gets off in the bank |
| `6.530` | Three dishes give three points of Cooking, each told once in the chat |
| `6.320`, with row 6.529 | The trinkets work with `FreeEquipment.Enable = 1` |
| `9.7`, with rows 6.528 and 9.10 | After a Dominate Mind the paladin strikes again. The record of round 32 fails this check |
| `6.497` | Its character begins further from the thief now |
| `6.538`, `6.538-relog`, `6.538-companion` | Gear, bags, money, buttons, quests and mail after a new login, for a player and for its companion. In this order, with nothing on that account in between |
| `6.531` | A companion called in deep water takes its elixir and eats only on land |
| `6.430`, `6.452` | The pony under the player and under a companion (row 6.527 by the pictures) |

New for round thirty-four, which also brings the loot tables of our own:

| Test | What is new |
|---|---|
| `6.540` | Alarmist calls Rescuer while wolves attack. Rescuer is in the row at once and takes an order from its menu, and the client refuses the add-on nothing. The new watch `menu` gives what has a check mark in the open menu |
| `6.541` | A click on the portrait of Sitter selects him, outside a fight and in one |
| `6.539` | Three murlocs attack Paddler in the water, and Lifeguard strikes them all |
| `6.542` | What an enemy only carries for a quest lands in the bags and in the quest log |
| `6.139`, `6.135`, `6.136`, `6.140`, `6.532`, `6.536` | Loot of every kind that needs no click in the world: pockets, a lock box, a clam, dust and gems, a corpse, a skin |

`6.540`, `6.536` and `6.541` use the same wolves, so there are some minutes between them. A chest and a catch while fishing need the mouse: by hand.

For D-121, `6.541` has the new watch `taint`: the client writes `Logs\taint.log`, and the runner keeps it with the record. It says which value made the client
refuse an add-on something. Read it when the check "The client refuses the add-on nothing" fails.

The new watches: `place` is what the client itself says of indoors, swimming and riding; `gains` are the lines of the chat about a skill; `quests` is
the quest log as the player reads it, also what `CompanionPartyBar` makes of it; `news` are the yellow words in the middle of the screen. The record keeps
the quest log and the buttons for the next login. A helper key can take an own auction back (`ClientE2E_CancelAuction`): the item comes by mail.

Places that changed: `Donkeyrider` stands nine yards further, right before the porch. `Bather` stood beside water of less than a yard deep, where nobody
swims, and now stands at Crystal Lake. `Flenser` stood beside a Young Wolf, which has no skin in this database, and now stands among Mangy Wolves.

A new start of the world makes the test characters anew, so no script can show that they outlive one. Look at the own characters for that.

The observer had one fault since round 32: a variable took the name `place` of a function, so a helper with `item:` broke it (`6.135`, `6.140`, `6.218`,
`6.219`, `6.250` and `6.261`). None of these ran in round 32. `check.lua` found it.

### After round thirty-six, 1 January 2027 on 89c160b7

The first start of the world outside the job of the Claude app: `IsProcessInJob` says no for both. The log of the world has no error.

| Test | What happened | What was done |
|---|---|---|
| `6.541` | The client refused the first click again, with no taint before it in `taint.log` | The client refuses the first `/click` on a button of any add-on; it did so with one of the observer, without `CompanionPartyBar` in it. A helper `click:<button> <mouse button>` ties the key to the button, without a macro. Nothing is refused then |
| `6.540` | No wolf came by itself, not even in a hundred seconds | The character walks to one, in a wide circle |
| `6.539` | The character swam and died after 31 seconds; the companion struck nobody in 15 | D-125 is open again: the companion went 50 yards along the bottom of the sea to an enemy that stood at eight yards from the player |
| `6.538` | Every check passes; then the client stopped with ERROR #132 at 0043DDCF while the runner closed it | D-126, the second time after `9.7` in round 35. The first login of `6.538-relog` failed after it; the second worked |
| `9.7` | The paladin died after the resurrection of Mograine | Damage and healing were as in round 35. Not tried again: the chapel needs a new start of the world |
| `6.516`, `6.136`, `6.538-relog`, `6.297` | Passed | D-124 is confirmed, and so is row 6.545 |

### For round thirty-six

Three repairs: the pages of a book (D-124), the click on a portrait (D-121) and the companion that looks on (D-125). `CompanionPartyBar` has to be
installed again; `tbccontent` needs no filling, because nothing about its tables changed. Start with `start-auth.ps1` and `start-world.ps1`. In this order:

| Test | For what |
|---|---|
| `6.540` | The add-on follows the pet frame of the client instead of replacing it. New: in the fight that frame does not show the companion (`alpha` in the watch `portrait`) |
| `6.541` | D-121, with `taint.log` |
| `6.539` | D-125. Early, and only once per start of the world |
| `6.516` | D-124, there and back, with the page cache of the test client put aside; also row 6.545 with the axe |
| `6.136`, `6.538`, `6.538-relog` | A short look at loot, and at what a new login brings back |
| `6.297` | The portrait of a companion in the pet frame, which the add-on touches in another way now |
| `9.7` | Whether the client stops with an error again when the runner closes it. At the end, because it takes longest |

The five seconds of the Hammer of Justice stay a matter of luck in `9.7`: in round 35 every one that was recorded missed Verger. They are only measured
when he turns to the paladin.

### For round thirty-five

The first round with the item tables of our own. Fill `tbccontent` again before this build starts, see `docs/content-database.md`.

| Test | What it does |
|---|---|
| `6.544` | Lures the one Young Wolf south of Northshire Abbey 82 yards away, kills it there, and waits on the other side of its place (D-123). It is back after three minutes: the lab database has 180 seconds for it |
| `6.516` | Reads the tooltips of an axe, a helmet and a medallion, and nine pages of a book, there and back. `Forget` in the script puts `pagetextcache.wdb` of the test client aside first (`*.before-<run>`): a page that the client has kept would hide a server that sends it no more (D-124). The axe and the elixir count for row 6.545. Once per start of the world: the axe is in the hand afterwards |

The observer has `texts` in `Watch` for the tooltips of items in the bags, and the window `book`.

### After round thirty-five, 1 January 2027 on a73a4217

The first round with the item tables of our own. Of twelve scripts seven passed at once. The log of the world has no error.

| Test | What happened | What was done |
|---|---|---|
| `6.541` | The client refuses the first click again | D-121, now with its cause: the add-on replaces the global `PetFrame_Update`, and `taint.log` names the line |
| `6.516` | The book closes at its second page | D-124. The script pages back too, and begins without the pages that the client kept |
| `6.516` (row 6.545) | The client refused the sword: it is for a Master Swordsmith | The axe Gorehowl, that everybody may wear. A refused weapon decides nothing now |
| `6.539` | The character waded, so there is no verdict; but the companion looked on for 38 seconds while a murloc struck the player | D-125. It goes further out to sea. Its rehearsal picks the murloc in the third second, before the companion kills it. The character died afterwards, so only a new start of the world gives a second try |
| `6.544` | `/target Young Wolf` did not find the wolf that had come back. The server had sent it after 180 seconds, and the picture shows it alive | Once the client has seen an enemy die, `/target` with its whole name does not find it again on that login. `/target Young` and `/targetenemy` do. The script uses half the name after the first death |
| `9.7` | Every check but one passes; then the client stopped with ERROR #132 at 0043DDEF while the runner closed it | Seen once, cause unknown. The run counts as failed. His Hammer of Justice hit only a companion again |

At 16:25 that day auth and world had ended: the Claude app updated itself when nobody used it, and everything it had started went with it.
`start-world.ps1` and the new `start-auth.ps1` start them outside the job of that app. Tried with a ping only; the next start of the world is the first real one.

### After round thirty-four, 1 January 2027 on 53f312dd

The first round with the loot tables of our own (`tbccontent`). Eleven of fifteen scripts passed. The log of the world has no error.

| Test | What happened | What was done |
|---|---|---|
| `6.541` | The client refused the first click on the portrait after the summon, with a window about switching the add-on off | D-121. The observer did not listen to `ADDON_ACTION_FORBIDDEN`; it does now. The player stands still and the companion fetches the wolf |
| `6.540` | The menu was open, but after the time that the check allowed | The check looks up to three seconds after the click, with cases. Judged again on the same record: pass |
| `6.539` | The character waded where it stood, and did not swim | It goes into deeper water first. Only once per start of the world: the murlocs need an hour |
| `6.532` | Two corpses with money within reach, the rest lay too far away | After the first three the character walks up to more. Nobody else uses this camp; a second try has to wait 36 minutes |
| `6.536` | One turn went past the wolf | `walk-up.ps1 -Fine` takes smaller turns. The second run passed |
| `9.7` | The hammer of level 70 felled Mograine before the paladin struck him; his Hammer of Justice only hit a companion, where the client does not show how long it lasts | Verger has Hammer of the Titans now. In twelve rehearsals with him striking for 15 seconds Mograine lived longer than 25 seconds, and Whitemane fell each time |

`6.532`, `6.539`, `6.541` and `9.7` have to run again. Start `6.532` and `6.539` early in the round, so that a second try fits at its end.

### After round thirty-three, 31 December on 1a99e98b

The first round on the database `tbcgame`. No save failed, and the log of the world has no error.

| Test | What happened | What was done |
|---|---|---|
| `6.537` | The client wants a choice between two rewards first | `ClientE2E_Quest` takes the first one. `6.537-reward` hands in after a run that stopped there |
| `6.536` | The client lets go of an enemy that dies, so Skinning had no target | `/targetlasttarget` before Skinning. The second run found D-117: the window shuts at once |
| `6.523` (row 6.524) | "You can't mount here." is what the client says for a mount | Both texts count |
| `6.531` | A murloc attacked, and in a fight nobody eats | That is a setup problem now. For round 34 the test stands in the moat of Stormwind beside the gate, without an enemy within eighty yards; the companion did not help against the murloc (D-118) |
| `6.532` | Three runs without enough corpses beside the player: it walked on, away from them | For round 34 it stands still in the kobold camp, and the companion fetches them. By turns, as before, every second corpse would be the companion's |
| `9.7` (row 9.10) | Whitemane heals herself faster than the group strikes | For round 34 the warrior has a hammer of level 70. In twelve rehearsals she fell within a minute and a half of joining the fight, with the old one it took up to three minutes |
| `6.531`, `6.536` | "Interface action failed because of an AddOn" when a companion is summoned in a fight: `PetFrame:Hide()` by `CompanionPartyBar` | D-119. `6.206` had it on 30 December too |

### After round thirty-two, 31 December on 53aa4af5

One start of the world, 27 scripts. In the first pass 21 passed, `6.320` failed and five were not decided. `6.526` passes on the same record with a
repaired check, and `6.462` and `6.522` pass in a new run on the same start; `6.497` stays
undecided after two runs. So 24 pass, `6.320` fails, and `9.7` (only its row 9.10) and `6.497` are not decided.
D-107 (`6.522`) and D-109 (`6.526`) are confirmed in the client. The change of the database code broke nothing that these tests look at.

Two faults of the server, both older than this build:

| Fault | What happens | Row |
|---|---|---|
| D-110 | After a Dominate Mind the paladin does not strike again. The server never told the client that the attack was over. Repaired after the round, not tried in the client yet | 6.528 |
| D-111 | With `FreeEquipment.Enable` the client refuses every use of a trinket: `ALL_ARMOR` lacks kind 0, which every character has from the spell Generic (9125) | 6.529, found by `6.320` |

| Test | What went wrong | Now |
|---|---|---|
| `6.462`, `6.497` | The new picture for `moving` was owed until the end of the step, and the runner waited for it before it pressed the next key | A step that ends without that picture counts for two (`StepsOver`) |
| `6.522` | After Play `UnitName("player")` still gives the character of the login | The observer reads the name on the portrait, and the step waits for `playing` |
| `6.522`, `6.526` | The watch `bars` had the name of the lines of the cast bar | It is called `buttons` |
| `6.497`, second run | The thief had come back beside the character and struck at the login, so the walk was chosen in the fight | That is a fault of the setup now, and the script walks back at its end. Not tried in the client yet |
| `9.7` (row 9.10) | The paladin reached Whitemane and struck her, until the second Dominate Mind | Repaired (D-110). The script gives her 240 seconds now, because she takes the paladin every half minute and heals herself |

A step with `moving` takes an extra picture 0.3 seconds, or that many, after the character leaves its place. The pictures for row 6.521 are judged by eye
and do not count as an automatic pass. `9.7` and `6.494` play the same character, so each needs its own start of the world.

### After round thirty-one, 31 December on 0229c982, with a second start

Of the 20 scripts 19 pass in the end, five of them after one or more other runs. `9.7` does not end: its rows 9.7, 9.8, 9.9 and 9.11 pass, and 9.10 is not decided. No new fault of
the server. What went wrong was in the scripts and the checks:

| Test | What went wrong | Now |
|---|---|---|
| `6.472` | The fight began after the last look of that step, so nobody was "after the player" at its end | The first look with somebody in it counts; the same record passes |
| `6.503` | The check took half a second of the next step along, and in that time my leave was given | It stops at the end of the step; the same record passes |
| `6.510`, `6.511` | The check looked for `by=` where the observer writes `from=` | The cases have the line as the observer writes it; the same records pass |
| `6.507` | It watched `buffs`, which the observer does not know. And a human gets a tenth more spirit: 22 | `auras`. The check of the checks refuses a test that watches something unknown |
| `6.501` | One companion is the pet of the client and no member of a party, so its health stayed unknown | It reads the line `pet` |
| `6.496` | Periodic damage is only written on request. And a dummy goes back to rest ten seconds after the last blow or debuff | Shadow Word: Pain runs on during the test, and the check calculates with its damage, also with what comes after Fade |
| `6.509` | After `6.511` the food joined five pieces in one stack, and the world counts stacks | Only after a start without `6.511` |
| `7.7` | A voidwalker on the stairs is in no fight, so nobody walked to it | Exorcism brings it; passes |
| `9.7` (row 9.10) | The altar stood between the paladin and Whitemane: not one blow on her in ninety seconds | On the way to an enemy the runner steps aside like on a route (`TowardAside`). Not tried in the client yet |

`6.494` and `9.7` play the same character, so each needs its own start of the world. In this round `9.7` could not run again after `6.494`.

### After round twenty-nine, 30 December on c8fed605

Of the 19 tests 15 pass and four are not decided; no test found a new fault of the server. It took 21 runs: `6.488` had three. The runner called `7.7` a fail,
but the script did not look for the last two voidwalkers, so it counts as not decided. Confirmed are D-88 (`6.487`), D-89 (`6.488`), D-90 (`6.421`, row 6.489) and
D-91 (`6.369`, with the new client patch). `9.7` does not test D-92, because its healers are passive; that stays row 6.490, by hand.

| Test | What went wrong | Now |
|---|---|---|
| `6.472` | They came along around the corner, but the player died just after the way, and then nothing was said about being stuck | Only a death on the way counts |
| `7.7` | Two of the four voidwalkers were dead, and then the script struck at a wolf on the other side of the wall | Holy Wrath three times, only voidwalkers as target, and once around before it says that nobody is left |
| `9.7` | The fight went well this time, but the script waited for a blow of the paladin on Whitemane, who stays away and casts | No wait for that blow |
| `6.325` | A railing in the auction house | A character of its own in the shop |
| `6.488` | The armor stayed on: the second step was over during the loading screen. The second try had the heals 2.9 s late in the client and then three at once, while the server went on evenly and a search on the disk ran | The step is longer, and `evaluate-check.ps1` looks for such steps; the third try passes with the same check |

From the first minute of `7.7` to the end a client that the runner did not start stood open at the login screen, in a folder of its own. During 16 runs its
window kept its place, its `Config.wtf` did not change and it still answered; none of the runs sent a key with the focus. Somebody who plays in the world meanwhile has not been
tested in the client.

### After round twenty-eight, 29 December on c225acdf

Of the 36 runs 23 pass, one fails and twelve are not decided, with a second try for five of them. A run that a script, a route or the setup spoilt
counts as not decided. `6.379` failed on a wrong expectation and passes on the same record. D-86 and D-87 are confirmed. New are D-90, a tamed
animal never comes back into the wild (`6.421`), and D-91, the client leaves War Caster out of the window of the trainer (`6.369`).

| Test | What went wrong | Now |
|---|---|---|
| `6.34` | `/assist` made the priest strike too, which is threat as well | Selects the target of the companion; passes in the second try |
| `6.472` | The warrior turned back too late and died | Back at the first sign of a fight, with the condition `fight` |
| `6.439` | A bite that the paladin takes over whole was not counted; in the second try the companion was dead | It counts now; once per start of the world |
| `6.473` | The cast had left the list of the last 200 packets | A Fireball that arrives is the proof, `Casts = $false` |
| `6.475` | CrossFaction makes Drohn neutral; and the stall was in the way | Without the hostile NPC, which `NpcAccessTest` has; wide around the stall |
| `7.7` | The fourth voidwalker ran down the stairs, 80 seconds up and down | Waits a hundred seconds |
| `9.13`, `6.325` | The route was blocked | A step aside with Q or E from the second fruitless try |
| `9.7` | The paladin died after half a minute, with three heals; why is not known. The healers walk along and strike (D-92). The rehearsal wins another fight: there the paladin stands beside Mograine and the companions stay on him | The runner writes down health, mana and distance of the companions; for round 29 script and rehearsal play the same fight: the healers are passive and stay with the paladin, the warrior and the blows of the paladin wait for about 50 seconds |
| `6.471` | The damage to the priest is an aura that ticks once | `SPELL_PERIODIC_DAMAGE`; once per start of the world |
| `6.379` | The reward is 27 copper: 2 more in place of XP on level 70 | 27 |
| `6.139` | A table in the way; then the key switched off Stealth, which was still on | Around the table, and `[nostealth]` |
| `6.421` | The tamed tiger was not back after 74 minutes | Waits for the repair |
| `6.478` | Three steps went by before the first key | Waits fourteen seconds first |

### After round twenty-seven, 28 December on 7b4b15d1

Of the 33 tests 24 pass, eight are not decided, and `6.475` did not start. None fails on the server. Fourteen passed at once, seven in a second try in
the same round, and three when the same record was judged again after a repair of the check. D-83 is confirmed: with the companion first, Mograine
yells and the chapel helps him. New is D-87: a tamed animal gets the name of the creature and not that of its family.

| Test | What went wrong | Now |
|---|---|---|
| `6.34` | The lion could not be selected by its name any more | `/assist` on the companion |
| `6.439` | The script waited in the log of the player for a bite in the companion, which is not there. In the second try the companion was dead | It waits for the blow on the watched companion, and `evaluate-check.ps1` refuses that mistake in every script |
| `6.469` | Forty seconds gave eight blows of the companion; ten are asked | 62 seconds; passes |
| `6.472` | The walk ended 14 yards from VanCleef, who notices level 28 within 12 | Four yards further |
| `6.473` | At the end of the walk the mage looked past VanCleef | The last three yards go towards him |
| `6.474` | The first attack came before the first look of the runner | Then the first look on the way counts; passes |
| `6.475` | The start was 0.8 yards under the ground | On the ground, and `ClientScenarioTest` refuses more than 0.2 |
| `7.7` | Arugal called at the death itself, the script waited for a second call and stopped, and the test passed on that one check | The script goes on, and a script that stops halfway never passes any more |
| `9.13` | The greeting belongs to the entrance of the wing (area trigger 4089), and the character started past it | Starts at the entrance and walks to the chapel |
| `9.7` | Without Consecration the Scarlets went for the healers, who died within half a minute, and then the paladin | Consecration from the start |
| `6.421` | The pet has the name of the wild tiger (D-87), so the script selected the pet | Waits for the repair of D-87 |
| `6.445` | The check took the countdown of the logout for a question | It looks at the seconds after the press; passes |
| `6.446` | Grumnus has a quest too and shows a menu first | The script chooses training; passes |
| `2.10`, `6.392`, `6.464` | They named the level before the title of a quest, and the levels in the lab database have changed | Titles are compared without it; the first two pass |
| `4.6`, `4.7`, `4.8` | The world wrote no line about `Hero.TrainerXp.Enable`, so the runner refused | The world writes it, and without the line the runner reads `local-mangosd.conf`, if that is older than the start; they pass |

### After round twenty-six, 28 December on a3c6597a

Of the 23 tests 14 pass, `9.7` fails on the server (D-83) and eight are not decided. `6.261`, `6.415`, `6.406` and `6.462` confirm the repairs
of D-77, D-78, D-79 and D-80. None of the new scripts below has run since it was changed.

| Test | What went wrong | Now |
|---|---|---|
| `9.7` | The warrior struck Mograine first, and his yell and his helpers went to the copy of the chapel that `9.13` had just left (D-83) | After cd2238fb the warrior strikes first again, as in round 26. Then he takes a monk, so that Mograine turns to the paladin |
| `9.13` | The script held `W` after the first blow, ran past the second Myrmidon and stood with its back to him | No `W` any more after the first blow |
| `6.296` | The script clicked the wrong button: Attack has none on the bar of a companion | Passes in the same round; the script says so when the spell is on another button |
| `6.468` | The client does not tell the end of a cast of somebody else, and the first cast began before the companion was selected | The damage tells the end, and the first cast counts |
| `6.469` | Flash Heal turned the lion on the priest, and a companion eight levels lower mostly misses | Nobody heals, and five levels |
| `6.34`, `6.439` | The lion had killed Soother after `6.299`, and a dead companion does not come | A companion for each test |
| `6.251` | The start was 7 yards under the ground | On the ground |
| `7.5` | The start was behind a wall | In sight of Rethilgore |
| `7.7` | The voidwalkers walk the stairs and leave a character of level 70 alone | Holy Wrath strikes them all at once |

The check before a round now refuses a character that stands up to 20 yards under the ground, and an enemy that cannot be seen from the start by
somebody who has to walk to it. It does not refuse a place in the air or deep in the ground: the server does not know the floor of every ship and
cave, and on a3c6597a it cannot read 77 of the 4951 models of buildings, so there it does not see their floors and walls either.

### After round twenty-five, 28 December on eb8a8af1

Of the 20 tests 15 pass, `6.261` fails on the server (D-77) and four are not decided. `6.415` found D-78 and passes with the message of
the add-on's menu.

| Test | What went wrong | Now |
|---|---|---|
| `6.294` | The lion went for the companion first, and the step waited for a blow on the player | `foul` counts blows at both; not run again |
| `6.251` | `6.294` had moved the same character and killed the lion | Not in one round any more; `6.294` says in `scenarios.csv` that it moves |
| `2.9` | The warrior walks about, so its body lay too far away | It dies at once, and the undead walks to the body; not run yet from its start |
| `6.238` | The demon heals between two blows, so its bar shows too little | The judge adds up the lines of Soul Link; the same record passes |
| `9.5` | The client does not say who an aura is from (`by=nil`) | The judge takes that line too; the same record passes |
| `6.406` | A blow in the back was parried, and the test takes a parry for a blow from the front (D-79) | Again when that is repaired |
| `6.415` to `6.417` | `.companion raid on` summons somebody called "raid" (D-78) | The scripts send what Form raid in the menu sends |

`2.9`, `6.251`, `6.294` and `6.406` need a new start of the world.

### After round twenty-four, 27 December on bf2d6761, with `Scripts.Enable = 1`

Passed: `2.6d`, `6.233`, `6.249`, `6.262`, `6.275`, `6.277`, `6.278`, `6.301`, `6.440`, `6.441`, and after a repair of the check `6.412` and
`6.413`. `6.414` passed at once with two clients.

Failed on the server: `2.9` (D-74), `6.238` (D-75) and `6.348` (D-70).

| Test | What went wrong | Now |
|---|---|---|
| `6.412`, `6.413` | The judge counted an error that the client shows at every login | Only errors during the ritual count; the same records pass |
| `6.294` | The extra blow of Windfury has the name of the totem, and a Searing Totem leaves a neutral dummy alone | Spell 8516 does not count; since round 25 the enemy is a lion that fights back |
| `6.251` | The client refuses Flash Heal on a spirit, which nobody can select | Prayer of Healing on key 2 |
| `6.348` | The step waited for hits of a watched spell, not for white blows | It waits for a white blow; done again |
| `6.261` | The client did not use the carrier, neither by name nor by its place in the bag | The record says whether it is in the bag; the cause is not known |
| `6.187` | Lookout slid down a slope and never came near the Lurker | Starts since round 25 on even ground, 34 yards from another Lurker |
| `6.406` | Travel Donkey ends after 30 seconds (D-71) | Again when that is repaired |

`6.251` and `6.406` need a new start of the world.

### After round twenty-three, 27 December on 98cf7b6e

Passed: `2.11`, `3.8`, `6.26`, `6.27`, `6.223`, `6.403`, `6.407`, `6.408`, `6.409`, `6.423`, `6.426`, `6.433` and `6.434`. No fault of the server was found.

| Test | What went wrong | Now |
|---|---|---|
| `2.11` | A kick 0.2 seconds after a finished heal counted as one during a cast | The observer forgets a cast that succeeded, and the judge leaves such a kick out; the same record passes |
| `6.423` | The judge did not read `petcast`, the lines in which the imp casts | It does; the same record passes |
| `6.407` | The line of 95 percent was a miscalculation: with this gear the chance is 93 | 86 percent in at least 90 blows, and a run of 140 seconds; done again |
| `6.409` | `Told` was already a function of `two-clients.ps1`, so the script stopped before the client started | Another name, and `evaluate-check.ps1` refuses such a pair; done again |
| `6.249` | Drainer stood 0.4 yards under the ground, which only the world with its maps can see | z is 117.2 |
| `6.406` | One long A gave a quarter turn, not half a one; and with its own attack the rider was off the donkey | The rider goes past the lion and does not strike |

`6.249` and `6.406` need a new start of the world.

### New in round twenty-two

| Test | What | Seconds | Again without a restart |
|---|---|---|---|
| `6.390` | A recipe that is read teaches the elixir and is gone. Not the trainer | 60 | no, it uses up the recipe |
| `6.394`, `6.395` | `.holiday` in the client: Greatfather Winter and the Darkmoon Faire come and go. `6.394` also judges the list of `6.396` | 130, 90 | yes |
| `6.403` | A pull of one troll brings the other four of its patrol | 180 | no, the patrol passes once per start of the world |
| `6.406` | A fight does not end a ride; Dazed by a blow in the back does | 240 | yes |
| `6.423` | An imp called in the middle of a fight beside a companion | 230 | yes, an hour later |
| `6.425`, `6.426` | Dismiss Pet and Call Pet beside a companion; Call Pet and Revive Pet without a beast | 140, 70 | `6.426` before `6.420`, `6.425` after it |
| `6.433` to `6.435` | Two companions travel along with the Hearthstone: same continent, another one, and out of a fight | 210 to 230 | no, the stone waits an hour |

### Enemies that help each other

Since 4bbb6856 an enemy brings those of its group and its friends within five yards. The check before a round (`PullHelpers`) reads them from the
data, also for a script that begins the fight with a spell, and refuses a row that does not name them. `2.11` and
`6.26` now stand beside an enemy that is alone. In `3.8` the two Blackguards of Mr. Smite always fight along, and in `6.27` the other Runners do, after
the blow that the test is about. A creature more than 90 yards from every player stands still, so a patrol
does not finish its round without somebody near.

### After round twenty-two, 27 December on 9a4c04b7

Passed: `6.390`, `6.394` with `6.396`, `6.395`, `6.402`, `6.420`, `6.422`, `6.424`, `6.425`, `6.430` and `6.435`. Nothing failed. D-64 is gone.

| Test | What went wrong | Now |
|---|---|---|
| `6.426` | A script without `Helpers` gave a plan that is no Lua, so the add-on never started | `write-plan.ps1` repaired; `evaluate-check.ps1` refuses such a plan |
| `6.406` | The rider went past the lion, and every blow landed in the back | One step at a time until the lion strikes, then turn |
| `6.223` | The tiger bit the totem dead at once | Lightning Bolt first, so that the tiger stays with the shaman |
| `6.403` | The second key of the first step came too late: the warrior did not look at the road | 4.5 seconds in place of 3 |
| `6.249` | The tiger died just as one Drain Soul gave way to the next | Drain Soul begins at 27 percent |
| `6.433`, `6.434` | After the journey the map of the client still showed the old zone, so there was no distance | The add-on asks for the map of the new zone; seen to work in `6.435` |

`6.406`, `6.223`, `6.403`, `6.426`, `6.433` and `6.434` need a new start of the world.

### After round twenty-one, 27 December on d4e508f3, the first one with two clients

Passed: `6.430`, `6.431`, `6.398`, `6.342`, after a repair of the script `6.397` and `6.399`, and after a repair of the check and a second look at the
same record `6.306`. Failed: `6.420` (D-64). Open: `6.249`, `6.422`, `6.402`, `6.223` and `6.424`. New server faults: D-63, D-64 and D-65.

| Test | What went wrong | Now |
|---|---|---|
| `6.397` | The check asked for a cast, and nobody casts here | `Casts = $false`, also in `6.398` |
| `6.399` | The third Life Tap came just after the step, so 244 health was gone and the script asked for 250 | The step lasts 8 seconds; passed in the repeat |
| `6.306` | Sunder Armor starts an own blow each time, and its rage hides what comes back | Compares with the Sunder Armors that land with such a blow |
| `6.249` | The warlock died with the tiger at one percent, and stays dead until a new start of the world | A Shadow Bolt from far away first; comes after `6.422` |
| `6.402` | The place of Fullbagger was 8.5 yards under the ground: he fell out of the world. A rehearsal without a client does not fall | On the ground. A place with a height of its own has to be compared with the height of the terrain |
| `6.223` | A tiger of level 30 is gray for a shaman of level 45 | Emberhorn is of level 37. There a totem dies of one bite, so the fight can last longer |
| `6.424` | Without the tiger of `6.420` there is nothing to see | After D-64 |

A message of the client without a packet is a refusal by the client itself. A rehearsal does not see that: there the server took the Tame Beast of `6.420`.

### After round twenty, 27 December on 1de728d0, with free equipment on

Passed: `6.226`, `6.291`, `6.281`, `6.280`, `6.341`, `6.285`, `6.255`, `6.292`, `6.377` (five runs), and after a repair of the script `6.290`, `6.328` and
`6.254`. Open: `6.306` and `6.249`, both only on a fresh start. New server fault: D-62.

| Test | What went wrong | Now |
|---|---|---|
| `6.306` | The warrior walked past the ravager and stood with his back to it. He died after the client had closed, so the repeat could not start | A step back until Sunder Armor is cast |
| `6.249` | The bags of the warlock were full, so no Soul Shard came. The killed tiger kept the repeat from starting | Puts a hat on first; full bags are a setup problem (`Watch.room`) |
| `6.290` | The blow that brought the dummy to 17 percent came 0.15 seconds before Execute; the check read the health of 0.3 seconds before | Reads the health right before Execute; passed in the repeat |
| `6.254` | The macro asked for Create Soulstone (Minor); the client calls it Create Soulstone | The button on the bar; passed in the repeat |
| `6.328` | Five combo points before the first Mangle, and three of four blows on a dummy of level 1 are critical (CMaNGOS gives the same) | Mangle first, and critical blows against critical ones |

The rule for the wrong way (`facing.ps1`) holds for every test. When the server sends SMSG_ATTACKSWING_BADFACING the runner taps S three times:
a dummy stays where it is and another enemy follows, so it comes in front again. A step that steers by itself (A, D, Q or E) is left alone, and so is a
test with `Facing = $false`, in which the player turns away on purpose. When a test would fail, but the player heard at least three times that it
faces the wrong way after the last of its own blows and spells that arrived, the verdict is INCONCLUSIVE. The note of a run says how often it was.
A caster without a weapon swing gets no such packet: then only the verdict and the note help. In the client the three taps were not needed yet.

### After round nineteen, 27 December on c0c18212, with free equipment on

Passed: `6.358`, `6.360`, `6.361`, `6.362`, `6.363`, `6.368`, `6.287`, `6.225`, `6.15` with row 6.367, row 6.364 of `6.306`, and after a repair of the check
and a second look at the same record `6.242`. No new server fault was seen in the client.

| Test | What went wrong | Now |
|---|---|---|
| `6.362` | The client asks whether the plate may bind, and nobody answered | Clicks on Okay; passed in the repeat |
| `6.15` | The wizard had wandered off, so the priest shot from the edge of its range. An enemy gives up after 15 seconds when its victim is more than 30 yards from where it was last hit; CMaNGOS does the same | A few steps closer first; passed in the repeat |
| `6.242` | Only Frostbolts before the first blow of the wizard counted, and too few of them hit | Every one that hits counts |
| `6.226` | Windfury and Flametongue work. The check looked for attack power, but Rockbiter adds to the damage of the weapon | Reads the damage on the character sheet, as the case says. The killed tiger kept the repeat from starting |
| `6.249` | A press every three seconds broke the channel of Drain Soul off before it did damage, and the warlock died | Shadow Bolt first, and no press during the channel. Played without a client, the tiger dies of the drain |
| `6.306` | One miss in 17 casts, and an own blow in the same moment hid the rage. In the repeat the warrior began with little health and died | Unchanged; only on a fresh start |

Found while playing `6.249` without a client: the server lets a dead player cast (`CombatHandler.castSpell` has no check), and takes the mana.
CMaNGOS refuses it with SPELL_FAILED_CASTER_DEAD. Whether the client ever sends such a cast is not known.

### After round eighteen, 27 December on 49149231

Passed: `6.15` with row 6.367, `6.222`, `6.224`, `6.250`, `6.265`, `6.320`, `6.339` with row 6.338, `6.351` with row 6.352, `6.355`, and row 6.364 of `6.306`.
Seen in the client: D-54 and D-57 are gone. No new server fault.

| Test | What went wrong | Now |
|---|---|---|
| `6.287` | The paladin walked past the talbuk; then the strike missed, and the test passed on the packet of the cast alone; then he had no mana, and the last time he died. Seen: he is thrown back 5 yards | The first blow of the talbuk starts it, rank 1 of Holy Light, and only a strike that hits. In every test: when nothing about the ability was judged, the verdict is inconclusive |
| `6.306` | An own blow came with the parried Sunder Armor and hid the rage. The two repeats began beside and far from the ravager | Goes on for a minute, and judges the first one without an own blow |
| `6.15` | The client did not log in, twice. The repeat passed, but one Frostbolt that hit is too few for `6.242` | The priest is of level 16 |
| `6.225` | A paladin of level 32 resists every Frostbolt of a wizard of level 9 or 10, and rightly so | Level 16 |
| `6.355` | Packets were lost between two looks, and the check called one of them absent | Looks every half second and marks a gap; with a gap nothing is called absent |
| `6.222` | The second key of a step came after a minute, so the shaman never walked, and the check failed | A step for each key. The check refuses a step that ends before its last key, and asks for the distance |
| `6.226` | `6.222` had turned the shaman away from the tiger | `6.222` turns back at its end |
| `6.339` | The client calls the spell "Shrink Ray" | That name |
| `6.249` | `6.265` and `6.250` had fought with the same tiger; an hour later the warlock was dead, by a gorilla that joined the first time | In a round without those two |

`6.22` moved to golem 90155: at the old place a Dust Devil that wanders 45 yards joined the fight in one of three rehearsals.

### After round seventeen, 27 December on 39c59e2c

Passed: `6.221`, `6.236`, `6.246`, `6.259`, `6.259-earth`, `6.266` with row 6.365, `6.323`, `6.324`, row 6.364 of `6.306`, and after a repair of the check
and a second look at the same record `6.288` and `6.337`. Seen in the client: D-53, D-55 and D-56 are gone. One new server fault: D-57.

| Test | What went wrong | Now |
|---|---|---|
| `6.15`, with `6.242` | Not one Frostbolt in the log: a spell of a creature goes out without its target, so the client makes no missile, and a miss is told only when that missile lands (D-57). D-54 stays unproven | Unchanged |
| `6.355` | The client does take over the wizard, but the list of the server holds 64 packets. The last check fails on D-57: the wizard casts at the priest and nothing is seen | `PacketsKeep`: the runner collects the packets during the test |
| `6.351` | A rock after 6 yards, and another demon killed the felguard | Walks to the free side; inconclusive when another one kills it |
| `6.306` | 18 casts without a miss, and the own blows killed the ravager | No own blows |
| `6.250` | A voidwalker spends almost no mana, and an imp with Firebolt rank 1 neither | A test of its own; the imp learns rank 4 |
| `6.287` | The talbuk walked aside; the second time `6.288` had killed the nearest one | Judgement brings it; first in the round |
| `6.288` | A blocked Talbuk Strike or Gore counted as no block | Counts every blow of the talbuk |
| `6.337` | The wand works on a party member only: Spell.dbc 24717 excludes the caster, and the client refuses it | Without the wand, which has a case of its own (`6.366`) |
| `6.226`, `6.249`, `6.339` | The tigers had been killed by earlier tests | See the order above |
| `6.265` | The priest had died after `6.236` | Before any fight of the Embracer |

### After round sixteen, 27 December on 926e1d10

Passed: `6.232`, `6.264`, `6.347`, and after a repair of the check and a second look at the same record `6.315`. Two new server faults: D-55 and D-56.

| Test | What went wrong | Now |
|---|---|---|
| `6.226`, `6.249`, `6.253`, `6.265`, `6.287`, `6.288`, `6.339` | The character walked straight ahead, and the tiger or the talbuk had wandered off to a side | `walk-up.ps1`; with `-Turn` for who casts or throws |
| `6.221` | The new earth totem is gone at once. The client answers the removal of the old one with CMSG_TOTEM_DESTROYED, and the server then takes the new one away (D-55) | Unchanged |
| `6.266` | Two trolls beside the fire killed the shaman. The fire did take 15 and 10 health, 3 seconds apart, but the client showed no number (D-56) | Level 60 |
| `6.259` | The two totems share a cooldown of 2 minutes | A test for each |
| `6.236` | The client gives no number for a blow that a shield takes whole | Rank 1 of the shield, which breaks at the second bite |
| `6.246` | The tiger was dead before the voidwalker had lost a quarter of its health | Begins at 92% |
| `6.315` | Looked for "Deadly Poison", but the debuff is called "Deadly Poison VII" | Looks at the names of the debuffs |
| `6.323` | The pirate ran away at 5% and came back from behind | Level 50 with Mortal Strike |
| `6.324` | The character had died after `6.323` | Unchanged |
| `6.337` | The wand asks for a party member, and the client waited for a click | Points at the player itself |

### After round fifteen, 27 December on c9e04070

Passed: `6.92`, `6.239`, `6.241`, `6.309`, `6.316`, `6.317`, `6.321`, `6.327`, `6.336`, `6.340`, `6.343`, `6.344`, `6.350`, and after a
repair of the check and a second look at the same record `6.330`. `6.92` also shows rows 6.93 and 6.332, `6.317` row 6.318. Seen in the
client: D-50 and D-52 are gone.

| Test | What went wrong | Now |
|---|---|---|
| `6.306` | The own blows land, but the client says "Out of range" to every Sunder Armor. The server leaves the height out of the distance of a player (D-53) | Unchanged |
| `6.15` | Five of the seven Frostbolts are not in the combat log. The server tells a miss with a packet that the client reads as DAMAGE_SHIELD_MISSED (D-54) | Unchanged |
| `6.330` | The debuff has the name of the spell, so every cast counted twice | One success for each start |
| `6.315` | A click on a question that was not there, and then the client waited for an item for the second dose and selected nobody | Clicks only when it asks, one dose |
| `6.323` | The pirate ran away at 11%, came back from behind and was never hit again | Hamstring and Execute |
| `6.324` | The character had died after `6.323` | Unchanged |

### After the second half of round fourteen, 26 December on 45fbb0e7

Passed: `6.200`, `6.219`, `6.235`, `6.310`, `6.311`, `6.312`, `6.312-relog`, `6.322`, `6.329`, `6.331`, and after a repair of the check and a
second look at the same record `6.313`. `6.219` also shows rows 6.218 and 6.304. Seen in the client: D-48, D-49 and D-50 are gone. Then `6.231` and `6.282` passed as well.

| Test | What went wrong | Now |
|---|---|---|
| `6.309` | The paladin dies after 40 seconds, the test waited 45 | Waits 20 |
| `6.312-relog` | The add-on kept "Unknown", which the client says while the player leaves | Keeps a real name |
| `6.313` | Expected 100 health from Blessing of Light. It has 185, and Flash of Light gets 1.5 of 3.5 of that, as in CMaNGOS | 79, give or take 40 |
| `6.231` | `6.313` had just spent the mana. The combat log says "Judgement" (D-52) | Rests until 2000 mana; knows both names |
| `6.241` | "Out of combat" was true during the first cast. From level 5 on the spell does 16 to 24, not 14 to 22 | Until the bear is dead |
| `6.239` | Shadowform has an action bar of its own, which is empty | Casts by name, and finishes the tiger |
| `6.218` | The imp was there at the login, so the step for the book began before the first key could arrive | Waits 14 seconds first; the rest is in `6.219` |
| `6.282` | The dummy was too near for Charge | Walks back first |

### After the first half of round fourteen, 26 December on 5d50b504 without a new start

Passed: `O.7-preparation`, `O.7`, `6.303-preparation`, `6.303`, `6.243-preparation`, `6.217`, `6.245`, `6.248`, and after a repair of the
script and a second look at the same record `6.227`, `6.228`, `6.230`, `6.256` and row 6.244. `6.1b` passed: 28 misses in 542 blows (36 in 1330 over three rounds, where 48 are expected), and the client shows every blow.

| Test | What went wrong | Now |
|---|---|---|
| `6.227` | The client shows the price of a spell and the mana that comes back as one change | Compares the price: 70 for a critical Scorch, 100 for another |
| `6.228` | The client writes no line about the healing of Vampiric Embrace | Reads the health itself |
| `6.230`, `6.235` | The dummy has 10,000 health. Whoever beats it finds it whole again at once, without debuffs | Allows for that; `6.235` puts the mark on again and only counts shots with the mark |
| `6.256` | Full mana hides what the Shadowfiend gives | Only counts blows with room for the mana |
| `6.244` | Two forms and four Lifeblooms took the mana for Moonfire (row 6.284, which had passed) | No verdict then |
| `6.282` | `range` on the Attack button again | The button of Execute |
| `6.239` | The tiger was killed by `6.228` just before | Once after a new start, without `6.228` |
| `6.241` | The mage had died after `6.216`. Its ghost took damage from a fall (D-51) | After a new start |

### After the round of 26 December on 5d50b504

24 runs: 12 passed, 7 failed and 5 gave no verdict. Four of them passed when repeated (`6.205`, `6.234`, `6.240`, `6.243`). The repairs of
D-45 and D-46 are confirmed in the client. `6.1b` and `6.300` ran afterwards: the client stayed for half an hour beside a companion (D-47) and its combat log went on.

| Test | What went wrong | Now |
|---|---|---|
| `6.231` | Seal of Blood and Seal of Vengeance were on together (D-49): a fault of the server. The script did not look at it | It does: failed |
| `6.205` | The tiger fought the demon before the order, so nobody had to walk | No verdict then; passed the second time |
| `O.7`, `6.303` | `/script TogglePetAutocast` does nothing: the client refuses protected functions there. `/petautocastoff` finds the spell in the book of the player first | `/click PetActionButton5 RightButton` |
| `6.303` | Judged the empty bar after the logout | Judges the bar at the end of the last step |
| `6.217` | The expected health was wrong: a pet has 1 health for each of its first 20 stamina and 10 for each more. The second time the voidwalker was out already, and the keys came too late | It reckons with the stamina of the warlock, and waits for the world to load |
| `6.218` | The client itself refuses a book of a higher level, with "You can't use that item." | Expects that text; after a new start of the world |
| `6.245` | The warlock stood 15 yards back since `6.204`, and then on the very edge of the range | Walks on while it casts |
| `6.240` | The client hides Master of Subtlety (attribute 0x80 of 31665) | Measures the damage in the character window: passed |
| `6.234` | A Fire Blast was resisted; and the last one before Scorch was not counted | More time: passed |
| `6.243`, `6.244` | Shifter was left in Moonglade as a companion | `6.243-preparation` brings it back: `6.243` passed |
| `6.244` | The server heals nobody who has all the health (as CMaNGOS), so there were no ticks to compare | The druid puts its gear off and on first |
| `6.200` | The warrior walked beside the place where the scorpid wanders | A new start place, after a new start of the world |
| `6.1b` | 1257 blows sent and 544 shown: other fights are sent too | Counts the packets by length, which follows from who strikes whom |

`6.1b` showed 8 misses in 544 blows, where about 20 are expected, after none in 244 the round before; the dodges, parries and blocks are as
expected. The blows come every 1.3 seconds without a gap, so the client hides none. A million rolls of the table of the server give 3.6%
misses. Not explained; it runs once more.

Traps that this round showed: `/script` cannot call a protected function, and `evaluate-check.ps1` now refuses a test that tries. A step that is
met at once, because the pet is still out, ends before the first key: begin with a `load` step. After the logout the add-on writes empty bars, so
judge with `Held ... $finished.At`. A character that was a companion is saved where its player stood.

### After the round of 26 December on f3b3ccdc

24 scripts were planned. The three of `6.208` were skipped, because the client stops with a demon out. Of the other 21, 15 passed: `7.1` after
a corrected expectation, `6.35`, `6.133` and `6.23b` after a script fault and a repeat. 2 failed (`6.204`, `6.205`, D-45) and 4 gave no
verdict (`6.1b`, `6.152`, `6.200`, `O.7`).
D-41 is confirmed in the client. D-46 and D-47 are crashes that another branch found and repaired; this round did not meet them.

| Test | What went wrong | Now |
|---|---|---|
| `6.204`, `6.205` | The client stops with error #132 at 006ED9FF when the imp appears (D-45): a fault of the server | They wait for the repair, and `6.208` with them |
| `7.1` | The test expected Arugal to leave 4.5 seconds after his last line. His spell takes him away after 2.5 seconds, as in CMaNGOS | The record judged anew: passed |
| `6.35` | The blows of the companion were not taken off its threat | `ally` lines carry the amount: passed |
| `6.23b` | `Holyshock` fell through the ground after the login, once in ten logins at that place. Not explained | It uses `Hallowed`: passed |
| `6.200` | No own blow before the fear, so "does not strike" says nothing. The second time the warrior stood turned away | It turns all the way round first; after a new start of the world |
| `6.152` | Mangle was in the book already: the trainer gives it from level 58 | `Mangler`, level 57; after a new start of the world |
| `6.133` | The step waited for a dummy within the range of Attack | It strikes until a blow lands: passed |
| `6.1b` | No miss in 244 blows, where about 9 are expected; 11 dodges. The formula of the server reads right (`MeleeTable.missChance`) | Open question: the cause is not found |
| `O.7` | Mark of the Wild was the ninth button of `Shifter`. After `O.7-preparation` the server still used the bar of the first summoning (`CompanionService.savedBars`) | In Moonglade, with the preparation before the first summoning; after a new start of the world |

Traps that this round showed: `range` in a step never counts for the Attack button, because the client gives it no range. A companion
uses only the first four spells of its bar. A character that is added in the middle of a file in `content/testers` moves the places
of the ones after it, while the running server still has the old order: put it last.

### After the round of 26 December on 9523c115

20 tests ran, and 4 of them again: 16 passed, none failed and 4 gave no verdict. D-42, D-43 and D-44 are confirmed in the client.
For D-41 the first Fireball ends Spell Reflection, but the test itself has no verdict yet.

| Test | What went wrong | Now |
|---|---|---|
| `6.201` | The client writes no line for a reflection: the Evoker hits itself, and the add-on left that out | The add-on writes it; needs a new start of the world, the warrior is dead |
| `6.200` | The scorpid attacked during the turning, and the warrior died before the step that counts | It waits for the attack; level 40, after a new start of the world |
| `6.192` | The second walk back went over a cliff | One walk back; after a new start of the world |
| `6.43` | The Screecher was too far for a nameplate | It walks up in the form of a star: passed |
| `6.92` | The strength changed at the same moment as the icon, and the check skipped that line | The sheet of that moment counts: passed |
| `6.90` | The chat was not recorded, and the log has no caster for an aura | `write-plan.ps1` records what a step waits for; the pull ends with the cast |

In the first run of `6.195` the sprite had no Fire Shield for 50 seconds, in the second it struck every 3.0 seconds. In memory every
sprite has it. Not explained.

`6.54` has no script: the check before a round finds no Scarshield Sentry near `Gatekeeper` after 12 seconds, although spawn 3341 is 7 yards
away.

### After the round of 26 December on fc811cd9

34 tests ran: 24 passed, 1 failed (`6.135`, D-44) and 9 gave no verdict. D-38, D-39 and D-40 are confirmed in the client.

| Test | What went wrong | Now |
|---|---|---|
| `6.192` | The character slid back along steep rock and died in the lava | A flat shore, in the Burning Steppes too |
| `6.200` | The scorpid stands 45 yards ahead, too far for a nameplate | First straight ahead, then a wider circle |
| `6.201` | A second Fireball bounced: Spell Reflection keeps its charge (D-41) | Waits for the repair; it now walks in the form of a star |
| `6.43` | A critical hit took the Screecher from 33% to dead, and a Kolkar Packhound joined | Level 28, at two Screechers with nothing else near |
| `6.196` | The last press of the target key took another elemental, out of range | It walks on until the chosen one is in range |
| `6.195` | No enemy was left for Frostbolt | Lower ranks, and Frostbolt first |
| `6.92`, `6.93` | The character did not have the profession Enchanting | It has it, after a new start of the world |
| `6.122` | `/equipslot` does nothing (D-43) | Waits for the repair |
| `6.135` | The box stays locked in the client after "Item is locked." (D-44) | Waits for the repair |
| `6.170`, `6.198` | `6.172` left the druid 8 yards aside | The start place may be 12 yards off |
| `6.147` | The check wanted a packet that the client rightly does not send | That check is off for this test |

A partly resisted spell loses fifths, not quarters. `6.93`, `6.124` and `6.173` need the test before them. `6.200` needs a new start of
the world. A round that comes back to a place after a long time without a player there can show D-42: a shield of an enemy that
strikes many times a second.

In reserve: `6.7` and at least 5 minutes later `6.14`, which needs the
enemy that `6.7` killed, and `6.103`, `2.11`, `6.30`, `6.16`, `6.41`. `6.199` was not seen in `7.11`: Arugal did not jump further than 30 yards.

A character of level 10 or higher has free talent points after a login, so the talent button of the client lights up.

`seconds` in `scenarios.csv` is the whole run for the tests of a round, from the start of the client to the start of the next one. A
character that is closed in a fight stays in the world for a minute, and the next test waits for that.

### The check before a round

`scenarios.csv` has one row per script: its character, start place and enemies, the distance within which the first enemy must be,
how long the character has to live, what it casts and carries, if it kills the enemy or walks off, and its place in the next round.
`ClientScenarioTest` (in `tbc-tests`, part of the ordinary tests) starts the world of the lab in memory, with the classes of the
server, the spawns of `database_backup` and the levels of `tbc-db`, and lets every character stand there for that time. It fails when

- the start place is another one than in `content/testers`, or the enemy does not come near enough;
- something stands between the character and its enemy all the time: then no spell reaches it;
- the character dies or falls below 10% health, twice out of two, or an enemy that is not in the row attacks it;
- a bow or gun has no ammunition in its slot, an item is missing, a spell is unknown or costs more than the character has;
- two tests of the round need the same enemy or a character that has walked off, or the round takes more than an hour.

A row with `no` in the column `round` may not run; `run-client-test.ps1` refuses it with the reason. Without the two database
files or the maps the check is skipped with the reason: that is not a pass. Such a test must not enter a round either.

Every row begins with a fixed chance of its own (`FixedChance`) and the clock of the world stands still between two ticks, so a red row is
red again and not bad luck. `9.3` still differs a little from run to run once the trainees come; it keeps more than 80% of its health.

The check plays no keys and no script: a wrong key, a turn that goes wrong or bad luck with a dodge shows only in the client. The
database file is a snapshot, so a spawn that changed later is not in it.

`contact` says what the character does at the enemy: `none`, `leave` (it stays where it is), `meet` (it stands beside the enemy and
is struck, with the second at which that begins) or `strike`. `heals` is the spell with which the script heals it. `|` stands
between two names when the world chooses one of them at its start.

A step with `Toward` goes after a name once a second: the nearest creature that is after the player, or else a companion, such as the one that
strikes the enemy. The world tells where they stand (`attackers` and `companions` of inspect_player). It stops at arm's length and faces them.

A step with `Route` walks past a list of points before its keys (`route.ps1`): the runner asks the world where the character stands and
which way it looks, turns and walks, and looks again. The same points are in `walks`, and the check wants a floor under each and no
wall between two of them. A test with `Chase` keeps who is after the player, where, and how many yards from the floor (`chase.ps1`);
that is what the world has, and only the pictures show the screen. After every test the runner tells during which step the client said
"not in line of sight"; outside `6.473` that may be a fault, so report it with the place.

In `6.46` the character first waits beside the route of three Defias Dockworkers and kills them, so that they do not mix with the
bodyguards; they are back after 5 minutes. In `7.10` no teleport within 90 seconds is `INCONCLUSIVE` too: one roll in three is the
place where he already stands.

`6.358`, `6.360` to `6.363` and `6.368` need `FreeEquipment.Enable = 1` before the start of the world and the client patch with War
Caster. The runner reads the setting in `world.log` and refuses the test when it is not on. With it on `6.212` fails rightly: nothing
is refused any more. `6.358` comes before a manual `6.359`, in which the same mage learns to use swords.

`-PlaceOnScreen` gives the place on the character screen when it differs from the order in `content/testers`.

The scenarios, every result and the defects are in [spec/07-rebuild/client-e2e](../../spec/07-rebuild/client-e2e/README.md); add a
line there after a run.

## Two clients

`run-two-clients.ps1 -Test 6.397` runs `tests\6.397-a.ps1` and `tests\6.397-b.ps1` at the same time. Each part is an ordinary test with a login, a
character, steps and a judgement of its own, and each has its own row in `scenarios.csv`.

- Part `a` runs in the client folder with `-2` behind the name, part `b` in that with `-3`; see "Playing during a round".
  `run-two-clients.ps1 -Test x -RemoveSecond` takes both folders away: first the link to `Data` itself, then the rest. A folder that the script did not make is refused.
- The first one logs in; the second one starts when the first is in the world. The meeting folder `<batch>-<test>-meeting` in `logs\client-e2e` tells the two
  runners how far the other is: `a.world`, `b.hello`, `a.end`.
- A step with `WaitFor = 'hello'` presses no key before the other one met its step `hello`; `WaitFor = 'world'` waits for the login.
  The seconds of a step count the waiting too: give the first step of `a` at least 120. When the other one stopped, the run ends with that reason.
- End `a` with a step that waits long enough: the group and the words of the other one are gone when a client closes.
- `Watch.talk` records say, yell, party and an invitation with the sender, the language and the exact text. The condition is
  `@{ cond = 'talk'; say = 'say'; from = 'Orcspeaker'; text = 'Well met.' }`; `say` is say, yell, party or invite. `Watch.member` records the name and
  health of party1, and the condition `member` waits for a name there. No `"` in a text.
- Each runner closes only its own client, and the character of the other one does not count as somebody else.
- One verdict for both: FAIL only when neither had a setup problem.

## Playing during a round

The player can keep WoW open and play while the tests run. Round 29 ran 16 times beside an open client at the login screen, which was left alone; with a player in the world it has not been tried yet.

- A test runs in a client folder of its own, `WoW-2.4.3-client-2`: own programs, `WTF`, `Interface`, `Screenshots`, `Errors`, `Logs` and `Cache`, and a link to
  `Data`. Settings and add-ons are copied from the client of the player at the start of each run; the runner writes nothing in that client. The
  records of ClientE2E in the folder stay, one per login, for the tests with `previous`.
- The runner only looks at processes in its own folder, and sends keys to and closes only the process that it started. It never touches another client.
- A client that starts puts its window in front for a moment. The runner gives the place back to the window that was there, during the first 22 seconds.
  `InFront` in `result.json` is the number of milliseconds that this took. Keys typed in that moment go to the test client.
- A login of the tests that somebody else uses makes the run `INCONCLUSIVE`. Characters that somebody made himself on such a login are not known to the runner.
- `player-watch.ps1 -Before before.json` writes down how the client of the player is, and `-After before.json` tells after the round what is not as it was: the
  process, the place of the window, the files in `WTF`, `Interface` and `Errors`, and who is in the world. It only looks.
- Without a player `6.300` can take that place for half an hour, with a login and a client folder of its own:
  `run-client-test.ps1 -Test 6.300 -Own ..\..\..\WoW-2.4.3-client-4`. The tests beside it stay away from Theramore, or they are `INCONCLUSIVE`; their `Others` has to
  name Readiness, and `6.300` has to pass itself.
- `Others` in `result.json` names who else was in the world, and how near (`others.ps1`). Within 40 yards the run is `INCONCLUSIVE`: that player
  can take a blow, a kill or an enemy from the test. Farther away it is only told. Inside a dungeon everybody has his own copy.

What cannot run while somebody plays:

- A new build or a restart of the world. First look at `list_online`; the player logs out, so that the character is saved.
- A client patch: every client folder reads the same `Data`, and an open client keeps the files.
- `6.394` and `6.395` start and stop a festival for the whole world. With somebody else there they are `INCONCLUSIVE` before the login.
- Tests that count slow ticks or broken ticks of the whole world (`Ticks`, `Saves`) can suffer from what the player does.

## How a test goes

- The observer takes a picture (jpg) when it sees the condition of a step; that tells the runner to go on with the keys
  of the next step. One tga picture means that the test is over.
- The ability under test always goes through its action button. Helper keys (F2 to F12) only prepare: select, start the
  swing, chat commands.
- A step with `setup` that is not reached makes the run `INCONCLUSIVE`, with the reason in `Setup` of `result.json`.
  That is no verdict about the ability. Other steps are judged from the record.
- Lua errors of the client are in `LuaErrors` of `result.json`; the player still sees them.
- Critical hits are recorded; test 2.1 counts them for half.
- `NotProven` in `result.json` lists what only a person can judge, such as animations. Use the pictures for that.
- The add-on is only in the client folder of the tests, and only during a run.
- The script closes only the client that it started.
- `KeysWithFocus` in `result.json` tells how many keys were sent while the client had the focus.
- A new crash report in `Errors` makes the run fail. Do not resize the window while a companion is out.

## Conversations with an NPC

`TalkTo` in `talk.ps1` gives a test its first two steps: F11 selects the NPC, F12 says `.tester talk`. The server then does with the selected NPC
what a right click does, by the same handler and with the same checks (`docs/features/tester-talk.md`); a window that a click would not open
stays closed, and the chat says why. **The click itself is not tested**, and every such test says so in `NotProven`; its scenario has the tag
`@zonder-klik` and the report repeats it.

From there on it is the client. `ClientE2E/Windows.lua` writes down which window is open (`window`, `windowgone`), its lines (`entry`, `entrygone`)
and what a helper key pressed (`pressed`, with the reason when it could not). The functions for the helper keys are in the table of
`docs/features/tester-talk.md`. A key presses the button that a player would press, and does nothing when that button is grey or not there.

- `PressOnce` presses one time and then looks; a key that is pressed again would buy or hand in twice.
- An NPC with one thing to choose and no quest shows no conversation: the client chooses by itself. Wait for the next window then.
- Every question that costs something is a window named `popup`; answer it with `ClientE2E_Press("StaticPopup1Button1")`.
- Compare XP and money with what they were before: a character gets XP for the place where it stands at its first login.
- `Rows`, `Row` and `TextOf` give the judge a window as it was at a moment.

## Walking up to an enemy

An add-on cannot read the place of an enemy, but the nameplate of the target tells its direction within 20 yards. The runner
taps A until the observer sees the plate in the middle of the view (`ahead`), then W until a button is in range (`reach`) or
the enemy is within 10 yards (`near`). `After` holds the first tap back until the picture of the step before is there.

A step with `spare` comes after everything that is judged. It ends the fight, so that the character can log out; dying in it
does not spoil the test.

## Traps in the setup

- A practice dummy that nobody hits for 10 seconds starts over, with an empty threat list.
- A test with `previous` reads the record of the last login on that account, so it must come right after its first part.
- A killed enemy stays away for a long time: nearly every `spawntimesecs` in the lab database is 12 times that of 2.4.3, and stays so (D-122).
  Take a respawn time from `database_backup/tbcmangos_lowlevel_snapshot.sql`, never from `tbc-db`: the kobolds of Northshire need 36 minutes,
  the murlocs of Tirisfal and many others an hour, the wizards 72 minutes. A round can kill them once, and a second try has to wait as long.
- Enemies wander: the bear up to 5 yards, the wizard 7. When it is not found, the run is `INCONCLUSIVE`.
- Two enemies with the same name look the same in the record. Another enemy with another name makes the run `INCONCLUSIVE`.

- A character stays in the world for a minute after its client was closed in a fight, and can die then. Fight practice
  dummies where possible. Holyshock dies after `2.6-alone`, also after Lay on Hands, and Knocked can die in `2.11`.
  Only a new start of the world brings them back.
- `2.6-companion` needs its character at the practice dummies: run `place-execute.ps1 -Who Holyshock` once per start of the
  world. It needs Readiness there and a living character, and resets nobody.
- The practicing guards hit dummies too. Such a dummy resets on its own clock and that ends the attack of the player, so
  `2.4` only takes a dummy at 100%.
- Execute rank 7 at full rage is lethal below 20%, and the dummy is whole again at once. `2.1` therefore goes on for a
  second round, in which Heroic Strike keeps the rage low.
- `recent_packets` keeps 64 packets. The runner stops looking after the first `CMSG_CAST_SPELL`, so `packets.json` proves
  that one cast reached the server and says nothing about later ones.

## The pace on foot

A character on foot runs at 7 yards a second, in a fight and out of it, unless `CalmPace.Speed` asks for less, and faster on a mount or with a
travel form. From fa93dadf until 2026-12-30 it was 4.75 out of combat by default. A script does not count on either: the runner holds `W`, `Q` and `E` as long as the distance asks for (`pace.ps1`), and what judges a speed
compares a bonus with 7 and not with the speed before it. `6.460` and `6.461` judge the pace itself and need the default of 7, `6.462` who follows.

By hand stay `6.436` and `6.437` (a click on a corpse), `6.454` and `6.455` (a click on a flight master) and `6.419` (three clients).
`9.7`, `9.10` and `9.13` are not in round 25; the chapel of `9.7` and `9.10` kills their character before the script is over.

## The cases that never ran

192 of the 571 cases have no result yet, of 11 it is not decided, and `9.7` counts as failed until it passes. The table sorts the 224 that had none before round 26, and what came later, by what a script needs; which group a case is in is an estimate until somebody tries it:

| Group | Cases | Which |
|---|---|---|
| Script written for round 26 | 22 | `5.7`, `6.279`, `6.295`, `6.296`, `6.298`, `6.299`, `6.302`, `6.34`, `6.439`, `6.468`, `6.469`, `6.54`, `9.2`, `7.5`, `7.7`, `9.7`, `9.8`, `9.9`, `9.10`, `9.11`, `9.13`, `9.14` |
| Possible with what the runner has now | 53 | `6.470`, `3.3`, `6.6`, `6.31`, `6.38`, `5.2`, `5.5`, `6.229`, `6.237`, `6.238b`, `6.247`, `6.252`, `6.262b`, `6.263`, `6.267`, `6.268`, `6.269`, `6.270`, `6.275b`, `6.276`, `6.286`, `6.289`, `6.301b`, `6.307`, `6.333`, `6.335`, `6.345`, `6.349`, `6.356`, `6.378`, `6.406b`, `6.419`, `6.438`, `6.175`, `6.176`, `6.187b`, `6.199`, `6.46b`, `6.55b`, `7.8`, `7.9`, `6.1a`, `6.1c`, `O.8`, `O.6`, `O.9`, `6.73`, `6.463`, `6.432`, `6.410`, `6.366`, `6.207`, `6.210` |
| Script written for round 27, orders as the menu of the portrait sends them | 1 | `6.421` |
| Script written for round 27, a route around walls | 4 | `6.472`, `6.473`, `6.474`, `6.475` |
| Script written for round 27, the window of the NPC opened by `.tester talk` | 20 | `2.10`, `4.6`, `4.7`, `4.8`, `4.9`, `4.10`, `6.326`, `6.359`, `6.369`, `6.389`, `6.392`, `6.445`, `6.446`, `6.456`, `6.458`, `6.459`, `6.464`, `6.465`, `6.466`, `6.467` |
| A conversation with an NPC without a script (quest, trainer, shop, stable, auction, flight) | 32 | `6.8`, `6.9`, `6.11`, `6.180`, `6.272`, `6.308`, `6.370`, `6.371`, `6.372`, `6.373`, `6.374`, `6.375`, `6.380`, `6.381`, `6.382`, `6.383`, `6.384`, `6.385`, `6.386`, `6.387`, `6.388`, `6.393`, `6.448`, `6.450`, `6.454`, `6.455`, `6.457`, `7.3`, `7.4`, `6.464b`, `6.465b`, `6.467b` |
| By hand: a click on an object, a corpse, a mailbox or a door | 26 | `6.72`, `3.1`, `3.6`, `3.7`, `6.130`, `6.131`, `6.134`, `6.137`, `6.138`, `6.142`, `6.144`, `6.145`, `6.146`, `6.182`, `6.183`, `6.188`, `6.203`, `6.129`, `6.209`, `6.391`, `6.412b`, `6.413b`, `6.436`, `6.437`, `7.2`, `9.15` |
| By hand: only to be seen, a click on the ground, a restart, another setting, or too long for a round | 60 | `7.15`, `6.67`, `2.11b`, `6.13a`, `6.13b`, `6.47`, `6.51`, `6.52`, `O.1`, `O.2`, `O.3`, `6.75`, `3.2`, `3.4`, `3.5`, `3.11`, `3.12`, `3.13`, `7.6`, `7.13`, `7.14`, `5.3`, `5.4`, `5.6`, `5.8`, `5.9`, `5.10`, `5.11`, `5.12`, `5.13`, `O.4`, `O.10`, `A.1`, `A.2`, `6.109`, `6.179`, `6.194`, `6.257`, `6.260`, `6.271`, `6.293`, `6.305`, `6.334`, `6.346`, `6.353`, `6.354`, `6.357`, `6.401`, `6.404`, `6.405`, `6.376`, `6.411`, `6.400`, `6.447`, `6.449`, `6.442`, `6.443`, `6.444`, `9.1`, `9.12` |
| Script written for round 28 | 14 | `6.476`, `6.477`, `6.478`, `6.273`, `6.274`, `6.178`, `6.181`, `6.325`, `6.153`, `6.108`, `6.24`, `6.471`, `6.379`, `6.10` |

The conversations had one cause: only opening the window of an NPC takes a right click, and an add-on can do the rest. `.tester talk`
opens it now; see "Conversations with an NPC". What is left of that group needs more than the window: a companion or an escort that walks
along, a stay of several minutes, a file of the server that changes, or a second NPC in another place.
`6.446` has another scenario now: Grumnus Steelshaper offers training only to who is a blacksmith already.

The add-on reads the character window (`sheet`), a tooltip (`tips`), talents, spells in the book (`known`), items in the bags
(`bag`), money, the kind of power, a skill (`skill`), the bars for breath and fatigue (`timers`) and whether the player has the control
(`control`), the number on the icon of a buff (`charges`), the other hand (`off`), and the pet (`pet`, `petbar`: its name, health, level,
spells, casts, and whether it is within about 10 yards), and records the window with loot, a fall, lava and drowning (`env`), and what of a blow was resisted. A helper key takes
the loot (`LootSlot`), sets gems or uses one item on another (`/cast Pick Lock` and `/use`).
Most cases that are left ask for a character or a place of their own; `6.6` and `6.31` have the notes below.

Some scripts show a part of their case, which stands in `NotProven`: `6.127` not the 30 seconds with less of the set, `6.185` not the horse
in the sea, `6.40` not that the general salutes back, `6.91` not Fire Blast with one ring, `6.93` not a restart of the server.
The money of a corpse (`6.203`) needs a click on the corpse. `6.139` and `6.135` take money from another window with loot, which goes
through the same code of the server (D-39).
`6.206` does not show that the tamed tiger attacks, `6.205` not that the voidwalker comes back by itself, `6.214` not the number after a new
login. `6.212` starts with a sword and a shield: only a new start of the world puts them back. `6.152` leaves the talents learned.
The two Blackguards of VanCleef have no script with a character of their own level: he, two guards at his side and the crew stand within
reach of every place on the ship, so such a character dies before he is at half his health.

**Why a click is not possible:** the client takes the place of the real mouse for every mouse message and ignores the place in the
message, so a click that is sent to the window lands where the mouse of the user is. The client has no command for an add-on
to talk to somebody or to open an object either. That needs the mouse itself, or a Windows session of its own. For an NPC the test server
helps (`.tester talk`); for an object, a corpse, a mailbox or a door nothing does.

## What stays manual

- `6.207` and `6.210`: the tamed animal has to die, or to fight long enough for its XP. `6.216`: a second sheep needs two targets.
- The look of movement: the run of Charge, the fall after Snap Kick, an enemy that walks to another target.
- That a dummy stays on its spot: an add-on cannot read the place of a creature. Compare the pictures.
- `2.5`: a second player or pet on the threat list. `2.6`: Righteous Defense with more than one attacker, and on an
  enemy: the client asks for a friend and never sends the cast.
- `2.11`: the word on the cast bar is written down, not judged.
- `6.14`: a second fight with an enemy that lived on. `6.34`: it needs a second player.
- `6.25`: that the wizard does not walk during the cast. `6.19`: that damage of the player can end the root.
- `6.46`: where the bodyguards appear, and that they leave two minutes later. `7.1`: that Vincent falls, and the gestures.
- `7.10`: to which place he jumps, as the client logs nothing of a jump, and the second jump from the stairs after 48 to 55 seconds.
- `6.67`: Blizzard and Flamestrike need a click on the ground. `6.72` and `6.73`: a click on the portal and on the innkeeper.
- `6.109`: another setting and a restart. `6.104`: Blink against a wall. `6.111`: Skullforge Reaver.
- `6.75`: it needs a restart of the server in the middle. `6.90` to `6.93`: no script yet.
- `6.257` Force of Nature: a click on the ground.
- `6.412b` and `6.413b`: the add-on cannot see a Soulwell or a table, and a click on it needs the mouse. The scripts of `6.412` and `6.413`
  prove that two companions take part by themselves and that the ritual ends long before its bar is empty. `6.414` proves the whole ritual.
- `6.440` and `6.441` need `Scripts.Enable = 1` in the configuration of the world.
- Mouse clicks in the world, sound, and everything in `NotProven` of a test.

- `6.6` Kill Command: the bear strikes for 32 to 41 every 2 seconds and taming takes 20; the hunter of level 10 does not live that long.
- `6.31` Debuffs at death: to rise again the character has to talk to the spirit healer or walk to its corpse.
- `6.51` and `6.52` sleeping lionesses, and `7.15` the look of a sheep: the client tells an add-on nothing of a pose or a model.

## A new test

It needs a row in `scenarios.csv`; run `ClientScenarioTest` before the first run in the client.

The time of the first step runs from the login; the runner presses its first key about 12 seconds later (`Loading`).

Add the cases to `evaluate-check.ps1` first: at least one good record, one failing and one with a setup problem.
Then write `tests/<name>.ps1`. The conditions are in the table `conditions` of `ClientE2E.lua`.
