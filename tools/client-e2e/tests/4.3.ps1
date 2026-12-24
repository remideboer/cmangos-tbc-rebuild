# 4.3 An ordinary yellow enemy gives 3 experience. The spawns are Runts or Outrunners, both yellow for level 10.
& (Join-Path $PSScriptRoot '..\kill-xp.ps1') -Xp 3 -Starts 'Riverpaw' -Walk -Who @{ Character = 'Ordinary' }
