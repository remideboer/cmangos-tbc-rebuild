# O.7 A companion gives its buff again after the player took it away. After O.7-preparation, and before Shifter is a companion
# for the first time since the world started: the server keeps the bar of that first time (CompanionService.savedBars).
# In Moonglade: near two creatures that fight, as the dummies of Theramore do, a companion only buffs who fights too.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '35d96bd4'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Shifter'; F3 = '/cancelaura Mark of the Wild' }
    Watch = @{ auras = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'given'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 45 } }
        @{ Keys = @('F3'); Every = 800; Observe = @{ name = 'away'; cond = 'faded'; who = 'player'; spell = 'Mark of the Wild'; seconds = 10; setup = 'the buff could not be taken away' } }
        @{ Keys = @(); Observe = @{ name = 'again'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That it buffs itself first', 'A click with the right mouse button on the icon'
    Judge = {
        $given = Step 'given'; $again = Step 'again'
        Check 'The companion gives Mark of the Wild' $(if ($given) { $given.Met }) $(if ($given) { '{0:0.0} s' -f ($given.To - $given.From) })
        Check 'and gives it again' $(if ($again) { $again.Met }) $(if ($again) { '{0:0.0} s later' -f ($again.To - $again.From) })
    }
}
