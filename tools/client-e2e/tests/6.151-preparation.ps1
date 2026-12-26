# A druid of level 70 learns some points of a talent. 6.151 looks if they are there after a new login.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '0a294c79'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = @{ F3 = '/script LearnTalent(2, 1)' }
    Watch = @{ talents = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F3'); Every = 1500; Observe = @{ name = 'learn'; cond = 'wait'; wait = 7; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The login after it: 6.151'
    Judge = {
        $was = Held 'talents' (Step 'before').To; $is = Held 'talents' (Step 'after').To
        Check '61 points together' $(if ($was) { [int] $was.F.free + [int] $was.F.spent -eq 61 }) "$($was.F.free) free, $($was.F.spent) spent"
        # Another run on the same world finds the talent full.
        Check 'Points are learned' $(if ($was -and $is -and $was.F.spent -lt 5) { [int] $is.F.spent -gt [int] $was.F.spent }) "$($was.F.spent) to $($is.F.spent)"
        Check 'and are no longer free' $(if ($is) { [int] $is.F.free + [int] $is.F.spent -eq 61 }) "$($is.F.free) free, $($is.F.spent) spent"
    }
}
