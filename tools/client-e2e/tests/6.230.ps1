# 6.230 Judgement of Wisdom gives mana with some of the blows and does not run out while the paladin strikes. Judgement of Light takes its place.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Commander'; NeedsCommit = '0cd5583a'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; marks = $true; auras = $true; rage = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 7; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'wisdom'; cond = 'buff'; who = 'player'; spell = 'Seal of Wisdom'; seconds = 12; setup = 'no Seal of Wisdom' } }
        @{ Keys = @('7'); Every = 1700; Observe = @{ name = 'judged'; cond = 'debuff'; who = 'target'; spell = 'Judgement of Wisdom'; seconds = 25 } }
        # Judgement of Wisdom lasts 20 seconds without a blow.
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'strike'; cond = 'wait'; wait = 60; seconds = 62 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'light'; cond = 'buff'; who = 'player'; spell = 'Seal of Light'; seconds = 12; setup = 'no Seal of Light' } }
        @{ Keys = @('7'); Every = 1700; Observe = @{ name = 'other'; cond = 'debuff'; who = 'target'; spell = 'Judgement of Light'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The healing of Judgement of Light: the paladin has all the health', 'Whether the seal stays after Judgement', 'How often a blow gives mana'
    Judge = {
        $judged = Step 'judged'; $strike = Step 'strike'; $other = Step 'other'; $end = Step 'end'
        if (!$judged) { return }
        Check 'Judgement puts Judgement of Wisdom on the dummy' $judged.Met "$((Held 'marks' $judged.To).F.names)"
        if (!$strike) { return }
        $gone = First @(Lines 'marks' | Where-Object { $_.At -gt $judged.To -and $_.At -le $strike.To -and $_.F.names -notmatch 'Judgement of Wisdom' })
        # A dummy that has lost its 10,000 health is whole again at once, without debuffs. By then the 20 seconds have to be long over.
        $until = $(if ($gone) { $gone.At } else { $strike.To }); $beaten = $gone -and (Dealt ($judged.From - 2) ($gone.At + 0.1)) -ge 10000
        Check 'It stays while the paladin strikes' $(if (!$gone) { $true } elseif (!$beaten) { $false } elseif ($until - $judged.To -ge 25) { $true }) ('{0:0} s{1}' -f ($until - $judged.To), $(if ($beaten) { ', until the dummy was beaten' }))
        $blows = @(Lines 'log' 'SWING_DAMAGE', 'by=Commander' | Where-Object { $_.At -gt $judged.To + 0.3 -and $_.At -lt $strike.To - 0.5 })
        # 74 mana at a time; what comes back by itself is less.
        $mana = @(Lines 'rage'); $gains = 0
        foreach ($blow in $blows) {
            for ($i = 1; $i -lt $mana.Count; $i++) { if ([math]::Abs($mana[$i].At - $blow.At) -le 0.4 -and $mana[$i].F.now -ge $mana[$i - 1].F.now + 60) { $gains++; break } }
        }
        # Full mana hides the later ones, so one is enough; none at all in ten blows happens by chance once in a thousand times.
        Check 'Blows give mana back' $(if ($blows.Count -ge 10) { $gains -ge 1 }) "$gains of $($blows.Count) blows"
        if (!$other) { return }
        $names = "$((Held 'marks' $(if ($end) { $end.To } else { $other.To })).F.names)"
        Check 'Judgement of Light takes its place' ($other.Met -and $names -notmatch 'Judgement of Wisdom') $names
    }
}
