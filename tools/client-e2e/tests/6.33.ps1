# 6.33 A heal raises threat for half of the health that was really gained, and at full health for nothing.
# A level 19 enemy hurts the level 70 priest a little; the shield keeps the health still while it is measured.
$enemy = 'Venture Co. Logger'
$told = @{ cond = 'chat'; text = '. You '; seconds = 12; setup = 'no answer to .threat' }
$heal = @{ cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Flash Heal'; by = 'to=Mender'; seconds = 12; setup = 'Flash Heal was not finished' }
@{
    Account = 'tester6'; Character = 'Mender'; NeedsCommit = '39505fb0'
    Place = @{ map = 1; x = 1270.4; y = -190.3; radius = 5; fix = 'The start place in content/testers must be the one 10 yards from Logger 29476.' }
    Seconds = 300
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/say .threat'; F5 = '/cast [target=player] Power Word: Shield'
        F4 = '/cast [target=player] Flash Heal'; F3 = '/cast Smite' }
    Watch = @{ own = $true; auras = $true; log = $true; cast = $true; chat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Logger' } }
        # It sees a level 70 only from 5 yards.
        @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Logger did not attack' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'hurt'; cond = 'missing'; health = 200; seconds = 90; setup = 'the priest was hardly hurt' } }
        @{ Keys = @('F5', 'F8'); Every = 700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Power Word: Shield'; seconds = 8; setup = 'no shield' } }
        @{ Keys = @('F6', 'F8'); Every = 1500; Observe = $told + @{ name = 'before' } }
        @{ Keys = @('F4'); Every = 2500; Observe = $heal + @{ name = 'heal' } }
        @{ Keys = @('F6', 'F8'); Every = 1500; Observe = $told + @{ name = 'after' } }
        @{ Keys = @('F4'); Every = 2500; Observe = $heal + @{ name = 'heal again' } }
        @{ Keys = @('F6', 'F8'); Every = 1500; Observe = $told + @{ name = 'after full' } }
        # Not judged: a dead enemy lets the character log out.
        @{ Keys = @('F3', 'F7'); Every = 2600; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 60 } }
    )
    NotProven = 'Healing somebody else (6.34)', 'Heals over time (6.35)', 'More than one enemy: they share the threat'
    Problem = {
        $other = OtherAttacker 'Venture Co. Logger'
        $heals = @(Lines 'log' 'SPELL_HEAL;spell=Flash Heal', 'to=Mender')
        $readings = @(Threats)
        $own = @(Lines 'own')
        if ($other) { $other }
        elseif ($heals.Count -lt 2) { 'Flash Heal was not finished twice' }
        else {
            $one = Last @($readings | Where-Object At -lt $heals[0].At)
            $two = Last @($readings | Where-Object { $_.At -gt $heals[0].At -and $_.At -lt $heals[1].At })
            $three = First @($readings | Where-Object At -gt $heals[1].At)
            $low = Last @($own | Where-Object At -lt ($heals[0].At - 0.05))
            $high = Last @($own | Where-Object At -le ($heals[0].At + 0.6))
            if (!$one -or !$two -or !$three) { 'no reading of the threat before, between or after the heals' }
            elseif ($high.F.health - $low.F.health -lt 100) { "too little health missing before the heal: $($high.F.health - $low.F.health)" }
            elseif (@($own | Where-Object { $_.At -gt $one.At -and $_.At -lt $three.At -and $_.F.health -lt $(if ($_.At -lt $high.At) { $low.F.health } else { $high.F.health }) }).Count) { 'the priest was hit during the measurement' }
        }
    }
    Judge = {
        $heals = @(Lines 'log' 'SPELL_HEAL;spell=Flash Heal', 'to=Mender')
        if ($heals.Count -lt 2) { return }
        $readings = @(Threats); $own = @(Lines 'own')
        $one = Last @($readings | Where-Object At -lt $heals[0].At)
        $two = Last @($readings | Where-Object { $_.At -gt $heals[0].At -and $_.At -lt $heals[1].At })
        $three = First @($readings | Where-Object At -gt $heals[1].At)
        $low = Last @($own | Where-Object At -lt ($heals[0].At - 0.05))
        $high = Last @($own | Where-Object At -le ($heals[0].At + 0.6))
        $gained = $high.F.health - $low.F.health
        $raised = if ($one -and $two) { $two.Value - $one.Value - (Dealt $one.At $two.At) }
        # Half a point can be lost in rounding on each side.
        Check 'Threat for half of the health gained' $(if ($null -ne $raised) { [math]::Abs($raised - $gained / 2) -le 1.5 }) "$raised threat for $gained health, a heal of $($heals[0].F.amount)"
        $extra = if ($two -and $three) { $three.Value - $two.Value - (Dealt $two.At $three.At) }
        Check 'No threat for a heal at full health' $(if ($null -ne $extra) { [math]::Abs($extra) -le 1.5 }) "$extra threat"
    }
}
