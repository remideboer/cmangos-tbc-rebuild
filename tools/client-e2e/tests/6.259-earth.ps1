# 6.259-earth Earth Elemental Totem brings an elemental that fights along. The two totems share a cooldown of 2 minutes, so each has its test.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Chainbolt'; NeedsCommit = '6f19d4cb'
    Seconds = 120
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/startattack' }
    Watch = @{ log = $true; cast = $true; totems = $true; helpers = @('Greater Earth Elemental'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('4'); Every = 1700; Observe = @{ name = 'stands'; cond = 'totems'; count = 1; seconds = 15; setup = 'the totem does not stand: is its cooldown over?' } }
        @{ Keys = @('F8', '1'); Every = 2300; Observe = @{ name = 'fight'; cond = 'wait'; wait = 25; seconds = 28 } }
    )
    NotProven = 'The look of the elemental'
    Judge = {
        $enemy = $definition.Watch.enemy
        if (!(Step 'fight')) { return }
        $blows = @(Lines 'helper' 'by=Greater Earth Elemental', "to=$enemy")
        Check 'The Greater Earth Elemental fights along' ([bool] $blows.Count) "$($blows.Count) blows on the dummy$(if ($blows.Count) { ', first ' + $blows[0].Text })"
    }
}
