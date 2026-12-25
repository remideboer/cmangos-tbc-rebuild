# 6.98 The fight ends within a second after a kill, also when an enemy that was killed before is back nearby (D-26, reported by the owner).
# The Young Wolf is back after 3 minutes; before the repair it still hated its killer. Shadow Word: Pain kills, as a spell gave no end of the attack.
$wolf = 'Young Wolf'; $mangy = 'Mangy Wolf'
@{
    Account = 'tester11'; Character = 'Comeback'; NeedsCommit = 'd0bc6a71'
    Place = @{ map = 0; x = -9236; y = -47; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 480
    Patience = 40
    Helpers = @{ F2 = '/say .companion Sidekick'; F6 = "/target $mangy"; F7 = '/startattack'; F9 = "/target $wolf" }
    Watch = @{ log = $true; deaths = $true; combat = $true; marks = $true; guid = $true; chat = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'first'; cond = 'target'; unit = $wolf; full = 1; range = 2; seconds = 40; setup = 'no Young Wolf in range' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'pain'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 15; setup = 'no Shadow Word: Pain on the wolf' } }
        @{ Keys = @(); Observe = @{ name = 'killed'; cond = 'death'; unit = $wolf; seconds = 30; setup = 'the wolf did not die' } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F9'); Every = 3000; Observe = @{ name = 'back'; cond = 'target'; unit = $wolf; full = 1; range = 2; seconds = 230; setup = 'the wolf did not come back' } }
        @{ Keys = @('F6'); Every = 900; Observe = @{ name = 'other'; cond = 'target'; unit = $mangy; full = 1; range = 2; seconds = 40; setup = 'no Mangy Wolf in range' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'pain again'; cond = 'debuff'; who = 'target'; spell = 'Shadow Word: Pain'; seconds = 15; setup = 'no Shadow Word: Pain on the other' } }
        @{ Keys = @(); Observe = @{ name = 'other killed'; cond = 'death'; unit = $mangy; seconds = 40; setup = 'the other did not die' } }
        @{ Keys = @(); Observe = @{ name = 'calm again'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'together'; cond = 'target'; unit = $wolf; full = 1; range = 2; seconds = 30; setup = 'the Young Wolf is gone' } }
        # The companion kills with one blow. So the first spell is the player's own, or the player is never in the fight.
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'companion killed'; cond = 'death'; unit = $wolf; seconds = 40; setup = 'the companion did not kill the wolf' } }
        @{ Keys = @(); Observe = @{ name = 'calm with companion'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'An enemy that a companion killed, and that comes back', 'An elite, and a fight in a dungeon'
    Problem = {
        $other = First @(Lines 'log' 'to=Comeback' | Where-Object { $_.F.by -notin 'Comeback', 'Young Wolf', 'Mangy Wolf' -and $_.Text -match '_(DAMAGE|MISSED)' })
        if ($other) { "$($other.F.by) attacked too" }
        else {
            $first = First @(Lines 'guid' 'name=Young Wolf'); $back = First @(Lines 'met' | Where-Object Text -eq 'back')
            $now = if ($back) { Last @(Lines 'guid' 'name=Young Wolf' | Where-Object At -le ($back.At + 0.1)) }
            if ($now -and $now.F.guid -ne $first.F.guid) { 'it was another Young Wolf' }
        }
    }
    Judge = {
        $combat = @(Lines 'combat')
        $ends = { param([string] $name, $kill, [string] $foe)
            if (!$kill) { Check $name $null 'no kill'; return }
            $was = @($combat | Where-Object { $_.At -ge $kill.At - 5 -and $_.At -le $kill.At + 3 -and $_.F.on -eq 1 }).Count -or (Last @($combat | Where-Object At -le ($kill.At - 0.5))).F.on -eq 1
            $late = Last @($combat | Where-Object At -le ($kill.At + 1.2))
            $again = First @($combat | Where-Object { $_.At -gt $kill.At + 1.2 -and $_.At -le $kill.At + 3 -and $_.F.on -eq 1 })
            # The other wolf may join: then the fight goes on for a good reason.
            $joined = @(Lines 'log' "by=$foe", 'to=Comeback' | Where-Object { $_.At -ge $kill.At - 6 -and $_.At -le $kill.At + 3 }).Count
            $off = First @($combat | Where-Object { $_.At -ge $kill.At - 0.3 -and $_.F.on -eq 0 })
            Check $name $(if ($joined -or !$was) { $null } else { $late.F.on -eq 0 -and !$again }) $(
                if ($joined) { "$foe joined" } elseif (!$was) { 'it was not in the fight' } elseif ($again) { 'the fight began again' } elseif ($off) { '{0:0.0} s after the kill' -f ($off.At - $kill.At) } else { 'it goes on' }) }
        $wolves = @(Lines 'death' 'Young Wolf')
        $back = First @(Lines 'met' | Where-Object Text -eq 'back')
        & $ends 'The fight ends after the first kill' (First $wolves) 'Mangy Wolf'
        & $ends 'And after a kill beside the enemy that came back' $(if ($back) { First @(Lines 'death' 'Mangy Wolf' | Where-Object At -gt $back.At) }) 'Young Wolf'
        $together = First (Lines 'met' 'together')
        & $ends 'And after a kill together with a companion' $(if ($together) { First @($wolves | Where-Object At -gt $together.At) }) 'Mangy Wolf'
    }
}
