# 6.320 Zandalarian Hero Charm gives twelve applications and every spell costs one; Six Demon Bag throws a random spell.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '5086d4cc'
    Seconds = 230
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false # both trinkets come from helpers
    Helpers = @{ F9 = '/targetenemy'; F8 = '/use Zandalarian Hero Charm'; F7 = '/use Six Demon Bag' }
    Watch = @{ log = $true; cast = $true; auras = $true; marks = $true; charges = @('Unstable Power'); enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'rested'; mana = 700; seconds = 100; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'charm'; cond = 'buff'; who = 'player'; spell = 'Unstable Power'; seconds = 15 } }
        # The buff lasts 20 seconds.
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'burn'; cond = 'wait'; wait = 9; seconds = 11 } }
        # Two trinkets share a cooldown.
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'wait'; wait = 32; seconds = 35 } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'bag'; cond = 'cast'; spell = 'Six Demon Bag'; seconds = 30; setup = 'the client did not use Six Demon Bag' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Which spells the bag can throw, and the felhound'
    Judge = {
        $charm = Step 'charm'; $burn = Step 'burn'; $bag = Step 'bag'; $end = Step 'end'
        if ($charm) {
            $numbers = @(Lines 'charges1' | Where-Object { $_.At -ge $charm.From -and $_.At -le $charm.To + 0.5 } | ForEach-Object { [int] $_.F.now })
            Check 'The charm gives twelve applications' ($charm.Met -and $numbers -contains 12) "$($numbers -join ', ')"
        }
        if ($burn -and $charm.Met) {
            $casts = @(Lines 'cast' 'succeeded;spell=Scorch' | Where-Object { $_.At -gt $charm.To -and $_.At -le $burn.To + 4 }).Count
            $first = [int] (Held 'charges1' ($charm.To + 0.3)).F.now
            $left = [int] (Held 'charges1' ($burn.To + 4)).F.now
            Check 'Every Scorch costs one' $(if ($casts -ge 2) { $first - $left -eq $casts }) "$first to $left with $casts casts"
        }
        if ($end) {
            $names = 'Fireball|Frostbolt|Chain Lightning|Enveloping Winds|Polymorph'
            $seen = First @(@(Lines 'log' 'by=Igniter') + @(Lines 'marks') + @(Lines 'debuffs') | Where-Object { $_.At -ge $bag.To - 0.3 -and $_.Text -match $names })
            Check 'Six Demon Bag throws a spell' $(if ($seen) { $true }) $(if ($seen) { $seen.Text } else { 'nothing seen, which can be the felhound' })
        }
    }
}
