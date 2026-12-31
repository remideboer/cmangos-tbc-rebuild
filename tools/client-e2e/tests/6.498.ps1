# 6.498 With the box of the add-on RunInCombat off, a character that walks goes on walking in a fight. Then the box goes on again.
$enemy = 'Defias Cutpurse'
@{
    Account = 'tester35'; Character = 'Ambler'; NeedsCommit = '8ae18cd3'
    Seconds = 180
    Patience = 30
    Casts = $false
    Helpers = @{ F5 = '/click RunInCombatCheckButton'; F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ position = $true; log = $true; combat = $true; deaths = $true; own = $true; enemy = $enemy; plates = $true; checked = 'RunInCombatCheckButton' }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('DIVIDE'); Every = 60000; Observe = @{ name = 'key'; cond = 'wait'; wait = 1; seconds = 4 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'off'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('Q:1500'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; moving = $true; wait = 2.8; seconds = 5 } }
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 25; clear = 'F9'; setup = "no $enemy" } }
        @{ Keys = @('W:400', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 60; setup = 'no fight with the thief' } }
        @{ Keys = @('E:900'); Every = 60000; Observe = @{ name = 'fight'; cond = 'wait'; moving = $true; wait = 1.6; seconds = 4 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'on'; cond = 'wait'; wait = 1.2; seconds = 4 } }
        @{ Keys = @('F7', 'W:150'); Every = 1200; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 45; setup = 'the thief lived on' } }
    )
    NotProven = 'The change with the key down', 'That the box stays as it was after a new login', 'The place of the box under Interface Options'
    Problem = {
        $off = Step 'off'; $fight = Step 'fight'; $walk = Step 'walk'
        $box = if ($off) { Held 'checked' $off.To }
        if ($off -and !$box) { 'the add-on RunInCombat is not there' }
        elseif ($box -and $box.F.enabled -ne 1) { 'the box is grey: the server has RunInCombat.Enable = 0' }
        elseif ($box -and $box.F.on -ne 0) { 'the box did not change, or was off at the login' }
        elseif ($fight -and (Held 'combat' $fight.To).F.on -ne 1) { 'the fight was over before the walk in it' }
        elseif ($walk -and (PeakSpeed ($walk.From - 0.1) ($walk.To + 0.1) 3470.83 2314.58) -gt 6) { 'the walk key did nothing' }
    }
    Judge = {
        $walk = Step 'walk'; $fight = Step 'fight'
        if (!$fight) { return }
        $slow = PeakSpeed ($walk.From - 0.1) ($walk.To + 0.1) 3470.83 2314.58; $speed = PeakSpeed ($fight.From - 0.1) ($fight.To + 0.1) 3470.83 2314.58 # yards, WorldMapArea.dbc Elwynn
        Check 'With the box off it goes on walking in the fight' $(if ($speed -gt 1) { [math]::Abs($speed - $slow) -le 0.8 }) ('{0:0.0} yards a second, {1:0.0} before' -f $speed, $slow)
    }
}
