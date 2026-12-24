# 4.1 A rare enemy gives double experience: 6 for a yellow one.
& (Join-Path $PSScriptRoot '..\kill-xp.ps1') -Xp 6 -Enemy 'Blackmoss the Fetid' -Every 9000 -Who @{ Character = 'Rare' }
