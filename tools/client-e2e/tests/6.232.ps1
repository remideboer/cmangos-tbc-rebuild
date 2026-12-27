# 6.232 Seed of Corruption bursts among a group: the curse goes, and everybody near takes shadow damage at once.
$enemy = 'Scarlet Paladin'
@{
    Account = 'tester15'; Character = 'Seeder'; NeedsCommit = '6f19d4cb'
    Seconds = 90
    Patience = 5 # the paladins are in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; marks = $true; units = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no paladin' } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'plant'; cond = 'debuff'; who = 'target'; spell = 'Seed of Corruption'; seconds = 20; setup = 'the seed was not planted' } }
        @{ Keys = @('2'); Every = 3100; Observe = @{ name = 'burst'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Seed of Corruption'; by = 'by=Seeder'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The burst when the paladin dies first, and the look of it'
    Judge = {
        $burst = Step 'burst'
        if (!$burst) { return }
        $hits = @(Lines 'log' 'SPELL_DAMAGE;spell=Seed of Corruption', 'by=Seeder')
        $bolt = Last @(Lines 'log' 'SPELL_DAMAGE;spell=Shadow Bolt', 'by=Seeder' | Where-Object { !$hits.Count -or $_.At -le $hits[0].At + 0.2 })
        # The bolt alone is worth more than the seed can bear; one that is resisted for a part is not.
        Check 'The seed bursts after enough damage' $(if ($hits.Count) { $true } elseif ($bolt -and [int] $bolt.F.amount -gt 1100) { $false }) $(if ($bolt) { $bolt.Text } else { 'no bolt landed' })
        if ($hits.Count) {
            $wave = @($hits | Where-Object { $_.At - $hits[0].At -le 0.4 })
            $who = @($wave | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count
            Check 'Several paladins are hit at once' ($who -ge 2) "$who paladins"
            # 1110 to 1290, with a critical one half as much again and a part resisted.
            $plain = @($wave | Where-Object { $_.F.crit -eq '0' -and !$_.F.resisted -and !$_.F.absorbed } | ForEach-Object { [int] $_.F.amount })
            Check 'for about 1200 each' $(if ($plain.Count) { !@($plain | Where-Object { $_ -lt 1050 -or $_ -gt 1450 }).Count }) ($plain -join ', ')
            $end = Step 'end'
            if ($end) { Check 'The curse is gone' ((("$((Held 'marks' $end.To).F.names)") -split '/') -notcontains 'Seed of Corruption') "$((Held 'marks' $end.To).F.names)" }
        }
    }
}
