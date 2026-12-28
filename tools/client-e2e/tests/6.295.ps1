# 6.295 A hunter as companion lays a trap from its bar, which goes off at the enemies beside it.
# The click comes before the attack: in a fight the companion lays the trap by itself.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester32'; Character = 'Overseer'; NeedsCommit = '4f24308a'
    Seconds = 100
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Trapster'; F7 = '/click PetActionButton5'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; ally = 'Trapster'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @(); Observe = @{ name = 'quiet'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'trap'; cond = 'ally'; kind = 'spell=Explosive Trap Effect'; by = 'by=Trapster'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'burst'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The trap on the ground and the look of the burst; see the pictures', 'The click itself: a macro presses the button'
    Problem = {
        $click = Step 'trap'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Explosive Trap') { "Explosive Trap is not on the bar of the companion: $names" }
            elseif (($names -split '/')[4] -ne 'Explosive Trap') { "Explosive Trap is not on button 5, the one that is pressed: $names" }
        }
    }
    Judge = {
        $quiet = Step 'quiet'; $trap = Step 'trap'
        if (!$trap) { return }
        $hits = @(Lines 'ally' 'spell=Explosive Trap Effect', 'by=Trapster')
        if (@($hits | Where-Object At -lt $trap.From).Count) { Check 'The trap goes off' $null 'there was one before the click'; return }
        Check 'The trap goes off' $trap.Met $(if ($trap.Met) { '{0:0.0} s after the click' -f ($trap.To - $trap.From) } else { 'no burst in 15 s' })
        if (!$trap.Met) { return }
        $damage = @($hits | Where-Object { $_.Text -match '^SPELL_DAMAGE' -and $_.F.amount -gt 0 })
        $missed = @($hits | Where-Object { $_.Text -match '^SPELL_MISSED' })
        Check 'with damage' $(if ($damage.Count) { $true } elseif (!$missed.Count) { $false }) (($damage | ForEach-Object { $_.F.amount }) -join ', ')
    }
}
