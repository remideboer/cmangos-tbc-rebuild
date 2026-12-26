# 6.152 Mangle gives the attack for the bear and for the cat. The macro learns every talent of Feral Combat that is allowed.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '35d96bd4'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F3 = '/script for i=1,GetNumTalents(2) do LearnTalent(2,i) end' }
    Watch = @{ talents = $true; known = @('Mangle (Bear)', 'Mangle (Cat)') }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F3'); Every = 1500; Observe = @{ name = 'learn'; cond = 'known'; spell = 'Mangle (Bear)'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'What the two attacks do'
    Problem = {
        $is = Last (Lines 'talents')
        if (@("$((Held 'known' (Step 'before').To).F.names)" -match 'Mangle').Count -and "$((Held 'known' (Step 'before').To).F.names)") { 'Mangle was learned before' }
        elseif ($is -and "$($is.F.names)" -notmatch 'Mangle') { "Mangle was not learned, $($is.F.spent) points spent" }
    }
    Judge = {
        $names = "$((Last (Lines 'known')).F.names)"
        Check 'Mangle (Bear) is in the book' ($names -match 'Mangle \(Bear\)') $names
        Check 'Mangle (Cat) is in the book' ($names -match 'Mangle \(Cat\)') $names
        $is = Last (Lines 'talents')
        Check 'No more points than there are' $(if ($is) { [int] $is.F.free + [int] $is.F.spent -eq 61 }) "$($is.F.free) free, $($is.F.spent) spent"
    }
}
