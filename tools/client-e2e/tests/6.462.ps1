# 6.462 The own pet and a companion keep up with a running player, half a minute long.
$friend = 'Outrider'
@{
    Account = 'tester23'; Character = 'Rambler'; NeedsCommit = '8cbb7c25'
    Seconds = 140
    Patience = 30
    Company = 'pace'
    Helpers = @{ F2 = "/say .companion summon $friend"; F3 = '/run FlipCameraYaw(180)' }
    Watch = @{ position = $true; cast = $true; chat = $true; petbar = $true; pet = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 35; setup = 'companion was not summoned' } }
        # The client calls a companion the pet as long as there is no own one.
        @{ Keys = @('1'); Every = 14000; Observe = @{ name = 'imp'; cond = 'petother'; unit = $friend; seconds = 40; setup = 'no imp' } }
        # The companion runs behind the character: the camera looks back, for the pictures.
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'stand'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('Q:10000'); Every = 60000; Observe = @{ name = 'there'; cond = 'wait'; moving = 4; wait = 16; seconds = 18 } }
        @{ Keys = @('E:10000'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; moving = 4; wait = 16; seconds = 18 } }
    )
    NotProven = 'The pet of a hunter: here it is the imp of a warlock', 'How the running looks (6.521): see the pictures of there and back'
    Judge = {
        $friend = 'Outrider'
        $there = Step 'there'; $back = Step 'back'
        if (!$there -or !$back) { return }
        $speed = PeakSpeed $there.From $back.To 3470.83 2314.58 # yards, WorldMapArea.dbc Elwynn
        $ran = $speed -ge 4.4 -and $speed -le 7.8 # whatever CalmPace.Speed is
        $far = @(foreach ($name in 'there', 'back') { Company $name | Where-Object { $_.Who[$friend] } | ForEach-Object { $_.Who[$friend].Away } }) | Measure-Object -Maximum
        Check 'The companion stays close' $(if ($ran -and $far.Count -ge 20) { $far.Maximum -le 10 }) ('at most {0:0.0} yards away, {1} looks, {2:0.0} yards a second' -f $far.Maximum, $far.Count, $speed)
        # About ten yards; the client gives no distance.
        $lost = @(Lines 'petnear' 'ten=0' | Where-Object { $_.At -gt $there.From -and $_.At -le $back.To }).Count
        Check 'and the imp too' $(if ($ran -and (Held 'petnear' $there.From).F.ten -eq 1) { !$lost }) "out of ten yards $lost times"
        # Build eb8a8af: the companion ran at 7 yards a second and stood still, over and over, and was never more than 3.2 yards away.
        KeepsPace 'The companion walks without stopping and shooting forward' $friend 'there', 'back'
        KeepsPace 'and so does the imp' 'pet' 'there', 'back'
    }
}
