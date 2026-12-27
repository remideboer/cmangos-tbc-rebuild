# 6.423 A warlock calls the imp in the middle of a fight, with a companion there. The imp fights along and gets its bar.
# The enemy stands still, 24 yards straight ahead of the warlock, and nothing else is near.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester24'; Character = 'Midcaller'; NeedsCommit = '3cd9f971'
    Seconds = 230
    Patience = 30
    Helpers = @{ F2 = '/say .companion summon Onlooker'; F9 = "/target $enemy"; F6 = '/startattack'; F7 = '/cast Shadow Bolt' }
    Watch = @{ chat = $true; cast = $true; own = $true; log = $true; combat = $true; deaths = $true; pet = $true; petbar = $true; portrait = $true; ally = @('Onlooker'); enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 40; clear = 'F9'; setup = "no $enemy" } }
        # The first rank of Shadow Bolt, so that the fight lasts. A pet helps against the enemy that its master attacks; a spell alone is no attack.
        @{ Keys = @('2', 'F6'); Every = 1000; Observe = @{ name = 'pull'; cond = 'damaged'; seconds = 30; setup = 'the lion was not hit' } }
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
        $over = Step 'over'
        # It joins when the warlock attacks or is struck, so all of the fight counts.
        if ($along -and $over) {
            $bolts = @(Lines 'petcast' 'Firebolt' | Where-Object { $_.At -gt $imp.To -and $_.At -le $over.To }).Count
            Check 'and fights along' ($bolts -gt 0) "$bolts times Firebolt"
        }
        if (!$end) { return }
        $window = Held 'portrait' $end.To; $names = "$((Held 'petbar' $end.To).F.names)"
        Check 'After the fight its bar and window are there' ($window.F.shown -eq 1 -and $window.F.bar -eq 1 -and $names -match 'Firebolt') "$($window.Text) $names"
        Check 'No add-on was blocked' (!@(Lines 'blocked').Count) "$((First @(Lines 'blocked')).Text)"
    }
}
