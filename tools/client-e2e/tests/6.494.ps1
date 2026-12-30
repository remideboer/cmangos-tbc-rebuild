# 6.494 A healer that is attacked uses Fade and goes to the tank. 6.495 A companion that tanks takes the enemy off it with Taunt.
# In the chapel of the Scarlet Monastery. Without Consecration one great heal of Deacon brings the forty Scarlets to it: it lives a few seconds then,
# time enough for Fade, the way to the tank and one Taunt.
# The same character as 9.7: only the first of the two after a start of the world has a full chapel.
$enemy = 'Scarlet Commander Mograine'
@{
    Account = 'tester33'; Character = 'Penitent'; NeedsCommit = '3f64785a'
    Place = @{ map = 189; x = 1165.5; y = 1409.5; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 140
    Patience = 5 # the Scarlets fight on: no logout, the client is closed
    Casts = $false
    Chase = $true
    Helpers = @{ F2 = "/say .companion summon Beadle`n/say .companion summon Deacon`n/say .companion summon Almoner`n/say .companion summon Sexton"
        F3 = "/say .companion role 0 tank`n/say .companion role 1 healer`n/say .companion role 2 healer`n/say .companion role 3 healer"
        F7 = '/startattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; own = $true; combat = $true; life = $true; ally = @('Deacon', 'Beadle'); uses = @('Fade', 'Taunt'); enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'four'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'roles'; cond = 'chat'; text = 'role set'; seconds = 20; setup = 'no role for the companions' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 20; setup = 'no Mograine with full health: 9.7 was there first' } }
        @{ Keys = @('F7', 'W:400'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 40; setup = 'no blow on Mograine' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'wait'; wait = 35; seconds = 38 } }
    )
    NotProven = 'That the healer stays where it stands with the order Stay', 'That it only uses short heals there', 'That Taunt is saved, and never used on an enemy that already strikes the tank', 'That the tank goes back to the enemy of the player'
    Problem = {
        if (!@(Lines 'ally' 'to=Deacon' | Where-Object { $_.Text -match '^(SWING|SPELL)_(DAMAGE|MISSED)' }).Count -and !@(Lines 'uses' @('spell=Fade', 'by=Deacon')).Count) { 'no enemy went for Deacon' }
    }
    Judge = {
        $pull = Step 'pull'
        if (!$pull) { return }
        $blow = First @(Lines 'ally' 'to=Deacon' | Where-Object { $_.Text -match '^(SWING|SPELL)_(DAMAGE|MISSED)' })
        $fade = First @(Lines 'uses' @('spell=Fade', 'by=Deacon'))
        Check '6.494: Deacon uses Fade first' $(if ($fade) { !$blow -or $fade.At - $blow.At -le 4 } elseif ($blow -and $finished.At - $blow.At -gt 6) { $false }) $(if ($fade -and $blow) { '{0:0.0} s after the first blow on it' -f ($fade.At - $blow.At) } elseif ($fade) { 'before anybody struck it' } else { 'no Fade' })
        # Two seconds at one place, near whoever holds the enemies: the player or Beadle.
        $c = [cultureinfo]::InvariantCulture; $row = 0; $best = 0; $near = $null
        foreach ($look in [regex]::Matches($Packets, '(?m)^spots step=(\d+) at=\d+ who=([^\r\n]*)')) {
            $at = @{}
            foreach ($one in $look.Groups[2].Value -split ',') { $p = $one -split '/'; if ($p.Count -eq 3) { $at[$p[0]] = @([double]::Parse($p[1], $c), [double]::Parse($p[2], $c)) } }
            if (!$at['Deacon']) { $row = 0; continue }
            $far = @('Beadle', 'me' | Where-Object { $at[$_] } | ForEach-Object { [math]::Sqrt([math]::Pow($at[$_][0] - $at['Deacon'][0], 2) + [math]::Pow($at[$_][1] - $at['Deacon'][1], 2)) })
            $good = @($far | Where-Object { $_ -ge 7.5 -and $_ -le 15.5 })
            if ($good.Count) { $row++; if ($row -gt $best) { $best = $row; $near = $good[0] } } else { $row = 0 }
        }
        Check '6.494: and stands 8 to 15 yards from the tank' $(if ($best -ge 4) { $true }) $(if ($best) { "$best looks in a row, $($near.ToString('0.0', $c)) yards" } else { 'never; perhaps there was no safe place' })
        $taunt = First @(Lines 'uses' @('spell=Taunt', 'by=Beadle'))
        Check '6.495: Beadle uses Taunt on an enemy of a healer' $(if ($taunt) { $true }) $(if ($taunt) { "on $($taunt.F.to)" } else { 'not seen; perhaps none came within 20 yards of it' })
        if ($taunt) {
            $hit = First @(Lines 'ally' @("by=$($taunt.F.to)", 'to=Beadle') | Where-Object { $_.At -gt $taunt.At -and $_.At -le $taunt.At + 8 })
            Check '6.495: and that enemy strikes Beadle' ([bool] $hit) $(if ($hit) { '{0:0.0} s later' -f ($hit.At - $taunt.At) } else { 'no blow on Beadle' })
        }
    }
}
