# 6.223 Searing Totem shoots at the enemy, Magma Totem burns what stands near it, and a kill of the totem counts for the shaman.
# It stands still, 24 yards straight ahead of the shaman, and nothing else is near.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester20'; Character = 'Emberhorn'; NeedsCommit = '6f19d4cb'
    Seconds = 330
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F7 = '/cast Lightning Bolt' }
    Watch = @{ log = $true; cast = $true; own = $true; totems = $true; xp = $true; deaths = $true; ally = @('Searing Totem III', 'Magma Totem II'); enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 40; clear = 'F9'; setup = "no $enemy" } }
        # Without blows of the shaman the enemy goes for the totem, which dies of one bite, and the shaman does not live long enough (run 20261227-190035).
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'pull'; cond = 'low'; at = 35; seconds = 45; setup = 'the lion kept its health' } }
        @{ Keys = @('3'); Every = 45000; Observe = @{ name = 'searing'; cond = 'ally'; kind = 'SPELL_'; by = 'by=Searing Totem III'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'shoots'; cond = 'wait'; wait = 7.5; seconds = 9 } }
        # Fire takes the place of fire. The totem lasts twenty seconds. The shaman does not strike.
        @{ Keys = @('6'); Every = 21500; Observe = @{ name = 'magma'; cond = 'ally'; kind = 'SPELL_'; by = 'by=Magma Totem II'; seconds = 25 } }
        @{ Keys = @('6'); Every = 21500; Observe = @{ name = 'die'; cond = 'death'; unit = $enemy; seconds = 110; setup = 'the lion did not die' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That Magma Totem burns more than one enemy at a time'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        # The time between the hits of one totem.
        $pace = { param($name, $from, $to) $hits = @(Lines 'ally' 'SPELL_', "by=$name" | Where-Object { $_.At -ge $from -and $_.At -le $to }); @(for ($i = 1; $i -lt $hits.Count; $i++) { [math]::Round($hits[$i].At - $hits[$i - 1].At, 1) }) }
        $sear = Step 'searing'; $shoots = Step 'shoots'; $magma = Step 'magma'; $die = Step 'die'; $end = Step 'end'
        if (!$sear) { return }
        Check 'Searing Totem shoots at the lion' $sear.Met "$((First @(Lines 'ally' 'by=Searing Totem III')).Text)"
        if ($shoots) {
            $gaps = & $pace 'Searing Totem III' $sear.From $shoots.To
            Check 'again every few seconds' ($gaps.Count -ge 3 -and !@($gaps | Where-Object { $_ -lt 1.5 -or $_ -gt 4 }).Count) "seconds between them: $($gaps -join ', ')"
        }
        if ($magma) { Check 'Magma Totem burns the lion beside it' $magma.Met "$((First @(Lines 'ally' 'by=Magma Totem II')).Text)" }
        if ($die) {
            # A new totem begins again.
            $gaps = & $pace 'Magma Totem II' $magma.From ([math]::Min($die.To, $magma.From + 19))
            Check 'every two seconds' $(if ($gaps.Count -ge 3) { !@($gaps | Where-Object { $_ -lt 1.5 -or $_ -gt 2.6 }).Count }) "seconds between them: $($gaps -join ', ')"
        }
        $death = First (Lines 'death' $definition.Watch.enemy)
        if (!$death -or !$end) { return }
        $last = Last @(Lines 'ally' '_DAMAGE' | Where-Object { $_.F.to -eq $definition.Watch.enemy -and $_.At -le $death.At + 0.2 })
        $own = @(Lines 'log' 'by=Emberhorn', '_DAMAGE' | Where-Object { $_.At -gt $death.At - 1.5 }).Count
        $had = (Held 'xp' ($death.At - 0.5)).F.now; $has = (Held 'xp' $end.To).F.now
        # From level 40 to 59 an enemy is gray at a fifth and one level below the character. This lion is of level 33.
        $level = [int] (Held 'xp' $end.To).F.level; $gray = 33 -le $level - [math]::Floor($level / 5) - 1
        Check 'The kill of a totem gives experience' $(if ($gray) { $null } elseif ($last -and $last.At -gt $death.At - 1 -and !$own) { [int] $has -ne [int] $had }) $(if ($gray) { "the lion is gray for level $level" } else { "$had to $has, last hit: $($last.Text)" })
    }
}
