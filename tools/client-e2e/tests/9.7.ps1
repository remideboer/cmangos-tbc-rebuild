# The chapel of the Scarlet Monastery with four companions, three of them healers. 9.7: Mograine calls everybody. 9.8: he falls and Whitemane comes.
# 9.9: at half her health she puts everybody to sleep and brings him back. 9.11: Dominate Mind. 9.10: both die for good, she first.
# The character has level 42: a level 70 resists every spell of them. Consecration and Righteous Fury keep more than forty
# Scarlets on it, or they go for the healers. The healers are passive: they stay with the paladin and heal, and do not walk along to strike.
# The warrior waits for nearly a minute and the paladin only uses Consecration, so that the crowd gets thinner before Whitemane comes.
$enemy = 'Scarlet Commander Mograine'; $she = 'High Inquisitor Whitemane'
@{
    Account = 'tester33'; Character = 'Penitent'; NeedsCommit = 'cd2238fb'
    Place = @{ map = 189; x = 1165.5; y = 1409.5; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 680
    Patience = 5 # Scarlets can be left: no logout, the client is closed
    Casts = $false
    Chase = $true
    Helpers = @{ F2 = "/say .companion summon Verger`n/say .companion summon Almoner`n/say .companion summon Chaplain`n/say .companion summon Sexton"; F3 = "/say .companion role 1 healer`n/say .companion role 2 healer`n/say .companion role 3 healer`n/run for i=2,4 do SendAddonMessage('CompanionBar','Action;'..i..';10;0','WHISPER',UnitName('player'))end"
        F4 = "/target $she"; F5 = "/target $she`n/startattack"; F6 = "/target $enemy`n/startattack"; F7 = '/startattack'; F8 = "/petdefensive`n/petattack"; F9 = "/target $enemy"; F10 = "/stopattack`n/petfollow"; F11 = "/petpassive`n/petfollow" }
    Watch = @{ log = $true; chat = $true; said = $true; auras = $true; enemyCast = $true; deaths = $true; control = $true; own = $true; healer = $enemy; ally = 'Verger'; enemy = $she }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'four'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'roles'; cond = 'chat'; text = 'role set'; seconds = 20; setup = 'no role for the healers' } }
        @{ Keys = @('3'); Every = 2000; Observe = @{ name = 'fury'; cond = 'buff'; who = 'player'; spell = 'Righteous Fury'; seconds = 12; setup = 'no Righteous Fury' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 20; setup = 'no Mograine with full health' } }
        # The warrior strikes first, as in round 26: D-83 sent his fight to another copy of the chapel, and D-85 left the boss without spells.
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'pull'; cond = 'ally'; kind = 'SWING_'; by = 'by=Verger'; to = "to=$enemy"; seconds = 30; setup = 'Verger did not strike Mograine first' } }
        # Then he comes back and waits, so that Mograine turns to the paladin: only on the player does the client show how long the hammer lasts.
        @{ Keys = @('F11'); Every = 60000; Observe = @{ name = 'hold'; cond = 'wait'; wait = 1; seconds = 3 } }
        # Consecration from the start: without it they left the paladin for the healers, who died within half a minute (round 27).
        @{ Keys = @('2', 'F7', 'W:400'); Every = 900; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 40; setup = 'no blow on Mograine' } }
        # From here to the next step the rehearsal plays the same: column follows of scenarios.csv.
        @{ Keys = @('2', 'F10'); Every = 1200; Observe = @{ name = 'hammer'; cond = 'wait'; wait = 52; seconds = 55 } }
        @{ Keys = @('2', 'F6', 'F8'); Every = 1200; Observe = @{ name = 'fall'; cond = 'said'; text = 'Mograine has fallen'; ever = $true; seconds = 150; setup = 'Mograine did not fall' } }
        @{ Keys = @('F4', '2'); Every = 1200; Observe = @{ name = 'smite'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Holy Smite'; by = "by=$she"; seconds = 30 } }
        # Without a wait for a blow of the paladin: in round 29 they never came near her, and the script stopped there with her at 17%.
        @{ Keys = @('F5', 'F8', '2'); Every = 1200; Observe = @{ name = 'arise'; cond = 'said'; text = 'Arise, my champion!'; ever = $true; seconds = 120; setup = 'Whitemane kept more than half her health' } }
        @{ Keys = @(); Observe = @{ name = 'risen'; cond = 'said'; text = 'At your side, milady!'; seconds = 15 } }
        @{ Keys = @('F9'); Every = 500; Observe = @{ name = 'whole'; cond = 'target'; unit = $enemy; full = 50; seconds = 10 } }
        # Nobody strikes them until she has used Dominate Mind: a chance every tenth of a second, and one in three is resisted.
        @{ Keys = @('F10', '2'); Every = 1500; Observe = @{ name = 'mind'; cond = 'debuff'; who = 'player'; spell = 'Dominate Mind'; seconds = 90 } }
        @{ Keys = @(); Observe = @{ name = 'taken'; cond = 'control'; on = $false; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'free'; cond = 'control'; on = $true; seconds = 20 } }
        # In round 30 only the warrior struck her, and she healed herself faster than that. In round 32 the paladin struck too, until the second
        # Dominate Mind (D-110). She takes the paladin about every half minute, so this lasts.
        @{ Toward = @($she, 'Verger'); Keys = @('F5', 'F8', '2'); Every = 900; Observe = @{ name = 'her end'; cond = 'death'; unit = $she; seconds = 240; setup = 'Whitemane lived on' } }
        @{ Toward = @($enemy, 'Verger'); Keys = @('F6', 'F8', '2'); Every = 900; Observe = @{ name = 'his end'; cond = 'death'; unit = $enemy; seconds = 150; setup = 'Mograine lived on' } }
        @{ Keys = @('2'); Every = 1500; Observe = @{ name = 'stay'; cond = 'wait'; wait = 10; seconds = 12 } }
    )
    NotProven = 'That he lies on the ground and cannot be selected or looted, and the open door; see the pictures', 'His voice and hers', 'What the two carry', 'That she never uses Dominate Mind on a player alone', 'The way back after a lost fight (9.12)'
    Judge = {
        $he = 'Scarlet Commander Mograine'; $she = 'High Inquisitor Whitemane'
        $pull = First @(Lines 'ally' @('SWING_', 'by=Verger', "to=$he"))
        $mine = First @(Lines 'log' @('by=Penitent', "to=$he"))
        Check '9.7: a companion strikes first' $(if ($pull -and (!$mine -or $mine.At -gt $pull.At)) { $true }) $(if ($pull) { 'Verger' } else { 'not seen' })
        $call = First (Lines 'said' @("by=$he", 'must be purified'))
        Check '9.7: he says "They must be purified!"' $(if ($call) { $true } elseif ($pull -and $finished.At - $pull.At -gt 3) { $false }) $(if ($call) { 'at the pull' } else { 'not a word' })
        $fallen = First (Lines 'said' @("by=$she", 'Mograine has fallen'))
        $end = if ($fallen) { $fallen.At } else { $finished.At }
        $struck = @(Lines 'log' 'to=Penitent' | Where-Object { $_.F.by -like 'Scarlet *' -and $_.F.by -ne $he -and $_.At -le $end } | ForEach-Object { $_.F.by } | Select-Object -Unique)
        Check '9.7: the Scarlets of the chapel join him' $(if ($struck.Count -ge 3) { $true } elseif ($pull -and $end - $pull.At -gt 12) { $false }) ($struck -join ', ')
        # On whom he uses them is up to who has his attention: the player or the warrior.
        $crusader = First @(@(Lines 'log' @('spell=Crusader Strike', "by=$he")) + @(Lines 'ally' @('spell=Crusader Strike', "by=$he")) | Where-Object { $_ } | Sort-Object At)
        Check '9.7: he uses Crusader Strike' $(if ($crusader) { $true } elseif ($pull -and $end - $pull.At -gt 16) { $false }) $(if ($crusader) { 'after {0:0.0} s' -f ($crusader.At - $pull.At) } else { 'not seen' })
        $hammer = First @(Spans 'debuffs' 'Hammer of Justice')
        $other = First @(Lines 'ally' @('spell=Hammer of Justice', "by=$he"))
        Check '9.7: and Hammer of Justice, 5 seconds' $(if ($hammer -and $hammer.To) { $hammer.To - $hammer.From -le 5.6 } elseif (!$hammer -and !$other -and $pull -and $end - $pull.At -gt 18) { $false }) $(if ($hammer -and $hammer.To) { '{0:0.0} s' -f ($hammer.To - $hammer.From) } elseif ($other) { 'only on a companion, and there it does not show how long' } else { 'not seen' })
        # 9.8
        if (!$fallen) { return }
        $arise = First (Lines 'said' @("by=$she", 'Arise, my champion!'))
        $side = First (Lines 'said' @("by=$he", 'At your side, milady!'))
        $down = if ($side) { $side.At } elseif ($arise) { $arise.At } else { $finished.At }
        $own = @(Lines 'log' @('by=Penitent', "to=$he") | Where-Object { $_.At -gt $fallen.At + 0.5 -and $_.At -lt $down })
        Check '9.8: nobody strikes him while he is down' (!$own.Count) "$($own.Count) blows"
        $calm = First @(Lines 'combat' 'on=0' | Where-Object { $_.At -gt $fallen.At -and $_.At -lt $down })
        Check '9.8: the fight goes on' (!$calm) $(if ($calm) { 'over after {0:0.0} s' -f ($calm.At - $fallen.At) } else { 'in combat' })
        $smite = First (Lines 'log' @('spell=Holy Smite', "by=$she"))
        Check '9.8: Whitemane comes with Holy Smite' $(if ($smite) { $smite.At -gt $fallen.At } elseif ($down - $fallen.At -gt 25) { $false }) $(if ($smite) { '{0:0.0} s after her words' -f ($smite.At - $fallen.At) } else { 'no Holy Smite' })
        # The door stands at x 1173 and her own room is behind it. The world tells her place while she is after the player.
        $hers = @([regex]::Matches($Packets, '=High Inquisitor Whitemane/([-\d.]+)/([-\d.]+)/') | ForEach-Object { [double]::Parse($_.Groups[1].Value, [cultureinfo]::InvariantCulture) })
        $deep = ($hers | Measure-Object -Minimum).Minimum
        Check '9.8: she walks through her door into the chapel' $(if ($hers.Count) { if ($deep -lt 1171) { $true } elseif ($finished.At - $fallen.At -gt 25) { $false } }) $(if ($hers.Count) { "to x $deep, the door is at 1173" } else { 'the world never had her after the player' })
        # 9.9
        $low = @(Lines 'enemy' | Where-Object { $_.F.dead -eq 0 -and $_.F.health -gt 0 -and $_.F.health -lt 40 }).Count
        $sleep = First @(Spans 'debuffs' 'Deep Sleep')
        if (!$arise) { Check '9.9: she brings him back' $(if ($low) { $false }) 'not a word'; return }
        $health = Last @(Lines 'enemy' | Where-Object { $_.At -lt $arise.At })
        Check '9.9: that happens below half her health' ($health.F.health -le 50) "at $($health.F.health)%"
        Check '9.9: first everybody falls asleep' $(if ($sleep) { $sleep.From -le $arise.At + 0.3 -and $sleep.From -ge $arise.At - 9 } else { $false }) $(if ($sleep) { '{0:0.0} s before her words' -f ($arise.At - $sleep.From) } else { 'no Deep Sleep' })
        if ($sleep -and $sleep.To) { Check '9.9: for at most 10 seconds' ($sleep.To - $sleep.From -le 10.7) ('{0:0.0} s' -f ($sleep.To - $sleep.From)) }
        $bar = First @(Lines 'enemycast' 'spell=Scarlet Resurrection')
        Check '9.9: a bar for Scarlet Resurrection' $(if ($bar) { $true }) $(if ($bar) { '{0:0.0} s before her words' -f ($arise.At - $bar.At) } else { 'not seen' })
        Check '9.9: he says "At your side, milady!"' $(if ($side) { $side.At - $arise.At -ge 2 -and $side.At - $arise.At -le 9 } elseif ($finished.At - $arise.At -gt 10) { $false }) $(if ($side) { '{0:0.0} s later' -f ($side.At - $arise.At) } else { 'not a word' })
        if (!$side) { return }
        $again = First @(Lines 'target' | Where-Object At -gt $side.At)
        Check '9.9: he can be selected again, with his health' $(if ($again) { $again.F.health -ge 50 } elseif ($finished.At - $side.At -ge 9) { $false }) $(if ($again) { "$($again.F.health)%" } else { 'not selected' })
        $lay = First (Lines 'heal' @('spell=Lay on Hands', "to=$she"))
        Check '9.9: Lay on Hands makes her whole' $(if ($lay) { $true }) $(if ($lay) { "$($lay.F.amount) health" } else { 'not in the combat log' })
        $both = foreach ($who in $he, $she) { First @(@(Lines 'log' @("by=$who", 'to=Penitent')) + @(Lines 'ally' "by=$who") | Where-Object At -gt ($side.At + 1)) }
        Check '9.9: and both fight on' $(if (@($both).Count -eq 2) { $true } elseif ($finished.At - $side.At -gt 25) { $false }) "$(@($both).Count) of 2"
        # 9.11: a chance every tenth of a second, 5 to 10 seconds after she fights again; one in three is resisted.
        $hers = First @(Lines 'death' $she | Where-Object At -gt $side.At)
        $last = if ($hers) { $hers.At } else { $finished.At }
        $mind = First @(Spans 'debuffs' 'Dominate Mind' | Where-Object From -gt $side.At)
        Check '9.11: Dominate Mind takes the player over' $(if ($mind) { $true } elseif ($last - $side.At -gt 60 -and !@(Lines 'log' 'SPELL_MISSED;spell=Dominate Mind').Count) { $false }) $(if ($mind) { '{0:0.0} s after he stood up' -f ($mind.From - $side.At) } else { 'not in {0:0} s' -f ($last - $side.At) })
        if ($mind) {
            $lost = First @(Lines 'control' 'on=0' | Where-Object { [math]::Abs($_.At - $mind.From) -le 1.5 })
            $free = if ($lost) { First @(Lines 'control' 'on=1' | Where-Object At -gt $lost.At) }
            Check '9.11: the keys do nothing meanwhile' ([bool] $lost) $(if ($lost) { 'control lost' } else { 'control kept' })
            Check '9.11: and the player gets the control back' $(if ($free) { $true } elseif ($lost -and $finished.At - $lost.At -gt 20) { $false }) $(if ($free) { 'after {0:0.0} s' -f ($free.At - $lost.At) } else { 'not seen' })
        }
        # 6.528, D-110: it only went wrong when the player was striking as she took over, and stayed wrong after that.
        $taken = @(Spans 'debuffs' 'Dominate Mind' | Where-Object { $_.From -gt $side.At -and $_.To })
        $stop = if ($hers) { $hers.At } else { $finished.At }
        $swings = 0; $time = 0.0; $times = 0
        for ($i = 0; $i -lt $taken.Count; $i++) {
            $since = $taken[$i].From
            if (!$times -and !@(Lines 'log' 'SWING_', 'by=Penitent' | Where-Object { $_.At -gt $since - 8 -and $_.At -lt $since }).Count) { continue }
            $times++
            $from = $taken[$i].To; $to = if ($i + 1 -lt $taken.Count) { $taken[$i + 1].From } else { $stop }
            if ($to -le $from) { continue }
            $time += $to - $from
            $swings += @(Lines 'log' 'SWING_', 'by=Penitent' | Where-Object { $_.At -gt $from -and $_.At -le $to }).Count
        }
        if ($times) { Check '6.528: after Dominate Mind the player strikes again' $(if ($swings) { $true } elseif ($time -ge 30) { $false }) ('{0} blows in {1:0} s, after {2} times' -f $swings, $time, $times) }
        # 9.10
        $dead = @{ $he = @(Lines 'death' $he | Where-Object At -gt $side.At); $she = @(Lines 'death' $she) }
        foreach ($who in $he, $she) { Check "9.10: $who dies once" $(if ($dead[$who].Count) { $dead[$who].Count -eq 1 }) "$($dead[$who].Count) times" }
        if (!$dead[$he].Count -or !$dead[$she].Count) { return }
        $over = [math]::Max($dead[$he][0].At, $dead[$she][0].At)
        $calls = @(Lines 'said' 'Mograine has fallen').Count + @(Lines 'said' 'Arise, my champion!').Count + @(Lines 'said' 'At your side, milady!').Count
        Check '9.10: there is no second scene' $(if ($calls -gt 3) { $false } elseif ($finished.At - $over -ge 8) { $true }) "$calls calls"
        $blow = First @(Lines 'log' 'to=Penitent' | Where-Object { $_.F.by -in $he, $she -and $_.At -gt $dead[$_.F.by][0].At + 0.5 })
        Check '9.10: neither of them fights on' $(if ($blow) { $false } elseif ($finished.At - $over -ge 8) { $true }) $(if ($blow) { $blow.Text } else { 'no blow' })
    }
}
