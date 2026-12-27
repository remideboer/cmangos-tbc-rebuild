# 6.351 Enslave Demon: a felguard walks along and has its spells on the bar. Row 6.352: sent away, it turns on the warlock.
$enemy = 'Lesser Felguard'
@{
    Account = 'tester16'; Character = 'Enslaver'; NeedsCommit = 'b16d9b36'
    Seconds = 180
    Patience = 5 # the felguard is in a fight at the end: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F5 = '/script PetDismiss()' }
    Watch = @{ log = $true; cast = $true; own = $true; pet = $true; petbar = $true; position = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Turn) + @(
        # The spell takes 3 seconds, and it can be resisted.
        @{ Keys = @('1'); Every = 4500; Observe = @{ name = 'enslave'; cond = 'petspell'; spell = 'Knockdown'; seconds = 40 } }
        # To the right of the felguard the ground is free. Behind the start there is a wall, and on the left stands a succubus.
        @{ Keys = @('D:350'); Every = 60000; Observe = @{ name = 'around'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('W:3000'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'dismiss'; cond = 'pet'; on = $false; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'revenge'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Enslaver'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The green ring, and a fight of the felguard with another one'
    Problem = {
        if ((Step 'enslave') -and !(Step 'enslave').Met -and !@(Lines 'cast' 'succeeded;spell=Enslave Demon').Count) { 'Enslave Demon never went off' }
        else { OtherAttacker $definition.Watch.enemy }
    }
    Judge = {
        $enemy = $definition.Watch.enemy
        $enslave = Step 'enslave'; $walk = Step 'walk'; $dismiss = Step 'dismiss'; $revenge = Step 'revenge'
        if (!$enslave) { return }
        $resisted = @(Lines 'log' 'SPELL_MISSED;spell=Enslave Demon').Count
        $casts = @(Lines 'cast' 'succeeded;spell=Enslave Demon').Count
        Check 'The felguard obeys' $(if ($enslave.Met) { $true } elseif ($casts -gt $resisted) { $false }) "$casts casts, $resisted resisted"
        if (!$enslave.Met) { return }
        $bar = "$((Held 'petbar' $enslave.To).F.names)"
        Check 'with Fire Shield and Knockdown on the bar' ($bar -match 'Fire Shield' -and $bar -match 'Knockdown') $bar
        if ($walk) {
            $was = Held 'position' $walk.From; $is = Held 'position' $walk.To
            # Ashenvale is 5767 yards wide and 3843 high.
            $far = [math]::Sqrt([math]::Pow(($is.F.x - $was.F.x) / 1000000 * 5767, 2) + [math]::Pow(($is.F.y - $was.F.y) / 1000000 * 3843, 2))
            $near = (Held 'petnear' $walk.To).F.ten
            Check 'It walks along' $(if ($far -ge 12) { $near -eq '1' }) ('{0:0} yards walked, near: {1}' -f $far, $near)
            $until = if ($dismiss) { $dismiss.From } else { $walk.To }
            $blows = @(Lines 'log' 'SWING_', "by=$enemy", 'to=Enslaver' | Where-Object { $_.At -gt $enslave.To + 1.5 -and $_.At -lt $until }).Count
            Check 'and does not strike the warlock' (!$blows) "$blows blows"
        }
        if ($dismiss) { Check '6.352 Sent away, it leaves the bar' ($dismiss.Met -and !"$((Held 'petbar' ($dismiss.To + 0.3)).F.names)") $(if ($dismiss.Met) { '{0:0.0} s' -f ($dismiss.To - $dismiss.From) } else { 'it stays' }) }
        if ($dismiss -and $dismiss.Met -and $revenge) {
            # A felguard that another creature kills cannot turn on anyone.
            $killed = !$revenge.Met -and @(Lines 'enemy' 'dead=1' | Where-Object { $_.At -gt $dismiss.To -and $_.At -le $revenge.To }).Count
            Check '6.352 and turns on the warlock' $(if (!$killed) { $revenge.Met }) $(if ($revenge.Met) { '{0:0.0} s later' -f ($revenge.To - $dismiss.To) } elseif ($killed) { 'killed by another one' } else { 'never' })
        }
    }
}
