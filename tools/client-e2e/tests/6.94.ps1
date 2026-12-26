# 6.94 Spell crit of 8% in the character window, and a critical spell does one and a half times the damage.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Spellhaste'; NeedsCommit = '35d96bd4'
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    # The first rank costs little mana, so that there are enough spells.
    Helpers = @{ F9 = '/targetenemy'; F8 = '/cast Fireball(Rank 1)' }
    Watch = @{ log = $true; cast = $true; sheet = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'fire'; cond = 'wait'; wait = 120; seconds = 123 } }
    )
    NotProven = 'That one in twelve is critical: that takes hundreds of spells'
    Problem = { $all = @(Lines 'log' 'SPELL_DAMAGE', 'by=Spellhaste').Count; if ($all -lt 20) { "only $all spells hit" } }
    Judge = {
        $sheet = Last (Lines 'sheet')
        Check 'About 8% in the character window' $(if ($sheet) { $sheet.F.firecrit -ge 700 -and $sheet.F.firecrit -le 950 }) "$($sheet.F.firecrit / 100)%"
        $hits = @(Lines 'log' 'SPELL_DAMAGE;spell=Fireball;', 'by=Spellhaste' | Where-Object { !$_.F.resisted })
        $plain = @($hits | Where-Object { $_.F.crit -eq 0 } | ForEach-Object { $_.F.amount }) | Measure-Object -Average -Minimum -Maximum
        $crits = @($hits | Where-Object { $_.F.crit -eq 1 } | ForEach-Object { $_.F.amount })
        # The damage itself differs from spell to spell, so every critical one has room for that.
        $odd = @($crits | Where-Object { $_ -lt 1.5 * $plain.Minimum - 2 -or $_ -gt 1.5 * $plain.Maximum + 2 })
        Check 'A critical spell does 1.5 times the damage' $(if ($crits.Count -and $plain.Count -ge 10) { !$odd.Count }) "$($crits -join ', ') against $($plain.Minimum) to $($plain.Maximum)"
        Check 'Not more than now and then' ($crits.Count -le 0.3 * $hits.Count) "$($crits.Count) of $($hits.Count)"
    }
}
