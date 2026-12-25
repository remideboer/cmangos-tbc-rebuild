# 5.1 .habitat counts the wolves at the Tower of Azora; one killed is one less.
$enemy = 'Gray Forest Wolf'
@{
    Account = 'tester2'; Character = 'Wolves'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -9462.5; y = -551.6; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 130
    Patience = 20
    Casts = $false
    Helpers = @{ F2 = '/say .habitat'; F8 = '/cleartarget'; F9 = "/target $enemy`n/targetenemy [dead]`n/startattack [nodead]" }
    Watch = @{ log = $true; chat = $true; deaths = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 4000; Observe = @{ name = 'all'; cond = 'chat'; text = ' alive'; seconds = 40 } }
        # The wolf can bite from behind: turn until a blow lands.
        @{ Keys = @('F9', 'D:250'); Every = 600; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 50; setup = 'no wolf died' } }
        # Another one can still be on its way.
        @{ Keys = @('F2'); Every = 4000; Observe = @{ name = 'fewer'; cond = 'chat'; text = ' alive'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The lines at 12 wolves and at none (5.2)', 'That they come back (5.3 and later)'
    Problem = {
        if (@(Lines 'chat' ' alive' | Where-Object { $_.Text -match 'only \d+ of' }).Count) { 'many wolves were dead before the test' }
    }
    Judge = {
        $counts = @(foreach ($line in Lines 'chat' ' alive') { if ($line.Text -match '(\d+) of (\d+) alive') { [pscustomobject]@{ At = $line.At; Now = [int] $Matches[1]; Most = [int] $Matches[2] } } })
        $dead = @(Lines 'death' 'Gray Forest Wolf')
        $all = First $counts
        Check 'All 25 wolves are alive' $(if ($all) { $all.Now -eq 25 -and $all.Most -eq 25 } elseif ($timeouts -contains 'all') { $false }) $(if ($all) { "$($all.Now) of $($all.Most)" } else { 'no answer' })
        $later = Last @($counts | Where-Object { $dead.Count -and $_.At -gt $dead[0].At })
        $gone = @($dead | Where-Object { $later -and $_.At -lt $later.At - 0.3 }).Count
        $most = @($dead | Where-Object { $later -and $_.At -lt $later.At + 0.3 }).Count
        Check 'Every dead one is one less' $(if ($later) { $all.Now - $later.Now -ge $gone -and $all.Now - $later.Now -le $most }) $(if ($later) { "$($later.Now) after $most dead" } else { 'not asked again' })
    }
}
