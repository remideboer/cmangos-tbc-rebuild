# 4.2 An elite enemy gives three times the experience: 9 for a yellow one.
& (Join-Path $PSScriptRoot '..\kill-xp.ps1') -Xp 9 -Enemy 'Hogger' -Walk -Who @{ Character = 'Elite' }
