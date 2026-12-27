# 6.301 A companion that heals helps the player who is in danger, with Holy Shock from its bar.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Bleeder'; NeedsCommit = '35d96bd4'
    Seconds = 190
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Medic'; F3 = '/say .companion role 0 healer'; F5 = '/say .companion role 0 dps'; F9 = '/targetenemy' }
    Watch = @{ log = $true; cast = $true; chat = $true; own = $true; combat = $true; life = $true; ally = 'Medic'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'dps'; cond = 'chat'; text = 'role set'; seconds = 10; setup = 'no role for the companion' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        # A dummy does no harm: Life Tap takes the health.
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'tap'; cond = 'missing'; health = 2600; seconds = 25; setup = 'Life Tap took too little health' } }
        @{ Keys = @('2'); Every = 4000; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Shadow Bolt'; by = 'by=Bleeder'; seconds = 20; setup = 'no fight with the dummy' } }
        @{ Keys = @('F3'); Every = 600000; Observe = @{ name = 'role'; cond = 'chat'; text = 'role set'; seconds = 10; setup = 'no second role for the companion' } }
        # In the fight it may just have used Holy Shock on the dummy: that is ready again after 15 seconds.
        @{ Keys = @(); Observe = @{ name = 'healed'; cond = 'log'; kind = 'SPELL_HEAL'; by = 'by=Medic'; to = 'to=Bleeder'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That it helps the player first when it is wounded itself', 'A heal during a fight with an enemy that strikes'
    Judge = {
        $role = Step 'role'; $healed = Step 'healed'
        if (!$role -or !$healed) { return }
        $max = [int] (Lines 'own' | ForEach-Object { [int] $_.F.health } | Measure-Object -Maximum).Maximum
        $had = [int] (Held 'own' $role.From).F.health
        if ($had -gt 0.4 * $max -or (Held 'combat' $role.From).F.on -ne 1) { Check 'The player is in danger in a fight' $null "$had of $max health"; return }
        $heal = First @(Lines 'log' 'SPELL_HEAL', 'by=Medic', 'to=Bleeder' | Where-Object { $_.At -ge $role.From })
        Check 'Medic heals me when I am in danger' ([bool] $heal) $(if ($heal) { '{0:0.0} s after the role, {1} of {2} health' -f ($heal.At - $role.To), $had, $max } else { 'no heal' })
        if (!$heal) { return }
        Check 'with Holy Shock' ($heal.F.spell -eq 'Holy Shock' -and [int] $heal.F.amount -ge 913) "$($heal.F.spell) for $($heal.F.amount)"
        $most = [int] (Lines 'own' | Where-Object { $_.At -gt $heal.At - 0.3 -and $_.At -le $heal.At + 1 } | ForEach-Object { [int] $_.F.health } | Measure-Object -Maximum).Maximum
        Check 'and my health bar goes up' ($most - $had -ge [math]::Min(900, $max - $had)) "$had to $most"
    }
}
