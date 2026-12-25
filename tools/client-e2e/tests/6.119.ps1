# 6.119 Shadow Word: Pain for 24 seconds, and Inner Focus makes one spell free.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Innerfocus'; NeedsCommit = 'f558780f'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; auras = $true; marks = $true; rage = $true; cast = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'pain'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 20; setup = 'no Shadow Word: Pain on the dummy' } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'clean'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 32 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'focus'; cond = 'buff'; who = 'player'; spell = 'Inner Focus'; seconds = 15; setup = 'no Inner Focus' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'free'; cond = 'cast'; spell = 'Shadow Word: Pain'; seconds = 12; setup = 'the first spell was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'between'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'paid'; cond = 'cast'; spell = 'Shadow Word: Pain'; seconds = 12; setup = 'the second spell was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.2; seconds = 3 } }
    )
    NotProven = 'The 15% of Improved Power Word: Shield'
    Judge = {
        $pain = Carried 'marks' 'Shadow Word: Pain'
        $time = if ($pain) { $(if ($pain.To) { $pain.To } else { $finished.At }) - $pain.From }
        Check 'Shadow Word: Pain lasts 24 seconds' $(if ($pain -and $pain.To) { [math]::Abs($time - 24) -le 1 } elseif ($time -gt 26) { $false }) $(if ($pain) { '{0:0.0} s' -f $time })
        $focus = Carried 'buffs' 'Inner Focus'
        if (!$focus) { return }
        $casts = @(Lines 'cast' 'succeeded;spell=Shadow Word: Pain' | Where-Object At -gt $focus.From)
        $prices = @($casts | ForEach-Object { ManaSpent $_.At })
        Check 'The first spell after Inner Focus costs no mana' $(if ($prices.Count) { $prices[0] -le 0 }) "$($prices[0]) mana"
        Check 'The second one does' $(if ($prices.Count -ge 2) { $prices[1] -ge 300 }) "$($prices[1]) mana"
        Check 'Inner Focus is gone after the first' $(if ($casts.Count -and $focus.To) { [math]::Abs($focus.To - $casts[0].At) -le 1 } elseif ($casts.Count -and $finished.At - $casts[0].At -gt 1.5) { $false }) $(if ($focus.To) { "gone at $($focus.To) s" } else { 'it stays' })
    }
}
