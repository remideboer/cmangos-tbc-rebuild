# 6.249 A tiger that dies of Drain Soul gives experience, a Soul Shard and, with the talent, 15 percent of the mana.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '6f19d4cb'
    Seconds = 170
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; rage = $true; bars = $true; xp = $true; deaths = $true; bag = @(6265); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('W:300', '5'); Every = 900; Observe = @{ name = 'curse'; cond = 'debuff'; who = 'target'; spell = 'Curse of Agony'; seconds = 30; setup = 'no Curse of Agony' } }
        @{ Keys = @('7'); Every = 3000; Observe = @{ name = 'die'; cond = 'death'; unit = $enemy; seconds = 100; setup = 'the tiger did not die' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That the body can be looted'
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
