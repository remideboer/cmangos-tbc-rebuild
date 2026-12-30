# 6.502 Before a fight a companion takes an elixir, and while the player stands still it eats until it is Well Fed. Before 6.503 and 6.505, once after a start of the world.
@{
    Account = 'tester37'; Character = 'Provider'; NeedsCommit = '87bb6840'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Rucksack'; F5 = '/target Rucksack' }
    Watch = @{ chat = $true; targetBuffs = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        @{ Keys = @('F5'); Every = 500; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Rucksack'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @(); Observe = @{ name = 'meal'; cond = 'wait'; wait = 22; seconds = 25 } }
    )
    NotProven = 'That it sits while it eats and stands up after it: see the pictures'
    Judge = {
        if (!(Step 'meal')) { return }
        $with = { param($name) First @(Lines 'targetbuffs' 'of=Rucksack' | Where-Object { @("$($_.F.names)" -split '/') -contains $name }) }
        $elixir = & $with 'Strength'; $food = & $with 'Food'; $fed = & $with 'Well Fed'
        Check "It has the buff of the Elixir of Ogre's Strength" ([bool] $elixir) $(if ($elixir) { 'Strength' } else { 'no buff Strength' })
        Check 'It eats while I stand still' ([bool] $food) $(if ($food) { 'Food at {0:0.0} s' -f $food.At } else { 'no food' })
        Check 'and is Well Fed' ([bool] $fed) $(if ($fed) { 'at {0:0.0} s' -f $fed.At } else { 'not in 22 s' })
        if ($food -and $fed) { Check 'after about ten seconds' ($fed.At - $food.At -ge 8.5 -and $fed.At - $food.At -le 12) ('{0:0.0} s' -f ($fed.At - $food.At)) }
    }
}
