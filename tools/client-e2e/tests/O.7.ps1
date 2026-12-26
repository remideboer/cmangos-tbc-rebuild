# O.7 A companion gives its buff again after the player took it away. After O.7-preparation, which puts Mark
# of the Wild on the first button of Shifter. For 6.303 it also takes the second spell of the companion off autocast.
# In Moonglade: near two creatures that fight, as the dummies of Theramore do, a companion only buffs who fights too.
@{
    Account = 'tester12'; Character = 'Respec'; NeedsCommit = '30d9bca8'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion Shifter'; F3 = '/cancelaura Mark of the Wild'; F4 = '/click PetActionButton5 RightButton' }
    Watch = @{ auras = $true; chat = $true; petAuto = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'given'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 45 } }
        @{ Keys = @('F3'); Every = 800; Observe = @{ name = 'away'; cond = 'faded'; who = 'player'; spell = 'Mark of the Wild'; seconds = 10; setup = 'the buff could not be taken away' } }
        @{ Keys = @(); Observe = @{ name = 'again'; cond = 'buff'; who = 'player'; spell = 'Mark of the Wild'; seconds = 45 } }
        # /script may not do this, and /petautocastoff finds the Cat Form of the player.
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'off'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That it buffs itself first'
    Judge = {
        $given = Step 'given'; $again = Step 'again'
        Check 'The companion gives Mark of the Wild' $(if ($given) { $given.Met }) $(if ($given) { '{0:0.0} s' -f ($given.To - $given.From) })
        $off = Step 'off'
        if ($off) {
            $was = ((Held 'petauto' $off.From).F.names -split '/')[1]; $is = ((Held 'petauto' $off.To).F.names -split '/')[1]
            Check 'The second spell goes off autocast' $(if ($was -match ' 1$') { $is -eq ($was -replace '1$', '0') }) "$was, then $is"
        }
        Check 'and gives it again' $(if ($again) { $again.Met }) $(if ($again) { '{0:0.0} s later' -f ($again.To - $again.From) })
    }
}
