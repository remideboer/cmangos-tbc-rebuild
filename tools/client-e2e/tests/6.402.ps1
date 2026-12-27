# 6.402 With full bags the kill gives no Soul Shard, and the game says so (D-62).
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester20'; Character = 'Fullbagger'; NeedsCommit = '4f9cc9ee'
    Seconds = 270
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F7 = '/cast Shadow Bolt'; F6 = '/cast [nochanneling] Drain Soul' }
    Watch = @{ log = $true; cast = $true; own = $true; bars = $true; xp = $true; deaths = $true; bag = @(6265); room = $true; enemy = $enemy; plates = $true }
    Steps = @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Turn) + @(
        # Two bolts while it comes; the curse and the drain alone take longer than this warlock lives.
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'low'; at = 85; seconds = 30; setup = 'the tiger kept its health' } }
        @{ Keys = @('2'); Every = 900; Observe = @{ name = 'curse'; cond = 'debuff'; who = 'target'; spell = 'Curse of Agony'; seconds = 20; setup = 'no Curse of Agony' } }
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'weaken'; cond = 'low'; at = 35; seconds = 60; setup = 'the tiger kept its health' } }
        @{ Keys = @('F6'); Every = 1000; Observe = @{ name = 'die'; cond = 'death'; unit = $enemy; seconds = 60; setup = 'the tiger did not die' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The same message for food, water and stones that a spell makes'
    Problem = {
        $death = First (Lines 'death' $definition.Watch.enemy); $room = if ($death) { Held 'room' ($death.At - 0.5) }
        if ($room -and [int] $room.F.free -gt 0) { "$($room.F.free) free places in the bags" }
        elseif ($death -and "$((Held 'bars' ($death.At - 0.3)).F.spell)" -ne 'Drain Soul') { 'the tiger did not die of Drain Soul' }
    }
    Judge = {
        $death = First (Lines 'death' $definition.Watch.enemy); $end = Step 'end'
        if (!$death -or !$end) { return }
        $told = First @(Lines 'error' | Where-Object { $_.At -ge $death.At - 1 -and $_.Text -match 'Inventory is full|bags? (is|are) full' })
        Check 'The game says that the bags are full' ([bool] $told) $(if ($told) { $told.Text } else { (Lines 'error' | Where-Object { $_.At -ge $death.At - 1 } | ForEach-Object Text) -join ', ' })
        $had = Held 'bag' ($death.At - 0.5); $has = Held 'bag' $end.To
        Check 'No Soul Shard comes' ([int] $has.F.i6265 -eq [int] $had.F.i6265) "$($had.F.i6265) to $($has.F.i6265)"
        Check 'The kill still gives experience' ([int] (Held 'xp' $end.To).F.now -ne [int] (Held 'xp' ($death.At - 0.5)).F.now) "$((Held 'xp' ($death.At - 0.5)).F.now) to $((Held 'xp' $end.To).F.now)"
    }
}
