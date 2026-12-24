# 6.17 The Mystic heals an Enforcer that misses 149 health or more.
$enemy = "Mo'grosh Enforcer"; $healer = "Mo'grosh Mystic"
$walk = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy)
$walk[0].Keys = @('F5', 'A:150'); $walk[0].Observe.name = 'enforcer'; $walk[0].Observe.clear = 'F5'
@{
    Account = 'tester4'; Character = 'Ogreheal'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -4746.3; y = -4112.7; radius = 5; fix = 'The start place in content/testers must be the one between Mystic 9218 and Enforcer 160679.' }
    Loading = 6 # both attack at once
    Seconds = 330
    Patience = 5 # the Mystic goes on fighting: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $healer"; F5 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ log = $true; healer = $healer; plates = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $healer; full = 0; seconds = 30; clear = 'F9'; setup = 'no Mystic' } }
        # It must be in the fight itself. The character starts with its face to it.
        @{ Keys = @('W:300', 'F8'); Every = 500; Observe = @{ name = 'mystic'; cond = 'log'; kind = ''; by = "by=$healer"; seconds = 50; setup = 'the Mystic did not attack' } }
    ) + $walk + @(
        @{ Keys = @('F7', 'W:150'); Every = 700; Observe = @{ name = 'strike'; cond = 'low'; at = 60; seconds = 30; setup = 'the Enforcer was not wounded, or died of one blow' } }
        @{ Keys = @('F8'); Every = 500; Observe = @{ name = 'heal'; cond = 'heal'; to = "to=$enemy"; seconds = 20 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'after'; cond = 'wait'; wait = 6; seconds = 9 } }
    )
    NotProven = 'The distance at which the Mystic still heals', 'Which Enforcer is healed: they share a name, only the wounded one is selected'
    Problem = {
        $wound = First (Lines 'met' 'strike')
        $dead = First (Lines 'enemy' 'dead=1')
        $healed = @(Lines 'heal' "to=Mo'grosh Enforcer")
        if ($wound -and $dead -and (!$healed.Count -or $dead.At -lt $healed[0].At) -and $dead.At - $wound.At -lt 12) { 'the Enforcer died before it could be healed' }
    }
    Judge = {
        $wound = First (Lines 'met' 'strike')
        if (!$wound) { return }
        $heals = @(Lines 'heal' "to=Mo'grosh Enforcer" | Where-Object At -ge ($wound.At - 0.5))
        Check 'The Mystic heals the wounded Enforcer' $(if ($heals.Count) { $true } elseif ($timeouts -contains 'heal') { $false }) $(if ($heals.Count) { '{0:0.0} s after the blow' -f ($heals[0].At - $wound.At) } else { 'no heal' })
        if (!$heals.Count) { return }
        # Healing Wave rank 3 (547): 129 to 155.
        Check 'For 129 or more' ($heals[0].F.amount -ge 129) "$($heals[0].F.amount)"
        $before = Last @(Lines 'enemy' | Where-Object At -lt ($heals[0].At - 0.05))
        $after = Last @(Lines 'enemy' | Where-Object At -le ($heals[0].At + 0.8))
        Check 'Its health rises' ($after.F.health - $before.F.health -ge 20) "$($before.F.health)% -> $($after.F.health)%"
        Check 'Once in a fight' $(if ($heals.Count -gt 1) { $false } elseif ($finished.At - $heals[0].At -ge 5) { $true }) "$($heals.Count)"
    }
}
