# 6.452 A companion gets on a mount with its owner, keeps up with the ride, and gets off with the owner.
$friend = 'Outrider'
@{
    Account = 'tester23'; Character = 'Wayfarer'; NeedsCommit = '76ccf6bc'
    Seconds = 140
    Patience = 30
    Company = $true
    Helpers = @{ F2 = "/say .companion summon $friend"; F5 = '/dismount' }
    Watch = @{ auras = $true; position = $true; cast = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 35; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'foot'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 30; setup = 'no donkey, see 6.430' } }
        @{ Keys = @(); Observe = @{ name = 'sit'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # Ten seconds over even ground: 91 yards. A companion on foot would be 21 behind.
        @{ Keys = @('Q:10000'); Every = 60000; Observe = @{ name = 'there'; cond = 'wait'; wait = 11.5; seconds = 14 } }
        @{ Keys = @('E:10000'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 11.5; seconds = 14 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'down'; cond = 'faded'; who = 'player'; spell = 'Travel Donkey'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The donkey under the companion: the world says so, see the pictures', 'A longer ride than ten seconds in one direction'
    Judge = {
        $friend = 'Outrider'
        $foot = Last @(Company 'foot' | Where-Object { $_.Who[$friend] }); $sit = Last @(Company 'sit' | Where-Object { $_.Who[$friend] })
        if (!$foot -or !$sit) { return }
        Check 'On foot the companion has no mount' (!$foot.Who[$friend].Mount) "mount $($foot.Who[$friend].Mount)"
        Check 'It sits on the same donkey as its owner' ([bool] ($sit.Mount -and $sit.Who[$friend].Mount -eq $sit.Mount)) "owner $($sit.Mount), companion $($sit.Who[$friend].Mount)"
        $speed = @(foreach ($name in 'there', 'back') { $step = Step $name; if ($step) { PeakSpeed $step.From $step.To 3470.83 2314.58 } }) # yards, WorldMapArea.dbc Elwynn
        $far = @(foreach ($name in 'there', 'back') { Company $name | Where-Object { $_.Who[$friend] } | ForEach-Object { $_.Who[$friend].Away } }) | Measure-Object -Maximum
        $rode = @($speed | Where-Object { $_ -gt 7.5 }).Count -eq 2
        Check 'It keeps up for 20 seconds' $(if ($rode -and $far.Count -ge 10) { $far.Maximum -le 12 }) ('at most {0:0.0} yards away, {1} looks, {2:0.0} yards a second' -f $far.Maximum, $far.Count, ($speed | Measure-Object -Maximum).Maximum)
        $down = Step 'down'
        if (!$down) { return }
        Check '/dismount brings the owner to the ground' $down.Met "$((Held 'buffs' $down.To).F.names)"
        $end = Last @(Company 'end' | Where-Object { $_.Who[$friend] })
        if ($down.Met -and $end) { Check 'and the companion' (!$end.Who[$friend].Mount) "mount $($end.Who[$friend].Mount)" }
    }
}
