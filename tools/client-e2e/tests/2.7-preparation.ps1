# 2.7b Preparation makes Sprint and Evasion ready again.
& (Join-Path $PSScriptRoot '..\cooldown-reset.ps1') -Spell 'Preparation' -Button 4 -Others 5, 6 -Who @{
    Account = 'tester'; Character = 'Shiv'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
}
