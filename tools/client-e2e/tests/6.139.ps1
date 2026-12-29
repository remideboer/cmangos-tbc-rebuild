# 6.139 Pick Pocket from Stealth: money, nobody notices, and the second time the pockets are empty.
$enemy = 'Defias Night Blade'
@{
    Account = 'tester11'; Character = 'Cutpurse'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -11012; y = 178; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 150
    Patience = 30
    Helpers = @{ F6 = '/cast [nostealth] Stealth'; F9 = "/target $enemy"; F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    Watch = @{ loot = $true; money = $true; auras = $true; cast = $true; enemy = $enemy; log = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; clear = 'F9'; setup = 'no Night Blade' } }
        @{ Keys = @('F6'); Every = 1700; Observe = @{ name = 'hide'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 15; setup = 'no Stealth' } }
        # Around the table that lies between them (round 28).
        @{ Route = @(@(-11011, 179), @(-11009.5, 180.5), @(-11010, 183), @(-11012.8, 183.6)); Keys = @('W:200'); Every = 900; Observe = @{ name = 'close'; cond = 'reach'; range = 2; seconds = 25; setup = 'could not reach the Night Blade' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'pick'; cond = 'loot'; seconds = 14 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'take'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'rich'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'again'; cond = 'error'; text = 'pocket'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 3 } }
    )
    NotProven = 'That the pockets fill again after ten minutes', 'An enemy that resists: here the rogue is 45 levels higher'
    Problem = {
        $pick = Step 'pick'
        if ($pick -and !@(Spans 'buffs' 'Stealth' | Where-Object { $_.From -le $pick.From -and (!$_.To -or $_.To -gt $pick.From) })) { 'no Stealth at the first try' }
    }
    Judge = {
        $pick = Step 'pick'
        $loot = @(Lines 'loot' | Where-Object { $pick -and $_.At -ge $pick.From -and $_.At -le $pick.To + 0.2 -and $_.F.n -ne 0 })
        Check 'The pockets open with something in them' $(if ($loot.Count) { $true } elseif ($timeouts -contains 'pick' -or ($pick -and $pick.Met)) { $false }) (($loot | ForEach-Object { $_.F.item }) -join ', ')
        if (!$pick) { return }
        $coins = @($loot | Where-Object { $_.F.count -eq 0 })
        $rich = Step 'rich'
        $won = if ($rich) { (Held 'money' $rich.To).F.copper - (Held 'money' $pick.From).F.copper }
        Check 'The money is in the purse' $(if ($coins.Count -and $rich) { $won -gt 0 }) "$won copper"
        $hidden = First @(Spans 'buffs' 'Stealth')
        Check 'Stealth stays' $(if ($loot.Count) { !$hidden.To }) $(if ($hidden.To) { 'gone {0:0.0} s after the first try' -f ($hidden.To - $pick.From) } else { 'to the end' })
        $fight = First @(Lines 'combat' 'on=1' | Where-Object At -gt $pick.From)
        Check 'No fight' $(if ($fight) { $false } elseif ($loot.Count) { $true }) $(if ($fight) { "at $($fight.At) s" } else { 'none' })
        $again = Step 'again'
        $twice = @(Lines 'loot' | Where-Object { $again -and $_.At -ge $again.From -and $_.F.n -ne 0 })
        # Another reason, like the distance, says nothing about the pockets.
        $other = First @(Lines 'error' | Where-Object { $again -and $_.At -ge $again.From -and $_.Text -notmatch 'pocket' })
        Check 'The second time they are empty' $(if ($twice.Count) { $false } elseif ($again -and $again.Met) { $true } elseif ($again -and !$other) { $false }) $(if ($again -and $again.Met) { (First (Lines 'error' 'pocket')).Text } else { "$($other.Text)" })
    }
}
