# 6.55 The same as 6.53 with a Searing Ghoul, which casts its Fire Shield on itself as it spawns: it still burns after a minute.
# The aura itself (13377) is not in the Spell.dbc of the client, so no icon can show it; the damage (13376) is.
$enemy = 'Searing Ghoul'
$test = & (Join-Path $PSScriptRoot '6.53.ps1')
$test.Character = 'Scorcher'
$test.Place = @{ map = 0; x = 1453.6; y = -1247.7; radius = 3; fix = 'The start place in content/testers must be the one 4 yards from Ghoul 45456.' }
$test.Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
$test.Watch.enemy = $enemy
$test.Loading = 6 # it attacks at once
# The spawn can be the login, so the fight must last longer than the 30 seconds of a shield that runs out. The character never walks,
# turns or strikes: the Ghoul stands on the upper floor of a house, where the walk from the street ended three times.
$test.Steps = @(
    @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Ghoul' } }
    @{ Keys = @('2'); Every = 3000; Observe = @{ name = 'fight'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 30; setup = 'the Ghoul did not attack' } }
    @{ Keys = @('F8'); Every = 3000; Observe = @{ name = 'burns'; cond = 'wait'; wait = 45; seconds = 48 } }
)
$test.NotProven = 'The flames around the Ghoul; see the pictures', 'That it has the shield again after its respawn, an hour later'
$test
