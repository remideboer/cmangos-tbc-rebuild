# 4.2 An elite enemy gives three times the experience: 9 for a yellow one. The character waits beside the walk of Old Icebeard,
# who comes within reach about 40 seconds after the first login. Hogger will not do: he is at one of six places, chosen at the start of the world.
& (Join-Path $PSScriptRoot '..\kill-xp.ps1') -Xp 9 -Enemy 'Old Icebeard' -Who @{ Character = 'Elite' }
