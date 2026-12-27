# 6.259 Fire and Earth Elemental Totem each bring an elemental that fights along.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Chainbolt'; NeedsCommit = '6f19d4cb'
    Seconds = 120
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/startattack' }
    Watch = @{ log = $true; cast = $true; totems = $true; helpers = @('Greater Fire Elemental', 'Greater Earth Elemental'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('3', '4'); Every = 1700; Observe = @{ name = 'two'; cond = 'totems'; count = 2; seconds = 15; setup = 'the totems do not stand: is their cooldown over?' } }
        @{ Keys = @('F8', '1'); Every = 2300; Observe = @{ name = 'fight'; cond = 'wait'; wait = 25; seconds = 28 } }
    )
    NotProven = 'The look of the elementals'
    Judge = {
        $enemy = $definition.Watch.enemy
        if (!(Step 'fight')) { return }
        foreach ($name in 'Greater Fire Elemental', 'Greater Earth Elemental') {
            $blows = @(Lines 'helper' "by=$name", "to=$enemy")
            Check "The $name fights along" ([bool] $blows.Count) "$($blows.Count) blows on the dummy$(if ($blows.Count) { ', first ' + $blows[0].Text })"
        }
    }
}
