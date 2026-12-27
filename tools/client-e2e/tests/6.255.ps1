# 6.255 Reincarnation: a shaman gets up with a fifth of its health, for an Ankh.
@{
    Account = 'tester19'; Character = 'Ankhbearer'; NeedsCommit = '8900e962'
    Seconds = 140
    Patience = 5 # the elemental stays near: no logout, the client is closed
    Casts = $false
    Helpers = @{ F8 = '/click StaticPopup1Button2' }
    Watch = @{ life = $true; log = $true; position = $true; bag = @(17030); sheet = $true }
    Steps = @(
        # A Magma Elemental of level 46 is 8 yards away and strikes at once.
        @{ Keys = @(); Observe = @{ name = 'dead'; cond = 'dead'; seconds = 60; setup = 'the shaman did not die' } }
        @{ Keys = @(); Observe = @{ name = 'window'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'up'; cond = 'alive'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The hour that it takes before Reincarnation is ready again'
    Problem = {
        $window = Step 'window'
        if ($window -and (Held 'bag' $window.From).F.i17030 -eq 0) { 'the Ankh was used in an earlier run' }
    }
    Judge = {
        $window = Step 'window'; $up = Step 'up'
        if (!$window -or !$window.Met) { return }
        $two = "$((Held 'popup' $window.To).F.two)"
        Check 'The window offers Reincarnation' ($two -match 'Reincarnat') $two
        if (!$up) { return }
        Check 'The player gets up' $(if ($two -match 'Reincarnat') { $up.Met }) $(if ($up.Met) { '{0:0.0} s' -f ($up.To - $up.From) })
        $life = First @(Lines 'life' 'state=alive' | Where-Object { $_.At -ge $up.From })
        if (!$life) { return }
        $most = (Held 'sheet' $life.At).F.health
        # The elemental can already have struck.
        Check 'with a fifth of its health' $(if ($most) { $life.F.health -gt 0 -and $life.F.health -le 0.22 * $most }) "$($life.F.health) of $most"
        $end = (Held 'bag' ($life.At + 1)).F.i17030
        Check 'and the Ankh is gone' ($end -eq 0) "$end left"
        $from = Held 'position' $window.From; $to = Held 'position' ($life.At + 0.3)
        Check 'on the same place' $(if ($from -and $to) { [math]::Abs($from.F.x - $to.F.x) + [math]::Abs($from.F.y - $to.F.y) -le 2000 }) "$($from.Text) to $($to.Text)"
    }
}
