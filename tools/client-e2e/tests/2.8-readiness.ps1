# 2.8b Readiness makes Rapid Fire ready again.
& (Join-Path $PSScriptRoot '..\cooldown-reset.ps1') -Spell 'Readiness' -Button 6 -Others @(4) -Who @{
    Account = 'tester'; Character = 'Readiness'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
}
