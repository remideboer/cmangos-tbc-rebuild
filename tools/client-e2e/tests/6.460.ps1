# 6.460 A character runs at 7 yards a second, out of combat, in a fight and after it. It never jumps back. Needs CalmPace.Speed at its default of 7.
$enemy = 'Defias Cutpurse'
@{
    Account = 'tester31'; Character = 'Stroller'; NeedsCommit = 'fa93dadf'
    Seconds = 200
    Patience = 30
    Casts = $false
    Helpers = @{ F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ position = $true; log = $true; combat = $true; deaths = $true; own = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        # 70 yards over even ground, and back: half a minute.
        @{ Keys = @('Q:10000'); Every = 60000; Observe = @{ name = 'there'; cond = 'wait'; wait = 16; seconds = 18 } }
        @{ Keys = @('E:10000'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 16; seconds = 18 } }
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 25; clear = 'F9'; setup = "no $enemy" } }
        @{ Keys = @('W:400', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'no fight with the thief' } }
        @{ Keys = @('Q:900'); Every = 60000; Observe = @{ name = 'fight'; cond = 'wait'; wait = 1.6; seconds = 4 } }
        @{ Keys = @('F7', 'W:150'); Every = 1200; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 45; setup = 'the thief lived on' } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'quiet'; seconds = 20; setup = 'the fight did not end' } }
        @{ Keys = @('E:900'); Every = 60000; Observe = @{ name = 'after'; cond = 'wait'; wait = 2.2; seconds = 5 } }
    )
    NotProven = 'How it looks: see the pictures', 'What somebody else sees of it'
    Problem = {
        $fight = Step 'fight'
        if ($fight -and (Held 'combat' $fight.To).F.on -ne 1) { 'the fight was over before the run in it' }
    }
    Judge = {
        $wide = 3470.83; $high = 2314.58 # yards, WorldMapArea.dbc Elwynn
        $speed = @{}
        foreach ($name in 'there', 'back', 'fight', 'after') { $step = Step $name; if ($step) { $speed[$name] = PeakSpeed ($step.From - 0.1) ($step.To + 0.1) $wide $high } }
        if (!$speed['there'] -or !$speed['back']) { return }
        $told = { param($name) '{0:0.0} yards a second' -f $speed[$name] }
        # Walking is 4.5 at most, and running out of combat was 4.75 before. Without a step nothing can be said.
        $normal = { param($name) if ($speed[$name] -gt 1) { $speed[$name] -ge 6.4 -and $speed[$name] -le 7.8 } }
        foreach ($name in 'there', 'back') { Check "The way $name goes at the normal speed" (& $normal $name) (& $told $name) }
        $jump = ('there', 'back' | ForEach-Object { $step = Step $_; FellBack ($step.From + 0.1) $step.To $wide $high } | Measure-Object -Maximum).Maximum
        Check 'It never jumps back' ($jump -le 1) ('at most {0:0.0} yards' -f $jump)
        if ($speed.ContainsKey('fight')) { Check 'The same speed in a fight' (& $normal 'fight') (& $told 'fight') }
        if ($speed.ContainsKey('after')) { Check 'and after it' (& $normal 'after') (& $told 'after') }
    }
}
