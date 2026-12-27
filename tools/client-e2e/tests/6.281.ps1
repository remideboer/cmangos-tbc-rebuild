# 6.281 A rogue as companion saves five combo points for an Eviscerate.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Lifetap'; NeedsCommit = '8900e962'
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Shiv'; F7 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = 'Shiv'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Shiv'; seconds = 40; setup = 'the companion did not strike' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'burn'; cond = 'wait'; wait = 80; seconds = 82 } }
    )
    NotProven = 'The combo points themselves: the client shows only those of the player'
    Judge = {
        $burn = Step 'burn'
        if (!$burn -or !$burn.Met) { return }
        $builders = @(Lines 'ally' 'SPELL_DAMAGE;spell=Sinister Strike', 'by=Shiv').Count
        $points = 0; $counts = @()
        foreach ($blow in Lines 'ally' 'SPELL_DAMAGE', 'by=Shiv') {
            if ($blow.F.spell -in 'Sinister Strike', 'Hemorrhage', 'Shiv') { $points++ }
            if ($blow.F.spell -eq 'Eviscerate') { $counts += $points; $points = 0 }
        }
        Check 'It uses Eviscerate after its Sinister Strikes' $(if ($counts.Count) { $true } elseif ($builders -ge 8) { $false }) "$builders Sinister Strikes, $($counts.Count) Eviscerates"
        Check 'Not before five points' $(if ($counts.Count) { !@($counts | Where-Object { $_ -lt 5 }).Count }) "blows before each: $($counts -join ', ')"
    }
}
