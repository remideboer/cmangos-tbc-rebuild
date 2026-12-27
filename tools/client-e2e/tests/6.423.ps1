# 6.423 A warlock calls the imp in the middle of a fight, with a companion there. The imp fights along and gets its bar.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '3cd9f971'
    Seconds = 230
    Patience = 30
    Helpers = @{ F2 = '/say .companion summon Outfitter'; F9 = "/target $enemy"; F7 = '/cast Shadow Bolt' }
    Watch = @{ chat = $true; cast = $true; own = $true; log = $true; combat = $true; deaths = $true; pet = $true; petbar = $true; portrait = $true; ally = @('Outfitter'); enemy = $enemy; plates = $true }
    Steps = @(@{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }) +
        @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Ahead -Turn) + @(
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'damaged'; seconds = 30; setup = 'the tiger was not hit' } }
        # A cast of ten seconds, which blows make longer.
        @{ Keys = @('1'); Every = 1500; Observe = @{ name = 'imp'; cond = 'cast'; spell = 'Summon Imp'; seconds = 50; setup = 'the cast did not end' } }
        @{ Keys = @(); Observe = @{ name = 'along'; cond = 'wait'; wait = 10; seconds = 12 } }
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'over'; cond = 'over'; seconds = 60; setup = 'the fight did not end' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That the imp obeys its bar; see 6.204'
    Judge = {
        $imp = Step 'imp'; $along = Step 'along'; $end = Step 'end'
        if (!$imp -or !$imp.Met) { return }
        Check 'The imp comes during the fight' $(if ((Held 'combat' $imp.To).F.on -eq 1) { $true }) "$((Held 'combat' $imp.To).Text)"
        if ($along) { $bolt = First @(Lines 'cast' 'Firebolt'); if (!$bolt) { $bolt = First @(Lines 'log' 'Firebolt') }; Check 'and fights along' ([bool] $bolt) "$($bolt.Text)" }
        if (!$end) { return }
        $window = Held 'portrait' $end.To; $names = "$((Held 'petbar' $end.To).F.names)"
        Check 'After the fight its bar and window are there' ($window.F.shown -eq 1 -and $window.F.bar -eq 1 -and $names -match 'Firebolt') "$($window.Text) $names"
        Check 'No add-on was blocked' (!@(Lines 'blocked').Count) "$((First @(Lines 'blocked')).Text)"
    }
}
