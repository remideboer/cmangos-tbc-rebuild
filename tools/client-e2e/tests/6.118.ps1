# 6.118 Improved Heroic Strike: 12 rage instead of 15.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester10'; Character = 'Heroics'; NeedsCommit = 'f558780f'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Spell = 'Heroic Strike'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; rage = $true; combat = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        # The dummy never strikes, so all rage comes from the own blows.
        @{ Keys = @('F7'); Every = 1300; Observe = @{ name = 'rage'; cond = 'lit'; button = 1; seconds = 40; setup = 'no rage for Heroic Strike' } }
        @{ Keys = @('1', 'F7'); Every = 900; Observe = @{ name = 'three'; cond = 'hits'; count = 3; seconds = 60; setup = 'Heroic Strike did not land three times' } }
    )
    NotProven = 'The number in the tooltip'
    Judge = {
        $costs = @(Lines 'hit' | ForEach-Object { $_.F.rage - $_.F.after })
        Check 'Heroic Strike costs 12 rage' $(if ($costs.Count) { !@($costs | Where-Object { $_ -ne 12 }).Count }) ($costs -join ', ')
    }
}
