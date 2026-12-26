# 6.340 The Earth Sapta at the Shaman Shrine gives Sapta Sight.
@{
    Account = 'tester16'; Character = 'Caller'; NeedsCommit = 'd75b25e4'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F6 = '/use Earth Sapta' }
    Watch = @{ log = $true; auras = $true; cast = $true; bag = @(6635) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'sight'; cond = 'buff'; who = 'player'; spell = 'Sapta Sight'; seconds = 16 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The movement of the shrine'
    Problem = { $bag = First (Lines 'bag'); if ($bag -and !$bag.F.i6635) { 'no Earth Sapta left' } }
    Judge = {
        $sight = Step 'sight'
        if ($sight) { Check 'The shaman gets Sapta Sight' $sight.Met $(if ($sight.Met) { "$((Held 'buffs' $sight.To).F.names)" } else { "$((Last (Lines 'error')).Text)" }) }
    }
}
