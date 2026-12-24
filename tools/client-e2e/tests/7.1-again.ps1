# 7.1 on the second visit it stays quiet. Only right after 7.1: the character logged out in the dungeon, close to the scene.
@{
    Account = 'tester5'; Character = 'Shadowfang'; NeedsCommit = '10280c0c'
    Place = @{ map = 33; x = -220; y = 2136; radius = 14; fix = 'Run 7.1 first; it leaves the character in the dungeon.' }
    Seconds = 100
    Patience = 50
    Casts = $false
    Helpers = @{ F9 = '/target Deathstalker Vincent'; F8 = '/target Arugal' }
    Watch = @{ inside = $true; who = $true; said = 'Arugal'; previous = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'vincent'; cond = 'target'; unit = 'Deathstalker Vincent'; full = 0; seconds = 40; clear = 'F9'; setup = 'Vincent is not in sight' } }
        # The first line comes 14.4 seconds after the first visit begins, the last 30.
        @{ Keys = @('F8'); Every = 1000; Observe = @{ name = 'quiet'; cond = 'wait'; wait = 30; seconds = 34 } }
    )
    NotProven = 'A second visit through the portal: this is a new login inside the dungeon', 'That a new dungeon has the scene again'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Shadowfang' -or $before.F.said -ne 4) { 'the last login did not hear the four lines: run 7.1 first' }
        elseif ($before.F.minutes -ge 28) { 'more than half an hour later the dungeon starts over' }
        elseif (!@(Lines 'inside' 'on=1').Count) { 'the character is not in the dungeon' }
    }
    Judge = {
        $said = @(Lines 'said' 'by=Arugal'); $seen = First (Lines 'who' 'name=Arugal')
        $waited = @(Lines 'met' 'quiet').Count -gt 0
        Check 'Arugal says nothing' $(if ($said.Count) { $false } elseif ($waited) { $true }) "$($said.Count) lines"
        Check 'He does not appear' $(if ($seen) { $false } elseif ($waited) { $true }) $(if ($seen) { "at $($seen.At) s" })
    }
}
