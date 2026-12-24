# 6.7b The same as 6.7 with another enemy: the Logger runs away at 15% health and comes back.
# It has 417 health, so the priest takes it down with small spells and it does not die in one blow.
$enemy = 'Venture Co. Logger'
$test = & (Join-Path $PSScriptRoot '6.7.ps1')
$test.Account = 'tester6'; $test.Character = 'Mender'
$test.Place = @{ map = 1; x = 1270.4; y = -190.3; radius = 5; fix = 'The start place in content/testers must be the one 10 yards from Logger 29476.' }
$test.Loading = 12
$test.Seconds = 300
$test.Patience = 5 # the Logger stays alive for the next test, it needs an hour to come back: no logout, the client is closed
$test.Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F3 = '/cast Smite(Rank 1)' }
$test.Watch.enemy = $enemy
$test.Watch.emote = $true
$test.Steps = @(
    @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 60; clear = 'F9'; setup = 'no Logger' } }
    @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Logger did not attack' } }
    @{ Keys = @('F3', 'F8'); Every = 1100; Observe = @{ name = 'low'; cond = 'low'; at = 15; emote = 'run away'; seconds = 150; setup = 'the Logger did not get to 15% alive' } }
    @{ Keys = @('F8'); Every = 400; Observe = @{ name = 'runs'; cond = 'apart'; seconds = 12 } }
    @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'returns'; cond = 'log'; kind = ''; by = "by=$enemy"; seconds = 30 } }
)
$test
