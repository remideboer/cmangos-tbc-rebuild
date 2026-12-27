# 6.403 Five trolls that belong together: the one that is attacked has the other four beside it after about two seconds.
$enemy = 'Witherbark Troll'
@{
    Account = 'tester24'; Character = 'Packhunter'; NeedsCommit = '4bbb6856'
    Seconds = 180
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; combat = $true; deaths = $true; enemy = $enemy; foes = $enemy; plates = $true }
    # The trolls stand still until a player is within 90 yards. Ten yards ahead they come, and run past some 15 yards away.
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 16; seconds = 19 } }
        # Then a quarter turn, with the face to their road. After three seconds the turn had not come yet (run 20261227-191303).
        @{ Keys = @('W:1600', 'A:500'); Every = 2000; Observe = @{ name = 'wake'; cond = 'wait'; wait = 4.5; seconds = 6 } }
        @{ Keys = @('F9'); Every = 400; Observe = @{ name = 'pass by'; cond = 'view'; seconds = 45; setup = 'the trolls did not come by' } }
        # Charge is for 8 to 25 yards.
        @{ Keys = @('F9', '2'); Every = 400; Observe = @{ name = 'pull'; cond = 'cast'; spell = 'Charge'; seconds = 15; setup = 'no Charge' } }
        # Longer costs this character its life.
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 7; seconds = 9 } }
        # Half a turn, and away.
        @{ Keys = @('A:1000'); Every = 600000; Observe = @{ name = 'turn'; cond = 'wait'; wait = 1.2; seconds = 3; spare = $true } }
        @{ Keys = @('W:9000'); Every = 600000; Observe = @{ name = 'away'; cond = 'quiet'; seconds = 40; spare = $true } }
    )
    NotProven = 'That they walk back together; see the pictures', 'What the client shows of the Taunt of one of them'
    Problem = {
        $pull = Step 'pull'
        $early = if ($pull) { First @(Lines 'log' | Where-Object { $_.Text -match 'by=Witherbark' -and $_.At -lt $pull.To - 1 }) }
        if ($early) { 'the trolls came before the pull' }
    }
    Judge = {
        $pull = Step 'pull'; $fight = Step 'fight'
        if (!$pull -or !$fight) { return }
        $kinds = @{}
        foreach ($line in @(Lines 'log' | Where-Object { $_.Text -match 'by=Witherbark' -and $_.At -ge $pull.To -and $_.At -le $fight.To })) { $by = $line.Text -replace '.*;by=([^;]+).*', '$1'; if (!$kinds[$by]) { $kinds[$by] = $line.At - $pull.To } }
        $told = ($kinds.Keys | Sort-Object | ForEach-Object { '{0} after {1:0.0} s' -f $_, $kinds[$_] }) -join ', '
        $trolls = @(Lines 'foe').Count
        Check 'The three Witherbark Trolls all fight' ($trolls -ge 3) "$trolls trolls; $told"
        foreach ($name in 'Witherbark Headhunter', 'Witherbark Shadowcaster') { Check "$name fights too" ([bool] $kinds[$name]) $told }
        $others = @($kinds.Keys | Where-Object { $_ -ne $definition.Watch.enemy } | ForEach-Object { $kinds[$_] })
        Check 'They come within some seconds of the pull' $(if ($others.Count) { ($others | Measure-Object -Maximum).Maximum -le 5 }) $told
    }
}
