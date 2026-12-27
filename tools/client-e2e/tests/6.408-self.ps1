# 6.408 First half: Sturdy himself logs in and his health is written down. 6.408 compares his health as a companion with it.
@{
    Account = 'tester24'; Character = 'Sturdy'; NeedsCommit = 'fd7fb40d'
    Seconds = 40
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } }
    )
    NotProven = 'That his health is right: 6.408 compares it'
    Judge = {
        $health = "$((Held 'sheet' (Step 'look').To).F.health)"
        Check 'His health is known' $(if ([int] $health -gt 1000) { $true }) $health
    }
}
