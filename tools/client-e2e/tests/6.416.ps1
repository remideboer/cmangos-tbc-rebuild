# 6.416 Devotion Aura reaches the own party: the first four companions have it, the five of the second party do not.
$ten = & (Join-Path $PSScriptRoot '..\raid-of-ten.ps1')
$all = $ten.First + $ten.Second; $keys = '3', '4', '5', '6', '7', '8', '9', 'F5', 'F6'
$macros = $ten.Helpers
$look = for ($i = 0; $i -lt 9; $i++) {
    $macros[$keys[$i]] = "/target $($all[$i])"
    @{ Keys = @($keys[$i]); Every = 1500; Observe = @{ name = $all[$i]; cond = 'unit'; who = 'target'; unit = $all[$i]; seconds = 8; setup = "$($all[$i]) cannot be selected" } }
}
@{
    Account = 'tester30'; Character = 'Raidlead'; NeedsCommit = 'a3cbc70d'
    Seconds = 190
    Patience = 30
    Company = $true
    Ten = $ten
    Helpers = $macros
    Watch = @{ chat = $true; cast = $true; auras = $true; targetBuffs = $true }
    Steps = $ten.Steps + @(
        @{ Keys = @('2'); Every = 3000; Observe = @{ name = 'aura'; cond = 'buff'; who = 'player'; spell = 'Devotion Aura'; seconds = 15; setup = 'no Devotion Aura' } }
        @{ Keys = @(); Observe = @{ name = 'spread'; cond = 'wait'; wait = 5; seconds = 7 } }
    ) + $look + @(
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'Totems and spells for a party', 'The rows of the portraits; see the pictures'
    Problem = { if (Step 'end') { $there = & $definition.Ten.There 'spread'; if (!$there -or $there.Count -ne 9) { 'fewer than nine companions, see 6.415' } } }
    Judge = {
        $ten = $definition.Ten
        if (!(Step 'end')) { return }
        # The buffs of a target can come a moment after it was selected, so all that was seen of it counts.
        $seen = @($ten.First + $ten.Second | Where-Object { @(Lines 'targetbuffs' "of=$_;").Count }).Count
        $have = @($ten.First + $ten.Second | Where-Object { @(Lines 'targetbuffs' "of=$_;", 'Devotion Aura').Count })
        $without = @($ten.First | Where-Object { $_ -notin $have }); $with = @($ten.Second | Where-Object { $_ -in $have })
        Check 'The four of the first party have the aura' $(if ($seen -eq 9) { !$without.Count }) $(if ($without.Count) { "not: $($without -join ', ')" } else { '4 of 4' })
        Check 'and the five of the second party do not' $(if ($seen -eq 9) { !$with.Count }) $(if ($with.Count) { "has it: $($with -join ', ')" } else { '0 of 5' })
    }
}
