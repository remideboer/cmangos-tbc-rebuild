# 6.238 Soul Link and the talents that depend on the demon.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester26'; Character = 'Linker'; NeedsCommit = '6f19d4cb'
    Seconds = 290
    Patience = 5 # the tiger is in the fight: no logout, the client is closed
    Helpers = @{ F6 = '/petpassive'; F7 = '/petfollow'; F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; auras = $true; petBuffs = $true; own = $true; pet = $true; petbar = $true; ally = 'pet'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 12500; Observe = @{ name = 'demon'; cond = 'petspell'; spell = 'Torment'; seconds = 45; setup = 'no voidwalker' } }
        @{ Keys = @('4'); Every = 2500; Observe = @{ name = 'link'; cond = 'buff'; who = 'player'; spell = 'Soul Link'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('1'); Every = 12500; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp' } }
        @{ Keys = @(); Observe = @{ name = 'without'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('2'); Every = 12500; Observe = @{ name = 'back'; cond = 'petspell'; spell = 'Torment'; seconds = 45; setup = 'no second voidwalker' } }
        # The voidwalker must not fight: then only Soul Link can take health from it.
        @{ Keys = @('F6', 'F7', '4'); Every = 2500; Observe = @{ name = 'again'; cond = 'buff'; who = 'player'; spell = 'Soul Link'; seconds = 12; setup = 'no second Soul Link' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('W:500'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = $enemy; seconds = 45; setup = 'the tiger did not attack' } }
        @{ Keys = @(); Observe = @{ name = 'share'; cond = 'blows'; by = $enemy; count = 12; seconds = 45; setup = 'fewer than 12 blows of the tiger' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 0.5; seconds = 2 } }
    )
    NotProven = 'What Master Demonologist does with each demon'
    Problem = { if (@(Lines 'ally' "by=$($definition.Watch.enemy)").Count) { 'the tiger struck the voidwalker' } else { OtherAttacker $definition.Watch.enemy } }
    Judge = {
        $enemy = $definition.Watch.enemy
        $link = Step 'link'; $look = Step 'look'; $without = Step 'without'; $share = Step 'share'; $end = Step 'end'
        if (!$link) { return }
        Check 'Soul Link is among my buffs' $link.Met "$((Held 'buffs' $link.To).F.names)"
        if (!$look) { return }
        foreach ($kind in 'buffs', 'petbuffs') {
            $names = "$((Held $kind $look.To).F.names)"
            Check "Master Demonologist and Demonic Knowledge: $(if ($kind -eq 'buffs') { 'on me' } else { 'on the voidwalker' })" (!@('Master Demonologist', 'Demonic Knowledge' | Where-Object { $_ -notin ($names -split '/') }).Count) $names
        }
        if ($without) {
            $names = "$((Held 'buffs' $without.To).F.names)" -split '/'
            Check 'With the imp Soul Link is gone, Master Demonologist not' ($names -notcontains 'Soul Link' -and $names -contains 'Master Demonologist') ($names -join '/')
        }
        if (!$share -or !$share.Met -or !$end) { return }
        $mine = @(Lines 'log' 'SWING_DAMAGE', "by=$enemy", 'to=Linker' | Where-Object { $_.At -le $end.To } | ForEach-Object { [int] $_.F.amount })
        $its = @(Lines 'ally' 'SPELL_DAMAGE;spell=Soul Link;', 'by=Linker' | Where-Object { $_.At -le $end.To } | ForEach-Object { [int] $_.F.amount })
        $me = [int] ($mine | Measure-Object -Sum).Sum; $demon = [int] ($its | Measure-Object -Sum).Sum
        # A fifth for the demon leaves four fifths for me; every blow is rounded down.
        Check 'The voidwalker takes a fifth of the damage' ($mine.Count -and $its.Count -eq $mine.Count -and $demon -le $me / 4 + 1 -and $demon -ge $me / 4 - $mine.Count) "$demon for the demon, $me for me, in $($its.Count) and $($mine.Count) blows"
        # It heals between the blows, so only the lowest point counts.
        $low = (@(Lines 'pet' | Where-Object { $_.At -ge $share.From -and $_.At -le $end.To }) | ForEach-Object { [int] $_.F.health } | Measure-Object -Minimum).Minimum
        Check 'and its health bar goes down' ($null -ne $low -and $low -lt 100) "lowest $low%"
    }
}
