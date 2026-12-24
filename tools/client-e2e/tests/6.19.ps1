# 6.19 Entangling Roots: the bear stays where it is and does not reach the druid; afterwards it comes.
@{
    Account = 'tester4'; Character = 'Rooter'; NeedsCommit = '00b70bb3' # the root starts the fight
    Place = @{ map = 0; x = -9685.5; y = -553.3; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 260
    Patience = 30
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F6 = '/cast [target=player] Healing Touch'; F8 = '/cast Wrath' }
    Watch = @{ log = $true; cast = $true; marks = $true; near = $true; own = $true; enemy = 'Young Forest Bear' }
    Steps = @(
        # Beyond 41 yards nothing is selected; A turns to the left until an enemy of that name is in front.
        @{ Keys = @('F9', 'A:150'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = 'Young Forest Bear'; full = 0; seconds = 50; clear = 'F9'; setup = 'no bear' } }
        # Button 1, Entangling Roots, reaches 30 yards.
        @{ Keys = @('W:400'); Every = 700; Observe = @{ name = 'range'; cond = 'reach'; range = 1; seconds = 30; setup = 'the bear did not come within 30 yards' } }
        @{ Keys = @('1'); Every = 2200; Observe = @{ name = 'root'; cond = 'debuff'; who = 'target'; spell = 'Entangling Roots'; seconds = 20 } }
        # No key: the druid stands still, so that only the bear can change the distance.
        @{ Keys = @(); Observe = @{ name = 'free'; cond = 'clean'; who = 'target'; spell = 'Entangling Roots'; seconds = 16 } }
        @{ Keys = @(); Observe = @{ name = 'comes'; cond = 'log'; kind = 'SWING_'; by = 'by=Young Forest Bear'; seconds = 15 } }
        # Not judged: a dead bear lets the character log out.
        @{ Keys = @('F8', 'F8', 'F8', 'F6'); Every = 2200; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'That damage of the player can end the root: the druid does nothing during it. Its own damage may end it early',
        'The exact place of the bear: only that it does not come within 10 yards', 'The roots around the feet; see the picture of "root"'
    Problem = {
        $other = OtherAttacker 'Young Forest Bear'
        $root = Carried 'marks' 'Entangling Roots'
        if ($other) { $other }
        elseif (!$root) {
            $missed = First (Lines 'log' 'SPELL_MISSED', 'spell=Entangling Roots')
            if ($missed) { "Entangling Roots missed ($($missed.F.how))" }
            elseif (!@(Lines 'cast' 'succeeded;spell=Entangling Roots').Count) { 'Entangling Roots was not cast: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
        } else {
            $at = Last @(Lines 'near' | Where-Object At -le ($root.From + 0.2))
            if ($at -and $at.F.ten -eq 1) { 'the bear was already within 10 yards when it was rooted' }
            elseif ($root.To -and $root.To - $root.From -lt 5) { 'the root broke after {0:0.0} s, too short to tell' -f ($root.To - $root.From) }
        }
    }
    Judge = {
        $root = Carried 'marks' 'Entangling Roots'
        Check 'Entangling Roots shows on the bear' ([bool] $root) $(if ($root) { "at $($root.From) s" } else { 'never' })
        if (!$root) { return }
        $long = if ($root.To) { $root.To - $root.From }
        # 12 seconds, or less when its own damage breaks it.
        Check 'It ends within 12 seconds' $(if ($long) { $long -le 13 } elseif ($timeouts -contains 'free') { $false }) $(if ($long) { '{0:0.0} s' -f $long } else { 'did not end' })
        $end = if ($root.To) { $root.To } else { $root.From + 12 }
        $came = @(Lines 'near' 'ten=1' | Where-Object { $_.At -gt $root.From + 0.2 -and $_.At -lt $end - 0.1 })
        $blows = @(Lines 'log' 'SWING_', 'by=Young Forest Bear')
        $during = @($blows | Where-Object { $_.At -gt $root.From + 0.2 -and $_.At -lt $end - 0.1 })
        Check 'The rooted bear does not reach the druid' $(if ($came.Count -or $during.Count) { $false } elseif (@(Lines 'near').Count) { $true }) "$($came.Count) times within 10 yards, $($during.Count) blows"
        # Without this the check above would also pass for a bear that never wanted to come.
        $next = First @($blows | Where-Object At -ge $end)
        Check 'Afterwards the bear comes and strikes' $(if ($next) { $next.At - $end -le 15 } elseif ($timeouts -contains 'comes') { $false }) $(if ($next) { '{0:0.0} s after the root' -f ($next.At - $end) } else { 'no blow within 15 s' })
    }
}
