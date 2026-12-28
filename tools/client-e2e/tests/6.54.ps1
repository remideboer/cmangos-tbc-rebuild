# 6.54 A Scarshield Sentry has a rule of its own, and still uses what its kind does: Shoot, Slowing Poison or Multi-Shot.
# Four of them see the character as soon as it is there.
$enemy = 'Scarshield Sentry'
@{
    Account = 'tester5'; Character = 'Gatekeeper'; NeedsCommit = '4f24308a'
    Seconds = 90
    Patience = 5 # they stay in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; own = $true; auras = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'attacked'; cond = 'log'; by = "by=$enemy"; to = 'to=Gatekeeper'; seconds = 40; setup = 'no Sentry attacked' } }
        @{ Keys = @('F9'); Every = 5000; Observe = @{ name = 'fight'; cond = 'wait'; wait = 25; seconds = 27 } }
    )
    NotProven = 'The arrows; see the pictures'
    Judge = {
        $enemy = 'Scarshield Sentry'
        $fight = Step 'fight'
        if (!$fight) { return }
        $used = @(Lines 'log' "by=$enemy", 'to=Gatekeeper')
        $kinds = @($used | Where-Object { $_.Text -match 'spell=(Shoot|Slowing Poison|Multi-Shot);' } | Group-Object { $_.F.spell })
        Check 'It uses Shoot, Slowing Poison or Multi-Shot' $(if ($kinds.Count) { $true } elseif ($fight.Met) { $false }) $(if ($kinds.Count) { ($kinds | ForEach-Object { "$($_.Count)x $($_.Name)" }) -join ', ' } else { "$($used.Count) plain blows" })
    }
}
