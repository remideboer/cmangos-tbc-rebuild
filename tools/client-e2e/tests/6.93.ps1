# 6.93 The enchant and the sharpening stone are still on the sword after a new login. Right after 6.92, which puts them on.
@{
    Account = 'tester8'; Character = 'Crusader'; NeedsCommit = '676370af'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true; tips = @(16); previous = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'A new start of the server in between'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Crusader') { 'the last login was another character: run 6.92 first' }
        elseif ($before.F.enchanted -ne 'yes') { '6.92 did not put the enchant on the sword' }
        elseif ($before.F.minutes -ge 25) { 'the stone may be worn off' }
    }
    Judge = {
        $tip = (Held 'tip16' (Step 'look').To).Text
        Check 'Crusader is still on the sword' $(if ($tip) { $tip -match '/Crusader/' }) "$tip"
        $left = if ($tip -match '\((\d+) min') { [int] $Matches[1] }
        Check 'The stone still runs' $(if ($tip) { $null -ne $left -and $left -ge 20 -and $left -lt 60 }) "$left minutes"
    }
}
