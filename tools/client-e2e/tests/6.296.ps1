# 6.296 A shaman as companion puts Flametongue Weapon on its weapon, on a click, and its blows burn.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester32'; Character = 'Overseer'; NeedsCommit = '4f24308a'
    Seconds = 120
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Flamehand'; F7 = '/click PetActionButton4'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; caster = 'Flamehand'; ally = 'Flamehand'; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        # It enchants its weapon by itself when it comes: that is over by now.
        @{ Keys = @(); Observe = @{ name = 'quiet'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'click'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'burn'; cond = 'ally'; kind = 'spell=Flametongue Attack'; by = 'by=Flamehand'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'more'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'The fire on the weapon; see the pictures', 'The click itself: a macro presses the button'
    Problem = {
        $click = Step 'click'
        if ($click) {
            $names = "$((Held 'petbar' $click.From).F.names)"
            if ($names -notmatch 'Flametongue Weapon') { "Flametongue Weapon is not on the bar of the companion: $names" }
            elseif (($names -split '/')[3] -ne 'Flametongue Weapon') { "Flametongue Weapon is not on button 4, the one that is pressed: $names" }
        }
    }
    Judge = {
        $click = Step 'click'; $burn = Step 'burn'
        if (!$click) { return }
        $done = First @(Lines 'caster' 'success;spell=Flametongue Weapon' | Where-Object { $_.At -ge $click.From })
        Check 'The click makes it cast Flametongue Weapon' ([bool] $done) $(if ($done) { '{0:0.0} s after the click' -f ($done.At - $click.From) } else { 'no cast' })
        $refused = @(Lines 'error' | Where-Object { $_.At -ge $click.From -and $_.At -le $click.To })
        Check 'without an error' (!$refused.Count) (($refused | ForEach-Object Text) -join ', ')
        if (!$burn) { return }
        $blows = @(Lines 'ally' 'SWING_DAMAGE', 'by=Flamehand').Count
        Check 'Its blows burn' $(if ($burn.Met) { $true } elseif ($blows -ge 3) { $false }) "$(@(Lines 'ally' 'spell=Flametongue Attack').Count) at $blows blows"
    }
}
