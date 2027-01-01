# 6.531 A companion that swims takes its elixir and leaves its food alone; back on land it eats.
# It is called in deep water: on land it would eat before the lake. The moat of Stormwind at the gate: no enemy within eighty yards.
$friend = 'Picnicker'
@{
    Account = 'tester40'; Character = 'Bather'; NeedsCommit = '770499c5'
    Place = @{ map = 0; x = -9032; y = 556; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = "/say .companion summon $friend" }
    Watch = @{ chat = $true; log = $true; ally = 'pet'; pet = $true; petBuffs = $true; place = $true; position = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 16; seconds = 19 } }
        # The moat is deep from eight yards on.
        @{ Keys = @('W:3500'); Every = 60000; Observe = @{ name = 'swim'; cond = 'wait'; wait = 6.5; seconds = 8 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'float'; cond = 'wait'; wait = 14; seconds = 16 } }
        # Backwards one swims two and a half yards a second.
        @{ Keys = @('S:7000'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 10; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'meal'; cond = 'buff'; who = 'pet'; spell = 'Food'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That it sits down to eat; see the pictures', 'A meal that is going on when it walks into the water'
    Problem = {
        $float = Step 'float'; $meal = Step 'meal'
        if ($float -and (Held 'combat' $float.To).F.on -eq 1 -or $meal -and (Held 'combat' $meal.To).F.on -eq 1) { 'something attacked: in a fight nobody takes an elixir or eats' }
        elseif ($float -and @(Lines 'place' | Where-Object { $_.At -gt $float.From -and $_.At -lt $float.To }).Count) { 'the character did not stay in deep water' }
        elseif ($float -and (Held 'place' $float.From).F.swims -ne 1) { 'the character did not swim' }
        elseif ($meal -and (Held 'place' $meal.From).F.swims -ne 0) { 'the character did not come back on land' }
    }
    Judge = {
        $float = Step 'float'; $meal = Step 'meal'
        if (!$float) { return }
        $wet = @(Lines 'petbuffs' | Where-Object { $_.At -le $float.To })
        $elixir = First @($wet | Where-Object { ($_.F.names -split '/') -contains 'Strength' })
        Check 'In the water it drinks its elixir' ([bool] $elixir) (Held 'petbuffs' $float.To).Text
        $ate = First @($wet | Where-Object { $_.F.names -match '(^|/)(Food|Drink|Well Fed)(/|$)' })
        Check 'and does not eat' (!$ate) $(if ($ate) { $ate.Text } else { '14 seconds without food' })
        if (!$meal -or $ate) { return }
        Check 'On land it eats' $meal.Met $(if ($meal.Met) { '{0:0.0} s after the way back' -f ($meal.To - $meal.From) } else { "$((Held 'petbuffs' $meal.To).Text)" })
    }
}
