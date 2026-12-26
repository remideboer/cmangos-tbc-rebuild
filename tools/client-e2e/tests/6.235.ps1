# 6.235 Hunter's Mark: stays on the dummy and makes Auto Shot stronger.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Marksman'; NeedsCommit = '0cd5583a'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; marks = $true; repeats = 4; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # A second press would stop it.
        @{ Keys = @('4'); Every = 9000; Observe = @{ name = 'shot'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Auto Shot'; by = 'by=Marksman'; seconds = 25; setup = 'Auto Shot did not begin' } }
        @{ Keys = @(); Observe = @{ name = 'without'; cond = 'wait'; wait = 50; seconds = 52 } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'mark'; cond = 'debuff'; who = 'target'; spell = "Hunter's Mark"; seconds = 12 } }
        # The dummy is beaten now and then, is whole again at once and has no mark then.
        @{ Keys = @('5'); Every = 9000; Observe = @{ name = 'with'; cond = 'wait'; wait = 70; seconds = 72 } }
    )
    NotProven = 'That every shot makes the mark stronger'
    Judge = {
        $mark = Step 'mark'; $with = Step 'with'
        if (!$mark) { return }
        Check "Hunter's Mark comes on the dummy" $mark.Met "$((Held 'marks' $mark.To).F.names)"
        if (!$mark.Met -or !$with) { return }
        $gone = First @(Lines 'marks' | Where-Object { $_.At -gt $mark.To -and $_.At -le $with.To -and $_.F.names -notmatch "Hunter's Mark" })
        # By then the dummy has lost its 10,000 health, by a shot at that moment.
        $until = $(if ($gone) { $gone.At } else { $with.To })
        $shot = @(Lines 'log' 'RANGE_DAMAGE;', 'by=Marksman' | Where-Object At -le ($until + 0.1))
        $beaten = $gone -and $shot -and $shot[-1].At -ge $until - 0.3 -and ($shot | ForEach-Object { $_.F.amount } | Measure-Object -Sum).Sum -ge 10000
        Check 'and stays' $(if (!$gone) { $true } elseif (!$beaten) { $false } elseif ($until - $mark.To -ge 10) { $true }) ('{0:0} s{1}' -f ($until - $mark.To), $(if ($beaten) { ', until the dummy was beaten' }))
        $shots = @(Lines 'log' 'RANGE_DAMAGE;spell=Auto Shot', 'by=Marksman' | ForEach-Object { [pscustomobject]@{ At = $_.At; Plain = $_.F.amount / $(if ($_.F.crit) { 2 } else { 1 }) } })
        $before = @($shots | Where-Object At -lt $mark.To | ForEach-Object Plain); $after = @($shots | Where-Object { $_.At -gt $mark.To + 1 -and "$((Held 'marks' ($_.At - 0.1)).F.names)" -match "Hunter's Mark" } | ForEach-Object Plain)
        $means = @($before, $after | ForEach-Object { ($_ | Measure-Object -Average).Average })
        # 110 to 440 attack power is 5 to 25 percent of a shot; one shot differs from another by a third, so the mean of twenty by some percent.
        Check 'The shots do more' $(if ($before.Count -ge 12 -and $after.Count -ge 18) { $means[1] -ge 1.03 * $means[0] }) ('{0:0} with {1} shots, then {2:0} with {3}' -f $means[0], $before.Count, $means[1], $after.Count)
    }
}
