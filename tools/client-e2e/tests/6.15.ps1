# 6.15 A caster stays where it is and shoots until its mana is gone; then it walks up and strikes.
# With a priest: a warrior cannot begin the fight from a distance, and at level 20 the wizard sees it only from nearby.
# 6.242: the wizard is of level 9 or 10, so its Frostbolts are weaker than those of a level 20.
$enemy = 'Defias Rogue Wizard'
@{
    Account = 'tester4'; Character = 'Keepaway'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -8986.3; y = -992.9; radius = 5; fix = 'The start place in content/testers must be the one 28 yards from wizard 81159.' }
    Seconds = 330
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/cast [target=player] Lesser Heal'; F5 = '/cast Smite' }
    Watch = @{ log = $true; cast = $true; near = $true; mana = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9', 'W:200'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; range = 1; seconds = 40; clear = 'F9'; setup = 'no wizard within 30 yards' } }
        # From the edge of its range the wizard gives up after fifteen seconds: more than 30 yards from where it was hit.
        @{ Keys = @('W:700'); Every = 60000; Observe = @{ name = 'closer'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F5'); Every = 2700; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; by = 'by=Keepaway'; spell = 'spell=Smite'; seconds = 20; setup = 'Smite did not reach the wizard' } }
        # The priest stays where it is and only heals itself.
        @{ Keys = @('F8', 'F6'); Every = 6000; Observe = @{ name = 'drained'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 200 } }
        @{ Keys = @('F5', 'F7'); Every = 2700; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'The exact place of the wizard: only whether it is within 10 yards', 'Casters with another distance'
    Problem = { OtherAttacker 'Defias Rogue Wizard' }
    Judge = {
        $pull = First (Lines 'met' 'pull')
        if (!$pull) { return }
        $blow = First (Lines 'log' 'SWING_', 'by=Defias Rogue Wizard')
        $end = if ($blow) { $blow.At } else { $finished.At }
        $bolts = @(Lines 'log' 'spell=Frostbolt', 'by=Defias Rogue Wizard' | Where-Object { $_.At -lt $end -and $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        Check 'It shoots Frostbolts first' $(if ($bolts.Count -ge 3) { $true } elseif ($blow -or $timeouts -contains 'drained') { $false }) "$($bolts.Count) Frostbolts"
        # 6.367 The client tells a resisted spell only when its missile lands, so such a line also shows that the missile flew.
        $miss = First @($bolts | Where-Object { $_.Text -match '^SPELL_MISSED' })
        if ($miss) { Check '6.367 A resisted Frostbolt flies and is in the log' $true $miss.Text }
        # 6.242 A critical one says nothing about the spell. When the wizard shot does not matter: also after its first blow.
        $plain = @(Lines 'log' 'spell=Frostbolt', 'by=Defias Rogue Wizard' | Where-Object { $_.Text -match '^SPELL_DAMAGE' -and !$_.F.crit } | ForEach-Object { $_.F.amount + $_.F.resisted + $_.F.absorbed })
        Check '6.242 A Frostbolt does 17 to 26' $(if ($plain.Count -ge 3) { !@($plain | Where-Object { $_ -lt 17 -or $_ -gt 26 }).Count }) ($plain -join ', ')
        $manaAt = { param($at) (Last @(Lines 'mana' | Where-Object At -le $at)).F.percent }
        $close = Last @(Lines 'near' | Where-Object At -le $pull.At)
        $comes = First @(Lines 'near' 'ten=1' | Where-Object { $_.At -gt $pull.At -and $_.At -le $end })
        $left = if ($comes) { & $manaAt $comes.At }
        # A Frostbolt costs about a tenth of its mana.
        Check 'It keeps its distance while it has mana' $(if (!$close -or $close.F.ten -eq 1) { $null } elseif ($comes) { if ($null -ne $left) { $left -le 20 } } elseif ($timeouts -contains 'drained') { $true }) $(
            if (!$close -or $close.F.ten -eq 1) { 'it already stood within 10 yards' } elseif ($comes) { "within 10 yards at $left% mana" } else { 'never within 10 yards' })
        $rest = & $manaAt $end
        Check 'Then it walks up and strikes' $(if ($blow) { if ($null -ne $rest) { $rest -le 20 } } elseif ($timeouts -contains 'drained' -and $null -ne $rest -and $rest -le 5) { $false }) $(if ($blow) { "first blow at $rest% mana" } else { "no blow, $rest% mana left" })
        $lowest = (@(Lines 'mana' | ForEach-Object { $_.F.percent }) | Measure-Object -Minimum).Minimum
        Check 'Its Frostbolts cost mana' $(if ($bolts.Count -ge 3 -and $null -ne $lowest) { $lowest -lt 90 }) "lowest $lowest%"
    }
}
