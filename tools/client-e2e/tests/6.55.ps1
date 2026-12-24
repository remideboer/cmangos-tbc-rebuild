# 6.55 The same as 6.53 with a Searing Ghoul, which casts its Fire Shield on itself as it spawns: it still burns after a minute.
# The aura itself (13377) is not in the Spell.dbc of the client, so no icon can show it; the damage (13376) is.
$enemy = 'Searing Ghoul'
$test = & (Join-Path $PSScriptRoot '6.53.ps1')
$test.Character = 'Scorcher'
$test.Place = @{ map = 0; x = 1463.7; y = -1233.5; radius = 5; fix = 'The start place in content/testers must be the one 20 yards from Ghoul 45456.' }
$test.Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
$test.Watch.enemy = $enemy
$test.Steps = @(
    # The spawn can be the login. A level 40 is left alone at 20 yards.
    @{ Keys = @(); Observe = @{ name = 'long ago'; cond = 'wait'; wait = 45; seconds = 48 } }
) + @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy) + @(
    @{ Keys = @('W:200', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 30; setup = 'the Ghoul did not attack' } }
    @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'burns'; cond = 'wait'; wait = 18; seconds = 22 } }
)
$test.NotProven = 'The flames around the Ghoul; see the pictures', 'That it has the shield again after its respawn, an hour later'
$test
