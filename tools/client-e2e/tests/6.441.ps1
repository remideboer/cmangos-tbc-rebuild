# 6.441 Makasgar fights as content/scripts/makasgar.lua says. The world needs Scripts.Enable = 1.
$enemy = 'Makasgar'
@{
    Account = 'tester26'; Character = 'Scripted'; NeedsCommit = 'd5f4e218'
    Seconds = 200
    Patience = 30
    Casts = $false
    Helpers = @{ F8 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ said = $true; log = $true; own = $true; combat = $true; deaths = $true; enemyCast = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Makasgar' } }
        @{ Keys = @('W:300'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; by = "by=$enemy"; seconds = 30; setup = 'Makasgar did not attack' } }
        # The player does not strike yet: he would be dead before his second Lightning Bolt.
        @{ Keys = @(); Observe = @{ name = 'bolt'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Lightning Bolt'; by = "by=$enemy"; seconds = 25 } }
        @{ Keys = @('A:70'); Every = 700; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 25; setup = 'could not turn to Makasgar' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 80; setup = 'Makasgar did not die' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The roar that goes with his second yell', 'What he yells when he wins'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $fight = Step 'fight'; $bolt = Step 'bolt'; $kill = Step 'kill'; $end = Step 'end'
        if (!$fight) { return }
        $on = First (Lines 'combat' 'on=1')
        $said = { param($text) @(Lines 'said' 'by=Makasgar;' | Where-Object { $_.F.text -ceq $text }) }
        $words = @(Lines 'said' 'by=Makasgar;' | ForEach-Object { $_.F.text }) -join ' | '
        if (!$bolt) { return }
        Check 'He yells when the fight begins' (@(& $said 'You be sorry you came to my island!').Count -eq 1) $(if ($words) { $words } else { 'nothing; does the world run with Scripts.Enable = 1?' })
        $bar = First @(Lines 'enemycast' 'spell=Lightning Bolt;bar=1')
        # The first one comes 4 to 7 seconds after the beginning, and the script looks again after as long.
        Check 'He casts Lightning Bolt within 7 seconds' $(if ($bar) { $on -and $bar.At - $on.At -le 8 } else { $false }) $(if ($bar -and $on) { '{0:0.0} s after the beginning' -f ($bar.At - $on.At) } else { 'no cast bar' })
        Check 'which strikes me' $bolt.Met $(if ($bolt.Met) { "$((First (Lines 'log' 'SPELL_DAMAGE;spell=Lightning Bolt')).F.amount)" } else { 'no damage' })
        if (!$kill -or !$kill.Met) { return }
        $low = First @(Lines 'enemy' | Where-Object { $null -ne $_.F.health -and [int] $_.F.health -lt 40 -and [int] $_.F.health -gt 0 })
        $yells = @(& $said 'Makasgar not done with you yet!')
        Check 'Below 40 percent he yells once' $(if ($low) { $yells.Count -eq 1 -and $yells[0].At -ge $low.At - 0.3 }) $(if ($low) { '{0} times, below 40 percent at {1:0.0} s' -f $yells.Count, $low.At } else { 'he went from above 40 percent to dead' })
        if ($end) { Check 'His last words come when he dies' (@(& $said 'The spirits... they laughing...').Count -eq 1) $words }
    }
}
