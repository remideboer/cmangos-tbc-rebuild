# 6.110 Thunderfury strikes with nature damage by itself, about six times a minute, and leaves a debuff.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Proccer'; NeedsCommit = '0ebd58cd'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 180
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack' }
    Watch = @{ log = $true; marks = $true; hand = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        # Attack has no range that the client can tell. The next dummy, until a blow lands.
        @{ Keys = @('F7', 'F7', 'F9'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Proccer'; seconds = 40; setup = 'no blow on the dummy' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'minute'; cond = 'wait'; wait = 60; seconds = 63 } }
    )
    NotProven = 'The lightning on the screen', 'The jump to other enemies'
    Problem = { $hand = First (Lines 'hand'); if ($hand -and $hand.F.item -ne 19019) { 'Thunderfury is not in the hand' } }
    Judge = {
        $minute = First (Lines 'met' 'minute')
        $procs = @(Lines 'log' 'spell=Thunderfury', 'by=Proccer' | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' })
        # Chance alone gives none, or more than 14, once in 300 minutes.
        Check 'It strikes about six times a minute' $(if ($minute) { $procs.Count -ge 1 -and $procs.Count -le 14 }) "$($procs.Count) times"
        $hurt = @($procs | Where-Object { $_.Text -like 'SPELL_DAMAGE*' -and $_.F.amount -gt 0 })
        Check 'With damage of its own' $(if ($procs.Count) { [bool] $hurt.Count }) (($hurt | ForEach-Object { $_.F.amount }) -join ', ')
        Check 'The dummy has the debuff' $(if ($hurt.Count) { [bool] @(Lines 'marks' 'Thunderfury').Count }) ((Lines 'marks' | ForEach-Object { $_.F.names } | Select-Object -Unique) -join ', ')
    }
}
