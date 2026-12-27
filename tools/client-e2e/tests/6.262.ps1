# 6.262 Traps go off: Freezing Trap holds the tiger in ice, Immolation Trap burns it.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = '6f19d4cb'
    Seconds = 230
    Patience = 5 # the tiger is in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; periodic = $true; marks = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 35; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('W:500'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = $enemy; seconds = 45; setup = 'the tiger did not attack' } }
        # At the feet of the hunter, where the tiger stands.
        @{ Keys = @('8'); Every = 2500; Observe = @{ name = 'lay'; cond = 'cast'; spell = 'Freezing Trap'; seconds = 12; setup = 'Freezing Trap was not laid' } }
        @{ Keys = @(); Observe = @{ name = 'ice'; cond = 'debuff'; who = 'target'; spell = 'Freezing Trap Effect'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'still'; cond = 'wait'; wait = 5; seconds = 7 } }
        # All traps wait 30 seconds together.
        @{ Keys = @('0'); Every = 3000; Observe = @{ name = 'second'; cond = 'cast'; spell = 'Immolation Trap'; seconds = 45; setup = 'Immolation Trap was not laid' } }
        @{ Keys = @(); Observe = @{ name = 'burn'; cond = 'log'; kind = 'SPELL_PERIODIC_DAMAGE'; spell = 'spell=Immolation Trap'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The block of ice; see the pictures', 'That an old trap goes when a new one comes', 'Frost Trap and Explosive Trap'
    Problem = {
        if (@(Lines 'log' 'SPELL_MISSED;spell=Freezing Trap').Count) { return 'the tiger resisted the ice' }
        if (@(Lines 'log' 'SPELL_MISSED;spell=Immolation Trap').Count) { return 'the tiger resisted the fire' }
        OtherAttacker $definition.Watch.enemy
    }
    Judge = {
        $enemy = $definition.Watch.enemy
        $ice = Step 'ice'; $still = Step 'still'; $burn = Step 'burn'; $end = Step 'end'
        if (!$ice) { return }
        Check 'The tiger is held in ice' $ice.Met "$((Held 'marks' $ice.To).F.names)"
        if ($still) {
            $blows = @(Lines 'log' "by=$enemy" | Where-Object { $_.At -gt $ice.To + 0.5 -and $_.At -le $still.To }).Count
            Check 'and does not strike' (!$blows) "$blows blows in 5 seconds"
        }
        if (!$burn) { return }
        Check 'Immolation Trap burns the tiger' $burn.Met $(if ($burn.Met) { 'burning' } else { 'no fire' })
        if ($burn.Met -and $end) { $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE;spell=Immolation Trap').Count; Check 'more than once' ($ticks -ge 2) "$ticks times" }
    }
}
