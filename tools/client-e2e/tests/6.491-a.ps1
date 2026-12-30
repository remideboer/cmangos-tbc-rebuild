# 6.491 The world does not stand still when somebody comes where nobody was since its start (D-93). This is the part of Defender, who fights on
# in Theramore while Horizon logs in on the Shimmering Flats and rides away.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Defender'; NeedsCommit = '5e480f15'
    Seconds = 430
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Files = $true
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F8 = '/target Defender' }
    Watch = @{ log = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'strike'; cond = 'log'; kind = 'SWING_'; by = 'by=Defender'; to = "to=$enemy"; seconds = 30; setup = 'no blow on the dummy' } }
        # The dummy resets on its own clock, and that ends the attack: once after 53 seconds in round 30.
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'on and on'; cond = 'wait'; wait = 150; seconds = 153 } }
        @{ Keys = @('F8'); Every = 1000; WaitFor = 'ride'; Observe = @{ name = 'on'; cond = 'target'; unit = 'Defender'; full = 0; seconds = 330; setup = 'Horizon did not end the ride' } }
    )
    NotProven = , 'A longer pause of which world.log knows nothing: the client itself stood still then, and that is INCONCLUSIVE'
    Problem = { if ($Packets -match 'measured=0\b') { 'the world does not measure its ticks (TickMetrics)' } }
    Judge = {
        $on = Step 'on'; $strike = Step 'strike'
        if (!$on -or !$strike) { return }
        $blows = @(Lines 'log' 'SWING_', 'by=Defender' | Where-Object { $_.At -ge $strike.To -and $_.At -le $on.To } | ForEach-Object At)
        $gaps = @(@(for ($i = 1; $i -lt $blows.Count; $i++) { $blows[$i] - $blows[$i - 1] }) | Sort-Object)
        $usual = if ($gaps.Count -ge 25) { $gaps[[int] [math]::Floor($gaps.Count / 2)] }
        $longest = if ($usual) { $gaps[-1] }
        $seen = if ($usual) { '{0} blows, usually {1:0.0} s apart and at most {2:0.0} s' -f $blows.Count, $usual, $longest } else { "only $($blows.Count) blows" }
        CheckNoPause 'Defender strikes on without a pause' $longest ($usual + 0.8) $seen
        CheckWorldGoesOn
    }
}
