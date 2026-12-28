# 6.279 Two orders on the bar of a companion: Vampiric Embrace lands on the enemy, and after that Power Word: Shield on me.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester32'; Character = 'Overseer'; NeedsCommit = '4f24308a'
    Seconds = 110
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Votary'; F7 = '/click PetActionButton4'; F8 = '/click PetActionButton5'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; auras = $true; ally = 'Votary'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 4000; Observe = @{ name = 'embrace'; cond = 'debuff'; who = 'target'; spell = 'Vampiric Embrace'; seconds = 14 } }
        # The companion waits for its global cooldown.
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Power Word: Shield'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'keep'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The click itself: a macro presses the button', 'The look of the shield; see the pictures'
    Problem = {
        $click = Step 'embrace'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Vampiric Embrace') { "Vampiric Embrace is not on the bar of the companion: $names" }
        }
    }
    Judge = {
        $embrace = Step 'embrace'; $shield = Step 'shield'; $keep = Step 'keep'
        if (!$embrace) { return }
        Check 'The dummy gets Vampiric Embrace' $embrace.Met $(if ($embrace.Met) { '{0:0.0} s after the click' -f ($embrace.To - $embrace.From) } else { 'not in 14 s' })
        if (!$shield) { return }
        $before = "$((Held 'buffs' $shield.From).F.names)"
        if ($before -match 'Power Word: Shield') { Check 'I get the shield' $null 'it was there before the click'; return }
        Check 'I get the shield' $shield.Met $(if ($shield.Met) { '{0:0.0} s after the click' -f ($shield.To - $shield.From) } else { 'not in 14 s' })
        if ($shield.Met -and $keep) { Check 'and it stays' ("$((Held 'buffs' $keep.To).F.names)" -match 'Power Word: Shield') "$((Held 'buffs' $keep.To).F.names)" }
    }
}
