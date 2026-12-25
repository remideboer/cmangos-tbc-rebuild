# 6.116, 6.117 and 6.143 One mage, one dummy: the length of the bars, Presence of Mind, Clearcasting, and a button that is pressed again
# and again during its own cast (D-30).
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Pyromancer'; NeedsCommit = 'f558780f'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 330
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    # The weakest Fireball, for many casts in a short time.
    Helpers = @{ F9 = '/targetenemy'; F5 = '/cast Fireball(Rank 1)' }
    Watch = @{ log = $true; cast = $true; bars = $true; auras = $true; rage = $true; cooldowns = @(3, 4); combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Four or five presses in one cast of 3 seconds.
        @{ Keys = @('1'); Every = 600; Observe = @{ name = 'pressed'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Fireball'; by = 'by=Pyromancer'; seconds = 25 } }
        @{ Keys = @('2'); Every = 900; Observe = @{ name = 'frost'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Frostbolt'; by = 'by=Pyromancer'; seconds = 25 } }
        @{ Keys = @('3'); Every = 900; Observe = @{ name = 'blast'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Fire Blast'; by = 'by=Pyromancer'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'still'; seconds = 8 } }
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'mind'; cond = 'buff'; who = 'player'; spell = 'Presence of Mind'; seconds = 15; setup = 'no Presence of Mind' } }
        @{ Keys = @('1'); Every = 900; Observe = @{ name = 'instant'; cond = 'faded'; who = 'player'; spell = 'Presence of Mind'; seconds = 10 } }
        @{ Keys = @('1'); Every = 900; Observe = @{ name = 'normal'; cond = 'started'; spell = 'Fireball'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'its end'; cond = 'still'; seconds = 8 } }
        # One in ten hits gives Clearcasting.
        @{ Keys = @('F5'); Every = 700; Observe = @{ name = 'clear'; cond = 'buff'; who = 'player'; spell = 'Clearcasting'; seconds = 120; setup = 'no Clearcasting in two minutes' } }
        @{ Keys = @('1'); Every = 900; Observe = @{ name = 'free'; cond = 'faded'; who = 'player'; spell = 'Clearcasting'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.2; seconds = 3 } }
    )
    NotProven = 'The text of the tooltips', 'The chance on Clearcasting'
    Judge = {
        $runs = @(BarRuns)
        $done = @(Lines 'cast' 'succeeded;spell=')
        $long = { param($run) $run.Start - $run.From }
        $text = { param($of) ($of | ForEach-Object { '{0:0.0}' -f (& $long $_) }) -join ', ' }
        $mind = Carried 'buffs' 'Presence of Mind'
        # 6.143: the first bar of all, under a shower of keys.
        $one = First @($runs | Where-Object Spell -eq 'Fireball')
        if ($one) {
            $to = if ($one.To) { $one.To } else { $finished.At }
            $in = { param($of) @($of | Where-Object { $_.At -gt $one.From + 0.1 -and $_.At -lt $to }).Count }
            $again = [math]::Max((& $in (Lines 'cast' 'failed;spell=Fireball')), (& $in (Lines 'error' 'in progress')))
            $moved = [math]::Max(0, $one.End - $one.Start)
            $landed = @($done | Where-Object { $_.F.spell -eq 'Fireball' -and [math]::Abs($_.At - $one.Start) -le 0.5 }).Count
            $over = $finished.At -gt $one.Start + 0.6
            Check '6.143 Pressing again does not start the cast over' $(if ($moved -gt 0.3 -or ($over -and !$landed)) { $false } elseif ($again -ge 2 -and $landed) { $true }) "$again presses in the cast, the end moved $('{0:0.0}' -f $moved) s$(if (!$landed) { ', no cast done in time' })"
        }
        $early = @($runs | Where-Object { !$mind -or $_.From -lt $mind.From })
        foreach ($spell in 'Fireball', 'Frostbolt') {
            $of = @($early | Where-Object Spell -eq $spell)
            Check "6.116 The bar of $spell takes 3 seconds" $(if ($of.Count) { !@($of | Where-Object { [math]::Abs((& $long $_) - 3) -gt 0.2 }).Count }) "$(& $text $of) s"
        }
        $blast = First @(Lines 'cooldown3' | Where-Object { $_.F.tenths -gt 16 })
        $used = First @($done | Where-Object { $_.F.spell -eq 'Fire Blast' })
        Check '6.116 Fire Blast waits 6.5 seconds' $(if ($blast) { [math]::Abs($blast.F.tenths - 65) -le 1 } elseif ($used -and $finished.At - $used.At -gt 1) { $false }) $(if ($blast) { '{0:0.0} s' -f ($blast.F.tenths / 10) } else { 'no cooldown' })
        if ($mind) {
            $end = if ($mind.To) { $mind.To } else { $finished.At }
            $bar = First @($runs | Where-Object { $_.Spell -eq 'Fireball' -and $_.From -ge $mind.From -and $_.From -lt $end - 0.1 })
            $quick = First @($done | Where-Object { $_.F.spell -eq 'Fireball' -and $_.At -ge $mind.From -and $_.At -le $end + 0.5 })
            Check '6.117 With Presence of Mind Fireball has no bar' $(if ($bar) { $false } elseif ($quick -and $mind.To) { $true } elseif ($timeouts -contains 'instant') { $false }) $(if ($bar) { "a bar of $(& $text $bar) s" } elseif ($quick) { 'at once' } else { 'no Fireball' })
            $next = First @($runs | Where-Object { $_.Spell -eq 'Fireball' -and $mind.To -and $_.From -ge $mind.To - 0.1 })
            Check '6.117 The next one takes 3 seconds again' $(if ($next) { [math]::Abs((& $long $next) - 3) -le 0.2 } elseif ($timeouts -contains 'normal') { $false }) $(if ($next) { "$(& $text $next) s" } else { 'none' })
            $wait = First @(Lines 'cooldown4' | Where-Object { $_.F.tenths -gt 16 })
            $right = $wait -and $mind.To -and $wait.At -ge $mind.To - 0.3 -and $wait.At -le $mind.To + 1
            Check '6.117 Its cooldown begins after that Fireball' $(if ($right) { $true } elseif ($wait -or ($mind.To -and $finished.At - $mind.To -gt 2)) { $false }) $(if ($wait -and $mind.To) { '{0:0.0} s after it' -f ($wait.At - $mind.To) } elseif ($wait) { 'before it' } else { 'no cooldown' })
        }
        $clear = Carried 'buffs' 'Clearcasting'
        if ($clear) {
            # The one that was in the air or under way when it came: a cast that is done in the same moment does not use it.
            $free = First @($done | Where-Object { $_.At -gt $clear.From + 0.25 })
            $paid = Last @($done | Where-Object { $_.F.spell -eq 'Fireball' -and $_.At -lt $clear.From - 0.7 })
            $price = if ($free) { ManaSpent $free.At }; $usual = if ($paid) { ManaSpent $paid.At }
            Check '6.117 With Clearcasting a spell costs no mana' $(if ($null -eq $price -or !$usual -or $usual -lt 15) { $null } else { $price -le 0 }) "$price mana, $usual without it"
            Check '6.117 That takes Clearcasting away' $(if ($free -and $clear.To) { [math]::Abs($clear.To - $free.At) -le 1 } elseif ($free -and $finished.At - $free.At -gt 1) { $false }) $(if ($clear.To) { "gone at $($clear.To) s" } else { 'it stays' })
        }
    }
}
