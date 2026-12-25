# 6.135 Pick Lock on a box in the bags opens it; one that asks for more Lockpicking stays shut. 6.136: a clam opens by itself.
@{
    Account = 'tester11'; Character = 'Locksmith'; NeedsCommit = '260a714d'
    Place = @{ map = 0; x = -4861; y = 743.5; radius = 6; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 170
    Patience = 30
    Helpers = @{ F2 = '/use Sturdy Junkbox'; F3 = "/cast Pick Lock`n/use Sturdy Junkbox"; F4 = "/cast Pick Lock`n/use Reinforced Steel Lockbox"
        F6 = '/use Big-mouth Clam'; F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    # Sturdy Junkbox, Reinforced Steel Lockbox, Big-mouth Clam, Zesty Clam Meat.
    Watch = @{ loot = $true; money = $true; cast = $true; bag = @(16884, 4638, 7973, 7974) }
    Steps = @(
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'locked'; cond = 'error'; seconds = 30; setup = 'the client says nothing about the lock' } }
        # Picking a lock takes 5 seconds.
        @{ Keys = @('F3'); Every = 8000; Observe = @{ name = 'pick'; cond = 'loot'; seconds = 26 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'empty'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'gone'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 8000; Observe = @{ name = 'steel'; cond = 'error'; seconds = 18 } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F6'); Every = 3000; Observe = @{ name = 'clam'; cond = 'loot'; seconds = 12 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'eat'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'A click with the mouse: the test uses /use, which does the same', 'The door of 6.134'
    Problem = {
        $bag = First (Lines 'bag')
        if ($bag -and ($bag.F.i16884 -ne 1 -or $bag.F.i4638 -ne 1 -or $bag.F.i7973 -lt 1)) { 'a box or the clam is not in the bags; a new start of the world brings them back' }
    }
    Judge = {
        $inside = { param([string] $step) $s = Step $step; if ($s) { @(Lines 'loot' | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.2 -and $_.F.n -ne 0 }) } }
        $bag = { param([string] $step) $s = Step $step; if ($s) { (Held 'bag' ($s.To + 0.1)).F } }
        Check 'A locked box does not open' $(if (Step 'locked') { !@(& $inside 'locked').Count }) $((First (Lines 'error')).Text)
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
        $end = & $bag 'end'
        Check 'The clam has Zesty Clam Meat' $(if ($end) { $end.i7974 -ge 1 } elseif ($timeouts -contains 'clam') { $false }) "$($end.i7974)"
        Check 'The clam is gone' $(if ($end) { $end.i7973 -eq 0 }) "$($end.i7973) left"
    }
}
