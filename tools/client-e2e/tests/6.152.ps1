# 6.152 Mangle gives the attack for the bear and for the cat. The macro tries the talent of the ninth row,
# and three others of Feral Combat at random, until there are 40 points. Level 57: from 58 the trainer has given both already.
@{
    Account = 'tester12'; Character = 'Mangler'; NeedsCommit = '35d96bd4'
    Seconds = 125
    Patience = 30
    Casts = $false
    Helpers = @{ F3 = '/script local n=GetNumTalents(2) for i=1,n do if select(3,GetTalentInfo(2,i))==9 then LearnTalent(2,i) end end for i=1,3 do LearnTalent(2,random(n)) end' }
    Watch = @{ talents = $true; known = @('Mangle (Bear)', 'Mangle (Cat)') }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F3'); Every = 500; Observe = @{ name = 'learn'; cond = 'known'; spell = 'Mangle (Bear)'; seconds = 85 } }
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
        Check 'No more points than there are' $(if ($is) { [int] $is.F.free + [int] $is.F.spent -eq 48 }) "$($is.F.free) free, $($is.F.spent) spent"
    }
}
