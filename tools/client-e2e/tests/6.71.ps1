# 6.71 Teleport: Ironforge brings the mage to Ironforge after a cast of 10 seconds and uses up a rune.
@{
    Account = 'tester8'; Character = 'Traveller'; NeedsCommit = 'aec49411'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 130
    Patience = 40
    Helpers = @{}
    Watch = @{ cast = $true; inside = $true; items = @{ used = 17031; made = 17032 } }
    Steps = @(
        # The cast takes 10 seconds and then comes a loading screen.
        @{ Keys = @('1'); Every = 14000; Observe = @{ name = 'there'; cond = 'zone'; zone = 'Ironforge'; seconds = 75 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 2.5; seconds = 6 } }
    )
    NotProven = 'The other cities; TP-SL34-164 checks every teleport of the data', 'The place in Ironforge; see the pictures'
    Problem = {
        if ($timeouts -contains 'there' -and !@(Lines 'cast' 'succeeded;spell=Teleport: Ironforge').Count) { 'the teleport was not cast: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
    }
    Judge = {
        $there = First (Lines 'met' 'there')
        Check 'The mage is in Ironforge' $(if ($there) { $true } elseif ($timeouts -contains 'there') { $false }) (((Lines 'inside') | ForEach-Object { $_.F.zone }) -join ' -> ')
        $items = @(Lines 'items'); $had = First $items; $left = Last $items
        Check 'One rune is gone' $(if ($there -and $had) { $had.F.used - $left.F.used -eq 1 }) $(if ($had) { "$($had.F.used) -> $($left.F.used)" })
        $start = First (Lines 'cast' 'start;spell=Teleport: Ironforge'); $done = First (Lines 'cast' 'succeeded;spell=Teleport: Ironforge')
        Check 'The cast takes 10 seconds' $(if ($start -and $done) { $done.At - $start.At -ge 9.3 -and $done.At - $start.At -le 11 }) $(if ($start -and $done) { '{0:0.0} s' -f ($done.At - $start.At) })
    }
}
