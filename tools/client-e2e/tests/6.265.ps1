# 6.265 Touch of Weakness answers one blow and is gone; Shadowguard answers three, at most one in 3 seconds.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Embracer'; NeedsCommit = '6f19d4cb'
    Seconds = 130
    Patience = 5 # the tiger can still live: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; auras = $true; marks = $true; charges = @('Shadowguard'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('9'); Every = 1700; Observe = @{ name = 'touch'; cond = 'buff'; who = 'player'; spell = 'Touch of Weakness'; seconds = 30; setup = 'no Touch of Weakness' } }
        @{ Keys = @('0'); Every = 1700; Observe = @{ name = 'guard'; cond = 'buff'; who = 'player'; spell = 'Shadowguard'; seconds = 12; setup = 'no Shadowguard' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 20; clear = 'F9'; setup = 'no tiger' } }
        # Mind Blast brings the tiger.
        @{ Keys = @('W:300', '7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'started'; spell = 'Mind Blast'; seconds = 30; setup = 'no Mind Blast' } }
        @{ Keys = @(); Observe = @{ name = 'struck'; cond = 'log'; kind = 'SWING_DAMAGE'; by = "by=$enemy"; seconds = 25; setup = 'the tiger did not strike' } }
        @{ Keys = @(); Observe = @{ name = 'used'; cond = 'faded'; who = 'player'; spell = 'Shadowguard'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The balls around the priest'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $struck = Step 'struck'
        if (!$struck -or !$struck.Met) { return }
        $blow = First @(Lines 'log' 'SWING_DAMAGE', "by=$enemy", 'to=Embracer')
        $answer = First @(Lines 'log' 'spell=Touch of Weakness', 'by=Embracer', "to=$enemy" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        Check 'The first blow brings Touch of Weakness on the tiger' ($answer -and [math]::Abs($answer.At - $blow.At) -le 0.6) $(if ($answer) { $answer.Text } else { 'nothing' })
        if ($answer -and $answer.Text -like 'SPELL_DAMAGE*') {
            Check 'with its curse' ([bool] (Carried 'marks' 'Touch of Weakness')) (@(Lines 'marks' | ForEach-Object { $_.F.names } | Select-Object -Unique) -join ' | ')
        }
        $left = Held 'buffs' ($blow.At + 1)
        Check 'and it is gone from the priest' (("$($left.F.names)" -split '/') -notcontains 'Touch of Weakness') "$($left.F.names)"
        $used = Step 'used'
        if ($used) {
            $guards = @(Lines 'log' 'spell=Shadowguard', 'by=Embracer', "to=$enemy" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
            $gaps = @(for ($i = 1; $i -lt $guards.Count; $i++) { [math]::Round($guards[$i].At - $guards[$i - 1].At, 1) })
            $dead = @(Lines 'enemy' 'dead=1').Count
            Check 'Shadowguard answers three blows' $(if ($guards.Count -eq 3 -and $used.Met) { $true } elseif ($guards.Count -gt 3 -or !$dead) { $false }) "$($guards.Count) answers, charges $(@(Lines 'charges1' | ForEach-Object { $_.F.now }) -join ', ')"
            if ($gaps.Count) { Check 'at most one in 3 seconds' (!@($gaps | Where-Object { $_ -lt 2.7 }).Count) "$($gaps -join ', ') s apart" }
        }
    }
}
