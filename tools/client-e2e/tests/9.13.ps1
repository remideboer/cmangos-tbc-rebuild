# 9.13 Who carries the Corrupted Ashbringer into the chapel is greeted as its lord. 9.14: with the sword drawn beside Mograine, his father comes.
# Two Scarlet Myrmidons stand on the way, before the door; they do not know the sword yet.
$enemy = 'Scarlet Commander Mograine'; $guard = 'Scarlet Myrmidon'
@{
    Account = 'tester27'; Character = 'Ashbearer'; NeedsCommit = '70b7608b'
    Place = @{ map = 189; x = 1010; y = 1399.3; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 400
    Patience = 40
    Casts = $false
    # Only an enemy that lives, and no other as long as there is one.
    Helpers = @{ F7 = "/targetenemy [noharm][dead]`n/startattack"; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; near = $true; deaths = $true; who = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('W:500', 'F7'); Every = 900; Observe = @{ name = 'guards'; cond = 'log'; kind = 'SWING_'; to = "to=$guard"; seconds = 40; setup = 'no blow on a Myrmidon' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'first'; cond = 'death'; unit = $guard; seconds = 60; setup = 'the first Myrmidon lived on' } }
        # No W any more once it strikes: it ran past the Myrmidon and stood with its back to him (round 26).
        @{ Keys = @('F7', 'W:300'); Every = 1000; Observe = @{ name = 'reach'; cond = 'log'; kind = 'SWING_'; by = 'by=Ashbearer'; to = "to=$guard"; seconds = 40; setup = 'no blow on the second Myrmidon' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'second'; cond = 'death'; unit = $guard; seconds = 80; setup = 'the second Myrmidon lived on' } }
        @{ Keys = @('W:600'); Every = 750; Observe = @{ name = 'door'; cond = 'said'; text = 'Kneel before the Ashbringer!'; seconds = 40 } }
        @{ Keys = @('W:600', 'F9'); Every = 700; Observe = @{ name = 'chapel'; cond = 'near'; seconds = 60; setup = 'could not walk up to Mograine' } }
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
        Check '9.13: he says "Kneel before the Ashbringer!"' $(if ($bow) { $true } elseif ($walk) { $false }) $(if ($bow) { 'at the door' } else { 'not a word' })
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
