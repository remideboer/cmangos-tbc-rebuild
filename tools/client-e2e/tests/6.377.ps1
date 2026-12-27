# 6.377 The logout of a character does not hold up the world, and it comes back with what it had. Run it with -Runs 5.
@{
    Account = 'tester9'; Character = 'Defender'; NeedsCommit = '7184e4a8'
    Seconds = 40
    Patience = 40 # the logout is what this is about
    Casts = $false
    Saves = $true
    Helpers = @{}
    Watch = @{ kept = $true; previous = $true; position = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'That the database has the same: what the client sees comes from the memory of the server', 'The first run has nothing to compare with'
    Problem = { if ($Packets -match 'measured=0\b') { 'the world does not measure its ticks (TickMetrics)' } }
    Judge = {
        if (!(Step 'look')) { return }
        $saves = $Packets -match 'server saves slow=(\d+) lost=(\d+)'
        $slow = [int] $Matches[1]; $lost = [int] $Matches[2]
        Check 'No slow tick for the save' $(if ($saves) { $slow -eq 0 }) "$slow"
        Check 'No save is lost' $(if ($saves) { $lost -eq 0 }) "$lost"
        $before = First (Lines 'previous')
        $now = (Last (Lines 'kept')).F.all
        if ($before -and $before.F.character -eq 'Defender' -and "$($before.F.kept)" -notin 'nil', '') {
            Check 'Place, money and items are the same as before' $(if ($now) { "$($before.F.kept)" -eq "$now" }) "$($before.F.kept) and $now"
        }
    }
}
