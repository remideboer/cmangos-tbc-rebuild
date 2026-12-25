# 6.191 The same rock with Slow Fall: no harm at all.
@{
    Account = 'tester14'; Character = 'Drifter'; NeedsCommit = '676370af'
    Place = @{ map = 1; x = -6118; y = -3248; radius = 3; fix = 'Only a new start of the world puts the character back on the rock.' }
    Seconds = 75
    Patience = 30
    Helpers = @{}
    Watch = @{ own = $true; sheet = $true; position = $true; auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'light'; cond = 'buff'; who = 'player'; spell = 'Slow Fall'; seconds = 30; setup = 'no Slow Fall' } }
        @{ Keys = @('W:3000'); Every = 60000; Observe = @{ name = 'float'; cond = 'wait'; wait = 14; seconds = 17 } }
    )
    NotProven = 'The slow way down; see the picture'
    Problem = {
        $float = Step 'float'; $from = if ($float) { Held 'position' $float.From }
        $to = Last (Lines 'position')
        $slow = First @(Spans 'buffs' 'Slow Fall')
        if ($from -and $to -and [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * 4400 / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * 2933.3 / 1e6, 2)) -lt 14) { 'the character did not run over the edge' }
        elseif ($slow -and $slow.To -and $float -and $slow.To -lt $float.To - 1) { 'Slow Fall was gone on the way down' }
    }
    Judge = {
        $float = Step 'float'; $hurt = @(Lines 'env')
        Check 'No harm from the fall' $(if ($hurt.Count) { $false } elseif ($float -and $float.Met) { $true }) $(if ($hurt.Count) { $hurt[0].Text } else { 'nothing' })
        $most = if ($float) { (Held 'sheet' $float.From).F.health }
        $least = (@(Lines 'own' | Where-Object { $float -and $_.At -ge $float.From } | ForEach-Object { $_.F.health }) | Measure-Object -Minimum).Minimum
        Check 'The health bar stays full' $(if ($null -ne $least) { $least -ge $most } elseif ($float -and $float.Met) { $true }) "$(if ($null -ne $least) { $least } else { $most }) of $most"
    }
}
