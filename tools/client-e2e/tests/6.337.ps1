# 6.337 Noggenfogger and Savory Deviate Delight each change the player.
@{
    Account = 'tester16'; Character = 'Tinkerer'; NeedsCommit = '6f19d4cb'
    Seconds = 100
    Patience = 30
    Casts = $false
    Helpers = @{ F5 = '/use Noggenfogger Elixir'; F6 = '/use Savory Deviate Delight' }
    Watch = @{ cast = $true; auras = $true; bag = @(8529, 6657) }
    Steps = @(
        @{ Keys = @('F5'); Every = 4000; Observe = @{ name = 'drink'; cond = 'buff'; who = 'player'; spell = 'Noggenfogger Elixir'; seconds = 30 } }
        @{ Keys = @('F5'); Every = 4000; Observe = @{ name = 'more'; cond = 'wait'; wait = 14; seconds = 16 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'eat'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The skeleton, the size, the pirate and the ninja: the record has the names of the buffs'
    Judge = {
        $drink = Step 'drink'; $eat = Step 'eat'
        if (!$drink) { return }
        Check 'Noggenfogger does something' $drink.Met "$((Held 'buffs' $drink.To).F.names)"
        if ($eat) {
            $names = "$((Held 'buffs' $eat.To).F.names)"
            Check 'Savory Deviate Delight makes a pirate or a ninja' ($names -match 'Yaaarrrr|Flip Out') $names
        }
    }
}
