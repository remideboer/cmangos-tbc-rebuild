# 6.123 Demonic Embrace gives stamina and health.
@{
    Account = 'tester11'; Character = 'Embraced'; NeedsCommit = '676370af'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true; own = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'The same warlock without the talent (4070 health)'
    Judge = {
        $sheet = (Held 'sheet' (Step 'look').To).F
        Check '87 stamina' $(if ($sheet) { $sheet.stamina -eq 87 }) "$($sheet.stamina)"
        Check '4180 health at most' $(if ($sheet) { $sheet.health -eq 4180 }) "$($sheet.health)"
        $own = Held 'own' (Step 'look').To
        Check 'All of it is there' $(if ($own -and $sheet) { $own.F.health -eq $sheet.health }) "$($own.F.health)"
    }
}
