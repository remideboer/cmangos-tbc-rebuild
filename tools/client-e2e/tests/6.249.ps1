# 6.249 A lion that dies of Drain Soul gives experience, a Soul Shard and, with the talent, 15 percent of the mana.
# It stands still, 24 yards straight ahead of the warlock, and nothing else is near.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester24'; Character = 'Drainer'; NeedsCommit = '6f19d4cb'
    Seconds = 270
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F7 = '/cast Shadow Bolt'; F6 = "/stopcasting [nochanneling]`n/cast [nochanneling] Drain Soul" }
    Watch = @{ log = $true; cast = $true; own = $true; rage = $true; bars = $true; xp = $true; deaths = $true; bag = @(6265); room = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 40; clear = 'F9'; setup = "no $enemy" } }
        # A bolt while it stands far away: on 27 December the warlock died with the enemy at one percent.
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'low'; at = 85; seconds = 30; setup = 'the lion kept its health' } }
        @{ Keys = @('2'); Every = 900; Observe = @{ name = 'curse'; cond = 'debuff'; who = 'target'; spell = 'Curse of Agony'; seconds = 30; setup = 'no Curse of Agony' } }
        # The curse and the drain alone take longer than this warlock lives. A Shadow Bolt takes less than 21 percent, so it cannot kill here.
        @{ Keys = @('F7'); Every = 1000; Observe = @{ name = 'weaken'; cond = 'low'; at = 21; seconds = 60; setup = 'the lion kept its health' } }
        # A second press during the channel breaks it off before it does damage. A bolt that is already on its way could kill the lion: it is stopped.
        @{ Keys = @('F6'); Every = 1000; Observe = @{ name = 'die'; cond = 'death'; unit = $enemy; seconds = 100; setup = 'the lion did not die' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That the body can be looted'
    Problem = {
        $death = First (Lines 'death' $definition.Watch.enemy); $room = if ($death) { Held 'room' ($death.At - 0.5) }
        if ($room -and $room.F.free -eq 0) { 'no room for a Soul Shard in the bags' }
    }
    Judge = {
        $enemy = $definition.Watch.enemy
        $death = First (Lines 'death' $enemy); $end = Step 'end'
        if (!$death -or !$end) { return }
        $bar = Held 'bars' ($death.At - 0.3)
        $drains = "$($bar.F.spell)" -eq 'Drain Soul'
        $had = Held 'xp' ($death.At - 0.5); $has = Held 'xp' $end.To
        Check 'It gives experience' ([int] $has.F.now -ne [int] $had.F.now) "$($had.F.now) to $($has.F.now)"
        if (!$drains) { Check 'It dies while its soul is drained' $null "$($bar.Text)"; return }
        $shards = Held 'bag' ($death.At - 0.5); $more = Held 'bag' $end.To
        Check 'A Soul Shard comes' ([int] $more.F.i6265 -gt [int] $shards.F.i6265) "$($shards.F.i6265) to $($more.F.i6265)"
        $jump = 0; $last = Held 'rage' ($death.At - 0.7)
        foreach ($line in @(Lines 'rage' | Where-Object { $_.At -gt $death.At - 0.7 -and $_.At -le $end.To })) { $jump = [math]::Max($jump, [int] $line.F.now - [int] $last.F.now); $last = $line }
        # A fifteenth part of the mana of this warlock is far more than what comes back by itself in one moment.
        Check 'and mana' ($jump -ge 100) "$jump at once"
    }
}
