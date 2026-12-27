# 6.236 Reflective Shield: who strikes a Power Word: Shield gets half of what it took.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Embracer'; NeedsCommit = '6f19d4cb'
    Seconds = 130
    Patience = 5 # the tiger stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; auras = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('5'); Every = 1700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Power Word: Shield'; seconds = 15; setup = 'no shield' } }
        # Shadow Word: Pain brings the tiger.
        @{ Keys = @('W:400', '4'); Every = 900; Observe = @{ name = 'pull'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 30; setup = 'the tiger was not cursed' } }
        @{ Keys = @(); Observe = @{ name = 'back'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Reflective Shield'; by = 'by=Embracer'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The bubble around the priest'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        if (!(Step 'back')) { return }
        # A blow that the shield takes whole can come as damage of 0 or as a miss.
        $taken = @(Lines 'log' "by=$enemy", 'to=Embracer' | Where-Object { $_.F.absorbed -or $_.F.how -eq 'ABSORB' })
        $back = @(Lines 'log' 'SPELL_DAMAGE;spell=Reflective Shield', 'by=Embracer', "to=$enemy")
        $lone = @($taken | Where-Object { $at = $_.At; !@($back | Where-Object { [math]::Abs($_.At - $at) -le 0.6 }).Count })
        $told = "$($taken.Count) blows on the shield, $($back.Count) back"
        Check 'Every blow on the shield hurts the tiger' $(if ($taken.Count) { !$lone.Count }) $told
        $pairs = @(foreach ($blow in $taken) {
            $took = if ($blow.F.absorbed) { [int] $blow.F.absorbed } else { [int] $blow.F.missed }
            $one = First @($back | Where-Object { [math]::Abs($_.At - $blow.At) -le 0.6 })
            if ($took -and $one -and !$one.F.resisted) { [pscustomobject]@{ Took = $took; Gave = [int] $one.F.amount } }
        })
        Check 'for half of what the shield took' $(if ($pairs.Count) { !@($pairs | Where-Object { [math]::Abs($_.Gave - $_.Took / 2) -gt 1.5 }).Count }) (($pairs | ForEach-Object { "$($_.Took): $($_.Gave)" }) -join ', ')
    }
}
