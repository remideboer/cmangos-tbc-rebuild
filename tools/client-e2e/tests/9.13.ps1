# 9.13 Who carries the Corrupted Ashbringer into the chapel is greeted as its lord. 9.14: with the sword drawn beside Mograine, his father comes.
# The greeting comes at the entrance of the wing (area trigger 4089), and from there on every Scarlet is friendly.
$enemy = 'Scarlet Commander Mograine'
@{
    Account = 'tester27'; Character = 'Ashbearer'; NeedsCommit = '70b7608b'
    Place = @{ map = 189; x = 864.6; y = 1321.6; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 340
    Patience = 40
    Casts = $false
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; near = $true; who = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'door'; cond = 'said'; text = 'Kneel before the Ashbringer!'; seconds = 20 } }
        # Through the court and the garden, past everyone who was an enemy.
        @{ Route = @(@(874.7, 1344), @(874, 1385), @(874, 1400), @(900, 1401), @(949.6, 1404.8), @(967.2, 1415.5), @(983.2, 1421.6), @(990.5, 1428), @(1064, 1399), @(1140, 1399)); Keys = @('W:600', 'F9'); Every = 700; Observe = @{ name = 'chapel'; cond = 'near'; seconds = 120; setup = 'could not walk up to Mograine' } }
        @{ Keys = @(); Observe = @{ name = 'blade'; cond = 'said'; text = "my father's blade"; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'father'; cond = 'said'; text = 'Renault...'; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'forgiven'; cond = 'said'; text = 'You are forgiven...'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'That they kneel, how the Highlord looks and walks, and that his son lies dead; see the pictures', 'The colour of the names'
    Judge = {
        $he = 'Scarlet Commander Mograine'; $father = 'Highlord Mograine'
        $bow = First (Lines 'said' @("by=$he", 'Kneel before the Ashbringer!'))
        $walk = Step 'door'
        Check '9.13: he says "Kneel before the Ashbringer!"' $(if ($bow) { $true } elseif ($walk) { $false }) $(if ($bow) { 'at the entrance' } else { 'not a word' })
        if (!$bow) { return }
        $there = Step 'chapel'
        Check '9.13: the door is open' $(if ($there -and $there.Met) { $true }) $(if ($there -and $there.Met) { 'the player stands beside Mograine' } else { 'did not get there' })
        $blow = First @(Lines 'log' 'to=Ashbearer' | Where-Object { $_.At -gt $bow.At + 1 -and $_.F.by -ne 'Ashbearer' })
        Check '9.13: nobody in the chapel attacks' $(if ($blow) { $false } elseif ($there -and $there.Met) { $true }) $(if ($blow) { $blow.Text } else { 'no blow' })
        # 9.14
        if (!$there -or !$there.Met) { return }
        $words = @(
            @{ By = $he; Text = "my father's blade"; Name = 'his son speaks about the sword' }
            @{ By = $father; Text = 'Renault...'; Name = 'the Highlord calls his son' }
            @{ By = $he; Text = 'Father... But... How?'; Name = 'his son is surprised' }
            @{ By = $father; Text = 'I AM ASHBRINGER'; Name = 'the Highlord accuses him' }
            @{ By = $he; Text = 'Forgive me, father!'; Name = 'his son asks forgiveness' }
            @{ By = $father; Text = 'You are forgiven...'; Name = 'the Highlord forgives him' })
        $before = $there.To - 12; $late = 12 # he can see the sword from 15 yards
        foreach ($word in $words) {
            $line = First (Lines 'said' @("by=$($word.By)", $word.Text))
            Check "9.14: $($word.Name)" $(if ($line) { $line.At -ge $before } elseif ($finished.At - $there.To -gt 60) { $false }) $(if ($line) { '{0:0.0} s after the walk' -f ($line.At - $there.To) } else { 'not a word' })
            if ($line) { $before = $line.At }
        }
        $first = First (Lines 'said' @("by=$he", "my father's blade"))
        if ($first) { Check '9.14: within 10 seconds' ($first.At - $there.To -le $late) ('{0:0.0} s' -f ($first.At - $there.To)) }
        $own = Last @(Lines 'said' "by=$father")
        Check '9.14: nobody breaks the scene off' $(if ($own) { !@(Lines 'combat' 'on=1' | Where-Object { $_.At -gt $there.To -and $_.At -lt $own.At }).Count }) 'no fight'
    }
}
