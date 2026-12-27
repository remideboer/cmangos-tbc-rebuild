# 6.291 A rogue as companion interrupts a spell with Kick, and only then.
$enemy = 'Defias Rogue Wizard'
@{
    Account = 'tester4'; Character = 'Keepaway'; NeedsCommit = '8900e962'
    Seconds = 150
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Kicker'; F7 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; ally = 'Kicker'; enemyCast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9', 'W:200'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 40; clear = 'F9'; setup = 'no whole wizard' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'kick'; cond = 'ally'; kind = 'spell=Kick'; by = 'by=Kicker'; seconds = 40 } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'rest'; cond = 'over'; seconds = 40 } }
    )
    NotProven = 'How long the wizard cannot cast'
    Judge = {
        if (!(Step 'kick')) { return }
        $kicks = @(Lines 'ally' 'spell=Kick', 'by=Kicker')
        $casts = @(Lines 'enemycast' | Where-Object { $_.F.spell -ne 'none' }).Count
        Check 'It uses Kick' $(if ($kicks.Count) { $true } elseif ($casts -ge 2) { $false }) "$($kicks.Count) times, $casts casts of the wizard"
        if (!$kicks.Count) { return }
        # The cast bar can be gone in the same moment, so the last 0.4 s count.
        $seen = @(foreach ($kick in $kicks) {
            $during = @(Lines 'enemycast' | Where-Object { $_.At -le $kick.At -and $_.At -ge $kick.At - 0.4 }) + (Held 'enemycast' ($kick.At - 0.4))
            [bool] @($during | Where-Object { $_ -and $_.F.spell -ne 'none' }).Count
        })
        Check 'Only while the wizard casts' ($seen -notcontains $false) "$(@($seen | Where-Object { $_ }).Count) of $($seen.Count)"
        $landed = @($kicks | Where-Object { $_.Text -match '^SPELL_DAMAGE' })
        $bars = @(foreach ($kick in $landed) { "$((Held 'enemycast' ($kick.At + 0.4)).F.spell)" })
        Check 'The cast bar of the wizard stops' $(if ($bars.Count) { !@($bars | Where-Object { $_ -ne 'none' }).Count }) ($bars -join ', ')
    }
}
