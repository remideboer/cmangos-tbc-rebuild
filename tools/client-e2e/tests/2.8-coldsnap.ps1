# 2.8a Cold Snap makes Frost Nova and Icy Veins ready again.
& (Join-Path $PSScriptRoot '..\cooldown-reset.ps1') -Spell 'Cold Snap' -Button 5 -Others 2, 4 -Who @{
    Account = 'tester'; Character = 'Coldsnap'
}
