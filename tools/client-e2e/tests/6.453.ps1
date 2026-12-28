# 6.453 A companion that rides gets off to fight, while its owner stays on the donkey, and gets on again after the fight.
$friend = 'Outrider'; $enemy = 'Defias Cutpurse'
@{
    Account = 'tester23'; Character = 'Wayfarer'; NeedsCommit = '76ccf6bc'
    Seconds = 170
    Patience = 30
    Company = $true
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = "/target $enemy" }
    Watch = @{ auras = $true; cast = $true; chat = $true; log = $true; ally = $friend; deaths = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 35; setup = 'companion was not summoned' } }
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 30; setup = 'no donkey, see 6.430' } }
        @{ Keys = @(); Observe = @{ name = 'sit'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 25; clear = 'F9'; setup = "no $enemy" } }
        # Short steps until the thief comes by itself and strikes one of the two.
        @{ Keys = @('W:300'); Every = 2000; Observe = @{ name = 'near'; cond = 'foul'; by = $enemy; seconds = 40; setup = 'the thief attacked nobody' } }
        @{ Keys = @(); Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 9; seconds = 11 } }
    )
    NotProven = 'The donkey under the companion: the world says so, see the pictures'
    Problem = {
        $sit = Last @(Company 'sit' | Where-Object { $_.Who['Outrider'] })
        if ((Step 'near') -and (!$sit -or !$sit.Who['Outrider'].Mount)) { 'the companion did not ride before the fight, see 6.452' }
    }
    Judge = {
        $friend = 'Outrider'; $enemy = 'Defias Cutpurse'
        $kill = Step 'kill'
        if (!$kill) { return }
        $fight = @(@(Company 'near') + @(Company 'kill') | Where-Object { $_.Who[$friend] -and $_.Who[$friend].Fight })
        $foot = @($fight | Where-Object { !$_.Who[$friend].Mount }).Count
        Check 'The companion gets off to fight' $(if ($fight.Count) { [bool] $foot }) "$($fight.Count) looks in the fight, $foot on foot"
        $blows = @(Lines 'ally' "by=$friend;", "to=$enemy").Count
        Check 'and strikes the enemy' ([bool] $blows) "$blows blows"
        $names = "$((Held 'buffs' $kill.To).F.names)"
        # A blow in the back can throw the rider off (6.406); that is not what this is about.
        Check 'The owner stays on the donkey' $(if ($names -match 'Travel Donkey') { $true } elseif (!@(Lines 'debuffs' 'Dazed').Count) { $false }) $names
        Check 'The thief dies' $kill.Met ''
        $after = @(Company 'after' | Where-Object { $_.Who[$friend] })
        if ($kill.Met -and $after.Count -gt 8 -and $names -match 'Travel Donkey') {
            Check 'After the fight the companion rides again' ([bool] $after[-1].Who[$friend].Mount) "mount $($after[-1].Who[$friend].Mount)"
        }
    }
}
