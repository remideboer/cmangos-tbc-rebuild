# 6.135 Pick Lock on a box in the bags opens it; one that asks for more Lockpicking stays shut.
@{
    Account = 'tester11'; Character = 'Locksmith'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -4861; y = 743.5; radius = 6; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 30
    Helpers = @{ F2 = '/use Sturdy Junkbox'; F3 = "/cast Pick Lock`n/use item:16884"; F4 = "/cast Pick Lock`n/use item:4638"
        F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    # Sturdy Junkbox, Reinforced Steel Lockbox, Thieves' Tools.
    Watch = @{ loot = $true; money = $true; cast = $true; bag = @(16884, 4638, 5060) }
    Steps = @(
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'locked'; cond = 'error'; text = 'Item is locked.'; seconds = 30; setup = 'the client says nothing about the lock' } }
        # Picking a lock takes 5 seconds.
        @{ Keys = @('F3'); Every = 8000; Observe = @{ name = 'pick'; cond = 'loot'; seconds = 26 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'empty'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 8000; Observe = @{ name = 'steel'; cond = 'error'; seconds = 18 } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'A click with the mouse: the test uses /use, which does the same', 'The door of 6.134'
    Problem = {
        $bag = First (Lines 'bag')
        if ($bag -and ($bag.F.i16884 -ne 1 -or $bag.F.i4638 -ne 1)) { 'a box is not in the bags; a new start of the world brings them back' }
        elseif ($bag -and !$bag.F.i5060) { 'no Thieves'' Tools in the bags' }
    }
    Judge = {
        $inside = { param([string] $step) $s = Step $step; if ($s) { @(Lines 'loot' | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.2 -and $_.F.n -ne 0 }) } }
        $bag = { param([string] $step) $s = Step $step; if ($s) { (Held 'bag' ($s.To + 0.1)).F } }
        Check 'A locked box does not open' $(if (Step 'locked') { !@(& $inside 'locked').Count }) $(if (Step 'locked') { 'Item is locked.' })
        $silver = @(& $inside 'pick' | Where-Object { $_.F.count -eq 0 })
        Check 'Pick Lock opens it, with money inside' $(if (@(& $inside 'pick').Count) { $silver.Count -ge 1 } elseif ($timeouts -contains 'pick') { $false }) (@(& $inside 'pick' | ForEach-Object { $_.F.item }) -join ', ')
        $before = First (Lines 'money'); $after = & $bag 'gone'
        $money = if (Step 'gone') { (Held 'money' (Step 'gone').To).F.copper - $before.F.copper }
        Check 'The money is in the purse' $(if ($silver.Count -and $null -ne $money) { $money -gt 0 }) "$money copper"
        Check 'The empty box is gone' $(if ($silver.Count -and $after) { $after.i16884 -eq 0 }) "$($after.i16884) left"
        $steel = Step 'steel'
        $no = if ($steel) { First @(Lines 'error' | Where-Object { $_.At -ge $steel.From -and $_.At -le $steel.To + 0.1 }) }
        $busy = $no -and $no.Text -match 'ready|progress|busy'
        Check 'The Reinforced Steel Lockbox refuses' $(if (@(& $inside 'steel').Count) { $false } elseif ($no -and !$busy) { (& $bag 'calm').i4638 -eq 1 } elseif ($timeouts -contains 'steel') { $false }) "$($no.Text)"
    }
}
