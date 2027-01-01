# 6.544 An enemy that dies far from its place comes back there in time, also when nobody stays near the corpse (D-123).
# The wolf is lured away, dies, and the player waits on the other side of its place, where the corpse is out of sight.
# This one Young Wolf is back after 180 seconds in the lab database, where most enemies need 12 times as long as in 2.4.3.
$enemy = 'Young Wolf'
# Once this client has seen the wolf die, /target with the whole name does not find it any more, not even alive in front of
# the character. Half the name does, and so does /targetenemy (round 35).
function Anew($step) { $step.Keys = @($step.Keys | ForEach-Object { if ($_ -eq 'F9') { 'F4' } else { $_ } }); $step }
@{
    Account = 'tester41'; Character = 'Drover'; NeedsCommit = 'dbfa2f1a'
    Place = @{ map = 0; x = -8890; y = -272; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 560
    Patience = 30
    Casts = $false
    # F8 tells the observer that the way is done.
    Helpers = @{ F9 = "/target $enemy"; F7 = '/startattack'; F10 = '/stopattack'; F4 = '/target Young'; F8 = '/target Drover'; F5 = '/cleartarget' }
    Watch = @{ log = $true; deaths = $true; enemy = $enemy; plates = $true; position = $true; combat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 8; seconds = 11 } }
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Fine
        @{ Keys = @('F7', 'W:150'); Every = 700; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_DAMAGE'; by = 'by=Drover'; to = "to=$enemy"; seconds = 30; setup = 'no blow on the wolf' } }
        @{ Keys = @('F10'); Every = 60000; Observe = @{ name = 'stop'; cond = 'wait'; wait = 1; seconds = 3 } }
        @{ Route = @(@(-8940, -270), @(-8985, -268)); Keys = @('F8'); Every = 1000; Observe = @{ name = 'lure'; cond = 'target'; unit = 'Drover'; full = 0; seconds = 60; setup = 'the way to the other side was not done' } }
        @{ Toward = @($enemy); Keys = @('F9', 'F7'); Every = 800; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 40; setup = 'the wolf did not die' } }
        @{ Route = @(@(-8940, -270), @(-8895, -272), @(-8850, -272)); Keys = @('F8'); Every = 1000; Observe = @{ name = 'away'; cond = 'target'; unit = 'Drover'; full = 0; seconds = 80; setup = 'the way back was not done' } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'nobody'; cond = 'gone'; seconds = 8; setup = 'the target could not be let go' } }
        # Without the wolf the test ends here.
        @{ Keys = @('F4'); Every = 2500; Observe = @{ name = 'returned'; cond = 'target'; unit = $enemy; full = 90; seconds = 215 } }
        @{ Route = @(, @(-8890, -272)); Keys = @('F4'); Every = 1000; Observe = @{ name = 'there'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'the wolf was out of sight again' } }
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Fine | ForEach-Object { $_.Observe.name = "again $($_.Observe.name)"; Anew $_ }
        @{ Keys = @('F4', 'F7', 'W:150'); Every = 700; Observe = @{ name = 'second blow'; cond = 'log'; kind = 'SWING_'; by = 'by=Drover'; to = "to=$enemy"; seconds = 30 } }
        @{ Keys = @('F4', 'F7'); Every = 900; Observe = @{ name = 'second death'; cond = 'death'; unit = $enemy; seconds = 30 } }
    )
    NotProven = 'An enemy on patrol, and one that nobody comes near for longer: DeadFarFromHomeTest'
    Problem = {
        $kill = Step 'kill'
        if (!$kill -or !$kill.Met) { return }
        # The map of Elwynn is 3470.83 by 2314.58 yards, and the record has millionths of it.
        $from = (Held 'position' (Step 'blow').To).F; $to = (Held 'position' $kill.To).F
        $far = [math]::Sqrt([math]::Pow(($to.x - $from.x) * 0.00347083, 2) + [math]::Pow(($to.y - $from.y) * 0.00231458, 2))
        if ($far -lt 60) { 'the wolf fell {0:0} yards from its place, not far enough' -f $far }
    }
    Judge = {
        $kill = Step 'kill'; $returned = Step 'returned'; $blow = Step 'second blow'
        if (!$returned) { return }
        $after = $returned.To - (Last @(Lines 'death' 'Young Wolf' | Where-Object { $_.At -le $kill.To + 0.1 })).At
        # A key every 2.5 seconds looks for it.
        Check 'The wolf is back at its place within three and a half minutes' $(if ($returned.Met) { $after -le 210 } elseif ($after -ge 210) { $false }) $(if ($returned.Met) { '{0:0} s after its death' -f $after } else { 'not there after {0:0} s' -f $after })
        if ($returned.Met) { Check 'and not before its three minutes are over' ($after -ge 178) ('{0:0} s' -f $after) }
        if ($blow) { Check 'It can be attacked again' $blow.Met $(if ($blow.Met) { 'a blow' } else { 'no blow' }) }
    }
}
