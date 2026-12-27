# 6.390 The second half: a recipe that is read teaches the elixir and is used up. The next rank at the trainer needs a click.
@{
    Account = 'tester20'; Character = 'Brewscholar'; NeedsCommit = '3cd9f971'
    Seconds = 60
    Patience = 30
    Casts = $false # an item: CMSG_USE_ITEM
    Helpers = @{ F6 = '/use Recipe: Elixir of Minor Agility' }
    Watch = @{ chat = $true; cast = $true; bag = @(2553) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'bags'; item = 2553; atLeast = 1; seconds = 25; setup = 'the recipe is already used' } }
        @{ Keys = @('F6'); Every = 6000; Observe = @{ name = 'read'; cond = 'consumed'; item = 2553; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'Journeyman at the trainer'
    Judge = {
        $read = Step 'read'; $end = Step 'end'
        if (!$read) { return }
        Check 'The recipe is used up' $read.Met "$((Held 'bag' $read.To).Text)"
        if (!$end) { return }
        $learned = First @(Lines 'chat' 'Elixir of Minor Agility')
        Check 'and the client says what is learned' ([bool] $learned) "$($learned.Text)"
    }
}
