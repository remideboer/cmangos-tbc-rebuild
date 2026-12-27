# 6.337 Noggenfogger, Savory Deviate Delight and the pirate wand each change the player.
@{
    Account = 'tester16'; Character = 'Tinkerer'; NeedsCommit = '6f19d4cb'
    Seconds = 100
    Patience = 30
    Casts = $false
    Helpers = @{ F5 = '/use Noggenfogger Elixir'; F6 = '/use Savory Deviate Delight'; F7 = '/use [target=player] Hallowed Wand - Pirate' }
    Watch = @{ cast = $true; auras = $true; bag = @(8529, 6657) }
    Steps = @(
        @{ Keys = @('F5'); Every = 4000; Observe = @{ name = 'drink'; cond = 'buff'; who = 'player'; spell = 'Noggenfogger Elixir'; seconds = 30 } }
        @{ Keys = @('F5'); Every = 4000; Observe = @{ name = 'more'; cond = 'wait'; wait = 14; seconds = 16 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'eat'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'wave'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The skeleton, the size, the pirate and the ninja: the record has the names of the buffs'
    Judge = {
        $drink = Step 'drink'; $eat = Step 'eat'; $wave = Step 'wave'
        if (!$drink) { return }
        Check 'Noggenfogger does something' $drink.Met "$((Held 'buffs' $drink.To).F.names)"
        if ($eat) {
            $names = "$((Held 'buffs' $eat.To).F.names)"
            Check 'Savory Deviate Delight makes a pirate or a ninja' ($names -match 'Yaaarrrr|Flip Out') $names
        }
        if ($wave) {
            $names = "$((Held 'buffs' $wave.To).F.names)"
            Check 'The wand makes a pirate' ($names -match 'Pirate Costume') $names
        }
    }
}
