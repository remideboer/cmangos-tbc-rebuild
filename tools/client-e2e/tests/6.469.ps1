# 6.469 An enemy five levels higher crushes a companion, and the companion hits it with glancing blows.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester29'; Character = 'Minder'; NeedsCommit = 'acf62802'
    Seconds = 130
    Casts = $false # the companion fights
    Patience = 5 # the lion can still be fighting: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Punchbag'; F5 = '/target Punchbag'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ chat = $true; ally = 'Punchbag'; enemy = $enemy; own = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'bitten'; cond = 'ally'; kind = 'SWING_DAMAGE'; by = "by=$enemy"; seconds = 30; setup = 'the lion did not bite the companion' } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Punchbag'; seconds = 10; setup = 'the companion was not selected' } }
        # Nobody heals: the lion turned on the priest and killed her (round 26).
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 62; seconds = 65 } }
    )
    NotProven = 'The word "Crushing" in the combat log window: the add-on reads the event behind it'
    Judge = {
        $enemy = 'Hulking Mountain Lion'
        if (!(Step 'fight')) { return }
        $swings = { param($by, $to) @(Lines 'ally' 'SWING_DAMAGE', "by=$by", "to=$to" | Where-Object { $_.F.amount -gt 0 }) }
        $mean = { param($some) ($some | ForEach-Object { [int] $_.F.amount } | Measure-Object -Average).Average }
        $bites = @(& $swings $enemy 'Punchbag')
        $crushed = @($bites | Where-Object { $_.F.crushing -eq 1 }); $plain = @($bites | Where-Object { $_.F.crushing -ne 1 -and $_.F.crit -ne 1 })
        # 35 of 100 at five levels: 2 for every point of skill, less 15. Of twenty there are at least two, 998 times in a thousand.
        Check 'Many blows of the lion on the companion are crushing' $(if ($bites.Count -ge 20 -or $crushed.Count -ge 2) { $crushed.Count -ge 2 }) "$($crushed.Count) of $($bites.Count)"
        $ratio = if ($crushed.Count -ge 3 -and $plain.Count -ge 3) { (& $mean $crushed) / (& $mean $plain) }
        Check 'and do about one and a half times the damage' $(if ($ratio) { $ratio -ge 1.2 -and $ratio -le 1.8 }) ('{0:0.00} times, {1} against {2} blows' -f $ratio, $crushed.Count, $plain.Count)
        $blows = @(& $swings 'Punchbag' $enemy)
        $glanced = @($blows | Where-Object { $_.F.glancing -eq 1 }); $full = @($blows | Where-Object { $_.F.glancing -ne 1 -and $_.F.crit -ne 1 })
        Check 'Many blows of the companion on the lion are glancing' $(if ($blows.Count -ge 10) { $glanced.Count -ge 2 }) "$($glanced.Count) of $($blows.Count)"
        $less = if ($glanced.Count -ge 3 -and $full.Count -ge 3) { (& $mean $glanced) / (& $mean $full) }
        Check 'and do less damage' $(if ($less) { $less -lt 0.95 }) ('{0:0.00} times, {1} against {2} blows' -f $less, $glanced.Count, $full.Count)
    }
}
