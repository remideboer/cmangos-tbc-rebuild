# 4.1 A rare enemy gives double experience: 6 for a yellow one. 6.149: the companion goes to it around the hill, without an order.
& (Join-Path $PSScriptRoot '..\kill-xp.ps1') -Xp 6 -Enemy 'Blackmoss the Fetid' -Every 9000 -Assist 'Helper' -Who @{ Character = 'Rare' }
