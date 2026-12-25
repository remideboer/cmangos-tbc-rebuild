# 8.1 Alone at level 8 into the Ruins of Ahn'Qiraj, and nobody puts the player out again. 8.2 Heroic can be chosen at that level.
@{
    Account = 'tester10'; Character = 'Daredevil'; NeedsCommit = '58f62817'
    Place = @{ map = 1; x = -8418.0; y = 1502.0; radius = 4; fix = 'Only a new start of the world puts the character back in front of the portal.' }
    Seconds = 200
    Patience = 40
    Casts = $false
    PacketsUntil = '"dir":"C2S","opcode":809,' # MSG_SET_DUNGEON_DIFFICULTY
    Helpers = @{ F5 = '/script SetDungeonDifficulty(2)'; F6 = '/script SetDungeonDifficulty(1)' }
    Watch = @{ inside = $true; chat = $true; difficulty = $true }
    Steps = @(
        # The client may refuse by itself below level 70, so no answer ends nothing.
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'heroic'; cond = 'wait'; wait = 18; seconds = 20 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'normal'; cond = 'wait'; wait = 3; seconds = 5 } }
        # The portal begins a step ahead.
        @{ Keys = @('W:1000'); Every = 1700; Observe = @{ name = 'enter'; cond = 'inside'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'minute'; cond = 'wait'; wait = 65; seconds = 68 } }
    )
    NotProven = 'Other dungeons and raids. Karazhan opened too on 25 December, but its enemies reach a level 8 character at the entrance', 'A heroic raid: there is none'
    Judge = {
        $asked = $Packets -match '"dir":"C2S","opcode":809,'
        $normal = First @(Lines 'step' 'normal'); $end = if ($normal) { $normal.At } else { $finished.At }
        $mode = First @(Lines 'difficulty' 'mode=2' | Where-Object At -le $end)
        $told = First @(Lines 'chat' 'Heroic' | Where-Object At -le $end)
        Check 'The client asks the server for heroic' $(if ($asked) { $true }) $(if ($asked) { 'MSG_SET_DUNGEON_DIFFICULTY sent' } else { 'not among the packets: the client may refuse by itself' })
        Check 'The difficulty is heroic' $(if ($mode) { $true } elseif ($asked) { $false }) $(if ($mode) { "at $($mode.At) s" } else { 'it stays normal' })
        Check 'The chat says so' $(if ($told) { $true } elseif ($asked) { $false }) $(if ($told) { $told.Text } else { 'nothing' })
        $in = First @(Lines 'inside' 'on=1')
        # The client still knows the old zone in the first moment.
        $place = Last @(Lines 'inside' 'on=1' | Where-Object { $in -and $_.At -le $in.At + 2 })
        $words = @(@(Lines 'error') + @(Lines 'chat'))
        $refused = First @($words | Where-Object { $_.Text -match 'level|raid group|in a raid|party' })
        # Without a message the character may have missed the portal.
        Check 'The raid opens' $(if ($in) { $place.F.zone -eq "Ruins of Ahn'Qiraj" } elseif ($refused) { $false }) $(if ($in) { "$($place.F.zone) at $($in.At) s" } else { 'never; ' + (($words | ForEach-Object Text | Select-Object -Unique) -join ', ') })
        Check 'No word about level or raid group' $(if ($refused) { $false } elseif ($in) { $true }) $(if ($refused) { $refused.Text } else { 'none' })
        $out = First @(Lines 'inside' 'on=0' | Where-Object { $in -and $_.At -gt $in.At })
        Check 'Still inside after a minute' $(if ($out) { $false } elseif ($in -and $finished.At - $in.At -ge 62) { $true }) $(if ($out) { '{0:0} s later outside' -f ($out.At - $in.At) } elseif ($in) { '{0:0} s inside' -f ($finished.At - $in.At) })
    }
}
