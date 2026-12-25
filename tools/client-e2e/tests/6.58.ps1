# 6.58 and 6.59 In Stealth beside an enemy nothing happens, without Stealth it attacks, and Vanish ends that fight for good.
# 6.121 The cooldown of Stealth begins when it ends.
$enemy = 'Plaguehound Runt'
@{
    Account = 'tester7'; Character = 'Vanisher'; NeedsCommit = 'aec49411'
    Place = @{ map = 0; x = 1544.5; y = -3935.1; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 370
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F6 = '/cancelaura Stealth' }
    Watch = @{ log = $true; cast = $true; combat = $true; own = $true; auras = $true; near = $true; plates = $true; cooldowns = @(2); enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'stealth'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 30; setup = 'no Stealth' } }
        @{ Keys = @(); Observe = @{ name = 'long'; cond = 'wait'; wait = 11; seconds = 13 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'off'; cond = 'faded'; who = 'player'; spell = 'Stealth'; seconds = 10; setup = 'Stealth could not be put off' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'again'; cond = 'buff'; who = 'player'; spell = 'Stealth'; seconds = 25 } }
    ) + @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Far) + @(
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'wait'; wait = 10; seconds = 13 } }
        @{ Keys = @('F6'); Every = 1500; Observe = @{ name = 'seen'; cond = 'log'; kind = ''; by = "by=$enemy"; to = 'to=Vanisher'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'vanish'; cond = 'cast'; spell = 'Vanish'; seconds = 15; setup = 'Vanish was not used' } }
        @{ Keys = @(); Observe = @{ name = 'safe'; cond = 'wait'; wait = 12; seconds = 15 } }
    )
    NotProven = 'That the Runt walks back to its place: an add-on cannot read where a creature is', 'An enemy of the own level or higher, which sees better',
        'That the character looks transparent; see the pictures'
    Problem = {
        $beside = First (Lines 'step' 'beside'); $seen = First (Lines 'step' 'seen')
        $off = @(Lines 'near' 'ten=0' | Where-Object { $beside -and $seen -and $_.At -gt $beside.At -and $_.At -lt $seen.At })
        $other = OtherAttacker 'Plaguehound Runt'
        if ($other) { $other } elseif ($off.Count -and !@(Lines 'near' 'ten=1' | Where-Object { $_.At -ge $beside.At -and $_.At -lt $seen.At }).Count) { 'the Runt walked away' }
    }
    Judge = {
        $blows = @(Lines 'log' 'by=Plaguehound Runt', 'to=Vanisher')
        $combat = @(Lines 'combat')
        $beside = First (Lines 'met' 'beside'); $seen = First (Lines 'step' 'seen')
        # 6.121, before the walk to the enemy.
        $first = Carried 'buffs' 'Stealth'
        if ($first -and $first.To) {
            $waits = @(Lines 'cooldown2' | Where-Object { $_.F.tenths -gt 16 })
            $soon = First @($waits | Where-Object { $_.At -ge $first.From -and $_.At -lt $first.To - 0.3 })
            $wait = First @($waits | Where-Object { $_.At -ge $first.To - 0.3 -and $_.At -le $first.To + 1.5 })
            Check '6.121 The cooldown of Stealth begins as it ends' $(if ($soon) { $false } elseif ($wait) { $true } elseif ($finished.At -gt $first.To + 2) { $false }) $(if ($soon) { "it runs at $($soon.At) s, in Stealth" } elseif ($wait) { '{0:0.0} s, {1:0.0} s after the end' -f ($wait.F.tenths / 10), ($wait.At - $first.To) } else { 'no cooldown' })
            $again = First @(Lines 'buffs' | Where-Object { $_.At -gt $first.To + 0.3 -and ($_.F.names -split '/') -contains 'Stealth' })
            Check '6.121 After it Stealth works again' $(if ($again -and $wait) { $again.At - $first.To -ge $wait.F.tenths / 10 - 1 } elseif ($timeouts -contains 'again') { $false }) $(if ($again) { '{0:0.0} s later' -f ($again.At - $first.To) } else { 'not' })
        }
        # The Stealth in which it stands beside the enemy.
        $hidden = if ($beside) {
            $last = Last @(Lines 'buffs' | Where-Object At -le $beside.At)
            $off = First @(Lines 'buffs' | Where-Object { $_.At -gt $beside.At -and ($_.F.names -split '/') -notcontains 'Stealth' })
            if ($last -and ($last.F.names -split '/') -contains 'Stealth') { [pscustomobject]@{ To = $(if ($off) { $off.At }) } }
        }
        $until = if ($seen) { $seen.At } elseif ($finished) { $finished.At }
        $early = First @(@($blows | Where-Object { $_.At -lt $until }) + @($combat | Where-Object { $_.F.on -eq 1 -and $_.At -lt $until }) | Sort-Object At)
        Check '6.58 Nothing happens in Stealth, 10 seconds beside it' $(if ($early) { $false } elseif ($beside) { $true }) $(if ($early) { "$($early.Text) at $($early.At) s" } else { 'no blow, no fight' })
        if (!$seen -or !$hidden) { return }
        $blow = First @($blows | Where-Object At -ge $seen.At)
        $left = $hidden.To -and $hidden.To -ge $seen.At - 0.2
        Check '6.58 It attacks when Stealth is off' $(if ($blow -and $left) { $blow.At - $hidden.To -le 10 } elseif ($left -and $timeouts -contains 'seen') { $false }) $(if ($blow -and $left) { '{0:0.0} s later' -f ($blow.At - $hidden.To) } elseif (!$left) { 'Stealth stayed on' } else { 'never' })
        $vanish = First (Lines 'cast' 'succeeded;spell=Vanish')
        if (!$vanish) { return }
        $fought = Last @($combat | Where-Object At -lt ($vanish.At - 0.2))
        $out = First @($combat | Where-Object { $_.At -ge $vanish.At - 0.2 -and $_.F.on -eq 0 })
        Check '6.59 Vanish ends the fight' $(if (!$fought -or $fought.F.on -ne 1) { $null } else { [bool] ($out -and $out.At - $vanish.At -le 1) }) $(if ($out) { '{0:0.0} s after it' -f ($out.At - $vanish.At) } else { 'still in the fight' })
        $long = $finished.At - $vanish.At -ge 11
        $buffs = @(Lines 'buffs' | Where-Object { $_.At -ge $vanish.At + 0.5 })
        $now = Last @(Lines 'buffs' | Where-Object At -le ($vanish.At + 1))
        $lost = First @($buffs | Where-Object { ($_.F.names -split '/') -notcontains 'Stealth' -and $_.At -gt $vanish.At + 1 })
        Check '6.59 The character is in Stealth and stays so' $(if ($now -and ($now.F.names -split '/') -notcontains 'Stealth') { $false } elseif ($lost) { $false } elseif ($long) { $true }) $(if ($now) { $now.F.names })
        $again = First @(@($blows | Where-Object { $_.At -gt $vanish.At + 0.7 }) + @($combat | Where-Object { $_.F.on -eq 1 -and $_.At -gt $vanish.At + 0.7 }) | Sort-Object At)
        Check '6.59 It does not attack again' $(if ($again) { $false } elseif ($long) { $true }) $(if ($again) { "$($again.Text) {0:0.0} s after it" -f ($again.At - $vanish.At) } else { '12 quiet seconds' })
    }
}
