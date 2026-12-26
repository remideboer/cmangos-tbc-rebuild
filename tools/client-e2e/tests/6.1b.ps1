# 6.1b A character of a low level misses now and then, and a dummy dodges now and then: each about 1 in 28 blows.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester3'; Character = 'Overpower'; NeedsCommit = '1a0cff16'
    Seconds = 790
    Blows = $true # the runner counts what the server sends and asks for the chance to miss
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; enemy = $enemy; aim = $true; skill = 'Daggers'; talents = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in reach' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Overpower'; seconds = 15; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'many'; cond = 'wait'; wait = 720; seconds = 725 } }
    )
    NotProven = 'The exact chance: 500 blows only show the order of size'
    Problem = { $all = @(Lines 'log' 'SWING_', 'by=Overpower').Count; if ($all -lt 400) { "only $all blows" } }
    Judge = {
        # Every blow is in the record; this is what decides how often one misses.
        $aim = Last (Lines 'aim'); $skill = Last (Lines 'skill'); $talents = Last (Lines 'talents')
        $counts = @(Lines 'log' 'SWING_', 'by=Overpower' | ForEach-Object { if ($_.F.how) { $_.F.how } elseif ($_.F.glancing) { 'GLANCING' } elseif ($_.F.crit) { 'CRITICAL' } elseif (!$_.F.amount) { 'NOTHING' } else { 'HIT' } } |
            Group-Object | Sort-Object Name | ForEach-Object { "$($_.Count) $($_.Name)" }) -join ', '
        Check 'What decides about a miss is known' $(if ($aim -and $skill -and $talents) { $true }) ("level $($aim.F.level) against $($aim.F.target), skill $($skill.F.rank)+$($skill.F.bonus), " +
            "hit rating $($aim.F.rating), talents [$($talents.F.names)], hand $($aim.F.hand): $counts")
        $all = @(Lines 'log' 'SWING_', 'by=Overpower').Count
        # Guards beside the dummies strike too. The length of a packet follows from who strikes whom: one length is the own blows.
        $lengths = if ($Packets -match 'server blows=\d+ lengths=(\S+) (.*)') { $Matches[1]; $told = $Matches[2] }
        $sent = @("$lengths" -split ',' | Where-Object { $_ } | ForEach-Object { [int] ($_ -split 'x')[1] } | Sort-Object { [math]::Abs($_ - $all) })[0]
        Check 'The server says how large the chance is' $(if ($told) { $true }) "$told"
        # Two looks can hide a packet, and the first blow falls before the first look.
        Check 'The client shows every blow that the server sends' $(if ($sent) { [math]::Abs($sent - $all) -le 0.03 * $all }) "$sent sent, $all shown ($lengths)"
        foreach ($how in 'MISS', 'DODGE') {
            $n = @(Lines 'log' 'SWING_MISSED', 'by=Overpower' | Where-Object { $_.F.how -eq $how }).Count
            # With one in 28, none in 400 blows happens by chance once in two million times.
            Check "$($how): now and then" ($n -and $n -le 0.12 * $all) "$n of $all"
        }
    }
}
