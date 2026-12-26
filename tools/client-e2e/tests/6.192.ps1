# 6.192 Lava burns every 2 seconds for about 600, and Fire Ward takes the first burns.
@{
    Account = 'tester14'; Character = 'Ember'; NeedsCommit = '676370af'
    Place = @{ map = 0; x = -7760; y = -1220; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 90
    Patience = 30
    Helpers = @{}
    Watch = @{ own = $true; sheet = $true; position = $true; auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'ward'; cond = 'buff'; who = 'player'; spell = 'Fire Ward'; seconds = 30; setup = 'no Fire Ward' } }
        @{ Keys = @('W:2000'); Every = 60000; Observe = @{ name = 'burn'; cond = 'env'; type = 'LAVA'; count = 4; seconds = 20 } }
        # The lava is shallow; backwards is slower. Once: twice as far back is a cliff, a deadly fall in round eleven.
        @{ Keys = @('S:4000'); Every = 60000; Observe = @{ name = 'out'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'dry'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'Fire resistance against lava'
    Problem = {
        $burn = Step 'burn'; $from = if ($burn) { Held 'position' $burn.From }; $to = if ($burn) { Held 'position' $burn.To }
        if (!@(Lines 'env').Count -and (!$to -or $from.At -eq $to.At)) { 'the character did not walk' }
    }
    Judge = {
        $burns = @(Lines 'env' 'type=LAVA'); $burn = Step 'burn'; $first = First $burns
        Check 'Lava burns' $(if ($first) { $true } elseif ($burn -and !$burn.Met) { $false }) "$($burns.Count) times"
        if (!$first) { return }
        Check 'Fire Ward takes the first one' ($first.F.amount -eq 0 -and $first.F.absorbed -ge 600) $first.Text
        $bare = @($burns | Where-Object { !$_.F.absorbed })
        Check 'Later about 600' $(if ($bare.Count) { !@($bare | Where-Object { $_.F.amount -lt 600 -or $_.F.amount -gt 615 }).Count }) (($bare | ForEach-Object { $_.F.amount }) -join ', ')
        $inside = @($burns | Where-Object { $burn -and $_.At -le $burn.To + 0.1 })
        $gaps = @(for ($i = 1; $i -lt $inside.Count; $i++) { $inside[$i].At - $inside[$i - 1].At })
        Check 'Every 2 seconds' $(if ($gaps.Count) { [math]::Abs(($gaps | Measure-Object -Average).Average - 2) -le 0.3 }) (($gaps | ForEach-Object { '{0:0.0}' -f $_ }) -join ', ')
        $dry = Step 'dry'
        $late = @($burns | Where-Object { $dry -and $_.At -gt $dry.From })
        # Still burning can also mean that the way out failed.
        Check 'Nothing out of the lava' $(if ($dry -and $dry.Met -and !$late.Count) { $true }) "$($late.Count) burns"
    }
}
