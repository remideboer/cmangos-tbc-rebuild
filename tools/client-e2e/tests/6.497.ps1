# 6.497 A character that walks runs in a fight, and walks again after it. Needs RunInCombat.Enable at its default of 1.
$enemy = 'Defias Cutpurse'
@{
    Account = 'tester31'; Character = 'Stroller'; NeedsCommit = '8ae18cd3'
    # Who stands where an earlier run ended has the thief, back after 72 minutes, at its side.
    Place = @{ map = 0; x = -9196.9; y = 223.2; radius = 12; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 200
    Patience = 30
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ position = $true; log = $true; combat = $true; deaths = $true; own = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('DIVIDE'); Every = 60000; Observe = @{ name = 'key'; cond = 'wait'; wait = 1; seconds = 4 } }
        @{ Keys = @('Q:1500'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; moving = $true; wait = 2.8; seconds = 5 } }
        @{ Keys = @('E:1500'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 2.8; seconds = 5 } }
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 25; clear = 'F9'; setup = "no $enemy" } }
        @{ Keys = @('W:400', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 60; setup = 'no fight with the thief' } }
        @{ Keys = @('Q:900'); Every = 60000; Observe = @{ name = 'fight'; cond = 'wait'; moving = $true; wait = 1.6; seconds = 4 } }
        @{ Keys = @('F7', 'W:150'); Every = 1200; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 45; setup = 'the thief lived on' } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'quiet'; seconds = 20; setup = 'the fight did not end' } }
        @{ Keys = @('E:1500'); Every = 60000; Observe = @{ name = 'after'; cond = 'wait'; moving = $true; wait = 2.8; seconds = 5 } }
        # Back to where it came from, running, so that a next run on the same start begins away from the thief.
        @{ Keys = @('DIVIDE'); Every = 60000; Observe = @{ name = 'run'; cond = 'wait'; wait = 1; seconds = 4 } }
        @{ Keys = @('S:4000'); Every = 60000; Observe = @{ name = 'away'; cond = 'wait'; wait = 5; seconds = 8 } }
    )
    NotProven = 'How it looks: see the pictures', 'The change with the key down, unless the fight began during a step'
    Problem = {
        $fight = Step 'fight'
        if ($fight -and (Held 'combat' $fight.To).F.on -ne 1) { 'the fight was over before the run in it' }
        $walk = Step 'walk'
        # Whoever chooses to walk in a fight goes on walking in it.
        if ($walk -and (Held 'combat' $walk.From).F.on -eq 1) { 'the fight began before the walk' }
        if ($walk -and (PeakSpeed ($walk.From - 0.1) ($walk.To + 0.1) 3470.83 2314.58) -gt 6) { 'the walk key did nothing' }
    }
    Judge = {
        $speed = @{}
        foreach ($name in 'walk', 'fight', 'after') { $step = Step $name; if ($step) { $speed[$name] = PeakSpeed ($step.From - 0.1) ($step.To + 0.1) 3470.83 2314.58 } } # yards, WorldMapArea.dbc Elwynn
        if (!$speed['walk']) { return }
        $told = { param($name) '{0:0.0} yards a second' -f $speed[$name] }
        # Walking is 4.5 at most (CalmPace.WalkSpeed), running 7. Without a step nothing can be said.
        if ($speed.ContainsKey('fight')) { Check 'It runs in the fight' $(if ($speed['fight'] -gt 1) { $speed['fight'] -ge 6.4 -and $speed['fight'] -le 7.8 }) (& $told 'fight') }
        if ($speed.ContainsKey('after')) { Check 'and walks as before after it' $(if ($speed['after'] -gt 1) { [math]::Abs($speed['after'] - $speed['walk']) -le 0.8 }) (& $told 'after') }
    }
}
