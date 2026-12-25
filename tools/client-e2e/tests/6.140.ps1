# 6.140 Disenchant makes dust of a knife and refuses a plain one. 6.141: Prospecting takes five ores, and refuses two, and a hard ore.
@{
    Account = 'tester11'; Character = 'Artisan'; NeedsCommit = '260a714d'
    Seconds = 200
    Patience = 30
    Helpers = @{ F2 = "/cast Disenchant`n/use Sharp Bowie Knife"; F3 = "/cast Disenchant`n/use Skinning Knife"; F4 = "/cast Prospecting`n/use Fel Iron Ore"
        F6 = "/cast Prospecting`n/use Adamantite Ore"; F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    # Sharp Bowie Knife, Skinning Knife, Fel Iron Ore, Adamantite Ore.
    Watch = @{ loot = $true; cast = $true; bag = @(25110, 7005, 23424, 23425) }
    Steps = @(
        # Each takes 3 seconds.
        @{ Keys = @('F2'); Every = 6000; Observe = @{ name = 'knife'; cond = 'loot'; seconds = 40 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'dust'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'knife gone'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F3'); Every = 6000; Observe = @{ name = 'plain knife'; cond = 'error'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 6000; Observe = @{ name = 'ore'; cond = 'loot'; seconds = 20 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'gems'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'five less'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 6000; Observe = @{ name = 'ore again'; cond = 'loot'; seconds = 20 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'more gems'; cond = 'closed'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'ten less'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F4'); Every = 6000; Observe = @{ name = 'two ores'; cond = 'error'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'calm again'; cond = 'wait'; wait = 1.7; seconds = 4 } }
        @{ Keys = @('F6'); Every = 6000; Observe = @{ name = 'hard ore'; cond = 'error'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'A click with the mouse: the test uses /use, which does the same', 'Which dust and gems, and how often: only the names'
    Problem = {
        $bag = First (Lines 'bag')
        if ($bag -and ($bag.F.i25110 -ne 1 -or $bag.F.i7005 -ne 1 -or $bag.F.i23424 -ne 12 -or $bag.F.i23425 -lt 5)) { 'a knife or ore is not in the bags; a new start of the world brings them back' }
    }
    Judge = {
        $inside = { param([string] $step) $s = Step $step; if ($s) { @(Lines 'loot' | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.2 -and $_.F.n -ne 0 }) } }
        $bag = { param([string] $step) $s = Step $step; if ($s) { (Held 'bag' ($s.To + 0.1)).F } }
        $opens = { param([string] $name, [string] $step) $all = @(& $inside $step)
            Check $name $(if ($all.Count) { $true } elseif ($timeouts -contains $step) { $false }) (($all | ForEach-Object { "$($_.F.count) x $($_.F.item)" }) -join ', ') }
        # No window, nothing taken, and a word about it; being busy is another reason.
        $refuses = { param([string] $name, [string] $step, [string] $item, [int] $count)
            $s = Step $step; if (!$s) { Check $name $null 'not tried'; return }
            $no = First @(Lines 'error' | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.1 })
            $left = (Last @(Lines 'bag')).F[$item]
            Check $name $(if (@(& $inside $step).Count -or $left -ne $count) { $false } elseif ($no) { if ($no.Text -notmatch 'ready|progress|busy') { $true } } elseif ($timeouts -contains $step) { $false }) "$($no.Text)" }
        & $opens 'Disenchant opens a window with something in it' 'knife'
        $gone = & $bag 'knife gone'
        Check 'The knife is gone' $(if ($gone) { $gone.i25110 -eq 0 }) "$($gone.i25110) left"
        & $refuses 'A plain knife cannot be disenchanted' 'plain knife' 'i7005' 1
        & $opens 'Prospecting opens a window with something in it' 'ore'
        $five = & $bag 'five less'; $ten = & $bag 'ten less'
        Check 'It takes five ores each time' $(if ($five -and $ten) { $five.i23424 -eq 7 -and $ten.i23424 -eq 2 } elseif ($five -and $five.i23424 -ne 7) { $false }) "12, $($five.i23424), $($ten.i23424)"
        & $refuses 'Two ores are not enough' 'two ores' 'i23424' 2
        & $refuses 'Adamantite asks for more jewelcrafting' 'hard ore' 'i23425' 5
    }
}
