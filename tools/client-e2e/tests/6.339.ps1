# 6.339 The axe that is thrown hurts and starts the fight. Row 6.338: the Shrink Ray makes the tiger small, or now and then something else.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester16'; Character = 'Tinkerer'; NeedsCommit = '6f19d4cb'
    Seconds = 190
    Patience = 5 # the tiger stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F5 = '/use The Decapitator'; F6 = '/use Gnomish Shrink Ray' }
    Watch = @{ log = $true; cast = $true; own = $true; auras = $true; marks = $true; combat = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Ahead -Turn) + @(
        @{ Keys = @('W:200', 'F5'); Every = 900; Observe = @{ name = 'axe'; cond = 'log'; kind = 'SPELL_DAMAGE'; by = 'by=Tinkerer'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'answer'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 15 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'ray'; cond = 'cast'; spell = 'Shrink Ray'; seconds = 12; setup = 'the ray did not go off' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The size of the tiger, and how often the ray does something else'
    Problem = {
        $refused = @(Lines 'error' | Where-Object { $_.Text -match 'in front of you|Out of range|too far away' }).Count
        if ((Step 'axe') -and $refused -and !@(Lines 'cast' 'succeeded;spell=The Decapitator').Count) { 'the axe never left the hand: the tiger was not in front or in reach' }
    }
    Judge = {
        $enemy = $definition.Watch.enemy
        $axe = Step 'axe'
        if (!$axe) { return }
        $hit = First @(Lines 'log' 'SPELL_DAMAGE', 'by=Tinkerer', "to=$enemy")
        Check 'The axe costs the tiger 513 to 567 health, less its armour' $(if (!$hit) { $false } elseif ($hit.F.crit -eq '0' -and !$hit.F.resisted) { [int] $hit.F.amount -ge 300 -and [int] $hit.F.amount -le 570 }) $(if ($hit) { $hit.Text } else { 'nothing' })
        $answer = Step 'answer'
        if ($hit -and $answer) { Check 'and the tiger attacks' $answer.Met $(if ($answer.Met) { '{0:0.0} s later' -f ($answer.To - $axe.To) } else { 'never' }) }
        $ray = Step 'ray'; $end = Step 'end'
        if ($ray -and $ray.Met -and $end) {
            $marks = "$((Held 'marks' $end.To).F.names)"
            $mine = "$((Held 'debuffs' $end.To).F.names) $((Held 'buffs' $end.To).F.names)"
            Check '6.338 The ray changes the size of the tiger, or of the gnome' ("$marks $mine" -match 'Shrink|Growth|Enlarge') "tiger: $marks; gnome: $mine"
        }
    }
}
