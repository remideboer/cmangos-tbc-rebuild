# 6.322 Scorch (Rank 4) does not do the same damage every time, and stays within what the client data says.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '5086d4cc'
    Seconds = 250
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; markStacks = 'Fire Vulnerability'; cast = $true; enemy = $enemy }
    Steps = @(
        # Twenty times Scorch, after a test that can have spent the mana.
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'rested'; mana = 1500; seconds = 120; setup = 'too little mana' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # Every Scorch makes the next one stronger, until five.
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'five'; cond = 'stacks'; who = 'target'; spell = 'Fire Vulnerability'; count = 5; seconds = 40; setup = 'Fire Vulnerability does not grow to five' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'burn'; cond = 'wait'; wait = 26; seconds = 28 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Other spells'
    Judge = {
        $five = Step 'five'; $burn = Step 'burn'
        if (!$burn) { return }
        $all = @(Lines 'log' 'SPELL_DAMAGE;spell=Scorch', 'by=Igniter' | Where-Object { !$_.F.crit -and $_.At -gt $five.To + 0.2 -and $_.At -le $burn.To + 0.5 -and (Held 'markstacks' ($_.At - 0.05)).F.now -eq 5 } | ForEach-Object { $_.F.amount + $_.F.resisted })
        $told = $all -join ', '
        # 133 to 159, 1.5 more for each of the four levels up to 44, and 15 percent for the vulnerability: 139 to 165 becomes 159 to 190.
        Check 'Every Scorch is within 159 and 190' $(if ($all.Count -ge 6) { !@($all | Where-Object { $_ -lt 159 -or $_ -gt 190 }).Count }) $told
        Check 'They differ' $(if ($all.Count -ge 6) { @($all | Select-Object -Unique).Count -ge 3 }) $told
    }
}
