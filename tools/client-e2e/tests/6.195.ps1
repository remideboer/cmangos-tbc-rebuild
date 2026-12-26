# 6.195 A Heckling Fel Sprite resists a part of most Fireballs, and nothing of Frostbolt.
$enemy = 'Heckling Fel Sprite'
@{
    Account = 'tester14'; Character = 'Kindler'; NeedsCommit = 'a0b7e1be'
    Seconds = 120
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; setup = 'no sprite in range' } }
        # A dead one makes place for the next, but the third stands out of range: so Frostbolt first, on the one that is near.
        @{ Keys = @('2', 'F9'); Every = 1600; Observe = @{ name = 'frost'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('1', 'F9'); Every = 1800; Observe = @{ name = 'fire'; cond = 'wait'; wait = 23; seconds = 26 } }
        @{ Keys = @('1', 'F9'); Every = 1800; Observe = @{ name = 'finish'; cond = 'quiet'; spare = $true; seconds = 20 } }
    )
    NotProven = 'The part that a boss resists'
    Problem = {
        $fire = @(Lines 'log' 'SPELL_DAMAGE', 'spell=Fireball', 'by=Kindler'); $frost = @(Lines 'log' 'SPELL_DAMAGE', 'spell=Frostbolt', 'by=Kindler')
        if ($fire.Count -lt 4) { "only $($fire.Count) Fireballs hit" } elseif ($frost.Count -lt 3) { "only $($frost.Count) Frostbolts hit" }
    }
    Judge = {
        $fire = @(Lines 'log' 'SPELL_DAMAGE', 'spell=Fireball', 'by=Kindler'); $frost = @(Lines 'log' 'SPELL_DAMAGE', 'spell=Frostbolt', 'by=Kindler')
        $less = @($fire | Where-Object { $_.F.resisted -gt 0 }); $cold = @($frost | Where-Object { $_.F.resisted -gt 0 })
        Check 'Most Fireballs lose a part' $(if ($fire.Count -ge 4) { $less.Count -ge $fire.Count / 2 }) "$($less.Count) of $($fire.Count)"
        # The server takes fifths, as CMaNGOS does (combat-and-threat.md).
        $odd = @($less | Where-Object { $share = 5.0 * $_.F.resisted / ($_.F.resisted + $_.F.amount); [math]::Abs($share - [math]::Round($share)) -gt 0.03 })
        Check 'In fifths' $(if ($less.Count) { !$odd.Count }) (($less | ForEach-Object { "$($_.F.resisted) of $($_.F.resisted + $_.F.amount)" }) -join ', ')
        Check 'No Frostbolt does' $(if ($frost.Count -ge 3) { !$cold.Count }) "$($cold.Count) of $($frost.Count)"
        # Their Fire Shield strikes every 3 seconds (D-42); three sprites near give three blows in that time.
        $shield = @(Lines 'log' 'spell=Fire Shield', 'to=Kindler' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        $most = ($shield | ForEach-Object { $at = $_.At; @($shield | Where-Object { $_.At -ge $at -and $_.At -lt $at + 2.5 }).Count } | Measure-Object -Maximum).Maximum
        if ($shield.Count) { Check 'Fire Shield strikes every 3 seconds' ($most -le 3) "at most $most in 2.5 seconds" }
    }
}
