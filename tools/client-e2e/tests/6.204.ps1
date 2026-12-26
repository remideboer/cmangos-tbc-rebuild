# 6.204 The imp comes, follows, and throws Firebolt from a distance; the tiger fights the imp.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 130
    Patience = 5 # the tiger can fight on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F7 = '/petattack'; F8 = "/petfollow`n/petpassive" }
    Watch = @{ log = $true; cast = $true; ally = 'pet'; pet = $true; petbar = $true; victim = $true; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'summon'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'petnear'; on = $true; seconds = 8 } }
        # Away from the tiger, further than the distance that counts as near.
        @{ Keys = @('S:3500'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 15; setup = 'no tiger near' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'bolt'; cond = 'ally'; kind = 'SPELL_DAMAGE;spell=Firebolt'; to = "to=$enemy"; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 4; seconds = 6 } }
        # The tiger has to live for the next tests.
        @{ Keys = @('F8'); Every = 900; Observe = @{ name = 'back'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The look of the imp', 'Buttons of the pet bar that are clicked with the mouse'
    Problem = { if ($timeouts -contains 'summon' -and @(Lines 'error' 'mana').Count) { 'not enough mana for the imp' } }
    Judge = {
        $summon = Step 'summon'
        Check 'The imp comes with Firebolt on its bar' $(if ($summon) { $summon.Met }) (Last (Lines 'petbar')).F.names
        if (!$summon.Met) { return }
        Check 'It has the level of the warlock' ((Held 'petbar' ($summon.To + 1)).F.level -eq 36) "level $((Held 'petbar' ($summon.To + 1)).F.level)"
        $walk = Step 'walk'
        if ($walk) {
            # Stranglethorn Vale in WorldMapArea.dbc.
            $a = Held 'position' $walk.From; $b = Held 'position' $walk.To
            $yards = if ($a -and $b) { [math]::Sqrt([math]::Pow(($a.F.x - $b.F.x) * 6381.25 / 1e6, 2) + [math]::Pow(($a.F.y - $b.F.y) * 4254.17 / 1e6, 2)) } else { 0 }
            Check 'It follows' $(if ($yards -ge 11) { (Held 'petnear' $walk.To).F.ten -eq 1 }) ('{0:0} yards further, near: {1}' -f $yards, (Held 'petnear' $walk.To).F.ten)
        }
        $bolt = Step 'bolt'; $fight = Step 'fight'
        Check 'It throws Firebolt at the tiger' $(if ($bolt) { $bolt.Met }) "$(@(Lines 'ally' 'spell=Firebolt').Count) times"
        Check 'with a cast' $(if ($bolt.Met) { [bool] @(Lines 'petcast' 'spell=Firebolt').Count }) "$(@(Lines 'petcast' 'spell=Firebolt').Count) seen"
        if ($fight) {
            $name = (Last @(Lines 'pet' | Where-Object { $_.F.name -ne 'none' })).F.name
            $whom = (Held 'victim' $fight.To).F.name
            $own = @(Lines 'log' 'SWING_', 'by=Young Stranglethorn Tiger', 'to=Demonist' | Where-Object { $_.At -le $fight.To }).Count
            Check 'The tiger fights the imp, not the warlock' $(if ($whom -eq 'none') { $null } else { $whom -eq $name -and !$own }) "$whom, $own blows on the warlock"
        }
    }
}
