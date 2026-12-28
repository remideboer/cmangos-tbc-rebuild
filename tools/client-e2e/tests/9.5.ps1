# 9.5 Arcanist Doan at half health: a bubble, "Burn in righteous fire!" and a Detonation, once. 9.6: before that Silence for everybody and
# Polymorph for who is not his target. The player strikes once and looks on, so that the companion is his target.
$enemy = 'Arcanist Doan'; $friend = 'Postulant'
@{
    Account = 'tester27'; Character = 'Bookworm'; NeedsCommit = '70b7608b'
    Place = @{ map = 189; x = 132; y = -429.5; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 300
    Patience = 5
    Casts = $false
    Helpers = @{ F2 = "/say .companion summon $friend"; F7 = '/startattack'; F8 = '/stopattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; chat = $true; said = $true; auras = $true; enemyCast = $true; deaths = $true; ally = $friend; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 40; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 20; clear = 'F9'; setup = 'no Doan with full health' } }
        @{ Keys = @('W:200', 'F7'); Every = 1000; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 40; setup = 'no blow on Doan' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'silence'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Silence'; seconds = 30 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'sheep'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Polymorph'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'fire'; cond = 'said'; text = 'Burn in righteous fire!'; seconds = 120 } }
        @{ Keys = @(); Observe = @{ name = 'bang'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Detonation'; by = "by=$enemy"; seconds = 12 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'finish'; cond = 'death'; unit = $enemy; spare = $true; seconds = 60 } }
    )
    NotProven = 'That who runs out of the hall takes no damage', 'The look of the bubble and of the sheep; see the pictures', 'That no spell can be cast during Silence: only that the debuff is there'
    Judge = {
        $call = First (Lines 'said' @('by=Arcanist Doan', 'defile these mysteries'))
        $pull = First @(@(Lines 'log' 'to=Arcanist Doan') + @(Lines 'ally' 'to=Arcanist Doan') | Sort-Object At)
        $from = if ($call) { $call.At } elseif ($pull) { $pull.At }
        $long = if ($from) { $finished.At - $from } else { 0 }
        Check 'He says "You will not defile these mysteries!"' $(if ($call) { $true } elseif ($pull) { $false }) $(if ($call) { 'at the pull' } else { 'not a word' })
        $fire = @(Lines 'said' @('by=Arcanist Doan', 'Burn in righteous fire!'))
        # He is five levels lower: about one spell in four is resisted. A resist tells the time as well. The client does not say who an aura is from.
        $tries = @{}
        foreach ($spell in 'Silence', 'Polymorph') { $tries[$spell] = First @(Lines 'log' @("spell=$spell;", 'to=Bookworm') | Where-Object { $_.F.by -in 'Arcanist Doan', 'nil' }) }
        $silence = $tries['Silence']
        Check 'Silence after 8 seconds' $(if ($silence) { $silence.At - $from -ge 7 -and $silence.At - $from -le 16 } elseif ($long -gt 20) { $false }) $(if ($silence) { 'after {0:0.0} s' -f ($silence.At - $from) } else { 'not seen' })
        $sheep = $tries['Polymorph']
        $tank = @(Lines 'ally' @('by=Arcanist Doan', 'to=Postulant') | Where-Object { $from -and $_.At -gt $from + 10 -and $_.At -lt $from + 25 }).Count
        Check 'Polymorph on the player, not before 15 seconds' $(if ($sheep) { $sheep.At - $from -ge 14.5 } elseif ($tank -and $long -gt 45) { $false }) $(if ($sheep) { 'after {0:0.0} s' -f ($sheep.At - $from) } elseif (!$tank) { 'the companion was not his target' } else { 'not seen' })
        foreach ($spell in 'Silence', 'Polymorph') {
            $span = First @(Spans 'debuffs' $spell)
            $resisted = @(Lines 'log' @('SPELL_MISSED', "spell=$spell", 'to=Bookworm')).Count
            Check "$spell holds the player" $(if ($span) { $true } elseif ($tries[$spell] -and !$resisted) { $false }) $(if ($span -and $span.To) { '{0:0.0} s' -f ($span.To - $span.From) } elseif ($span) { 'to the end' } else { "resisted $resisted times" })
        }
        # 9.5
        $low = @(Lines 'enemy' | Where-Object { $_.F.dead -eq 0 -and $_.F.health -lt 42 }).Count
        $health = if ($fire.Count) { Held 'enemy' $fire[0].At }
        Check 'He says "Burn in righteous fire!" below 50%' $(if ($fire.Count) { $health.F.health -le 50 } elseif ($low) { $false }) $(if ($fire.Count) { "at $($health.F.health)%" } else { 'not a word' })
        if (!$fire.Count) { return }
        $bar = First @(Lines 'enemycast' 'spell=Detonation' | Where-Object { [math]::Abs($_.At - $fire[0].At) -le 1.5 })
        Check 'and shows a bar for Detonation' $(if ($bar) { $true }) $(if ($bar) { $bar.Text } else { 'not seen' })
        $bangs = @(Lines 'log' @('spell=Detonation', 'by=Arcanist Doan'))
        $bang = First @($bangs | Where-Object At -gt $fire[0].At)
        Check 'It goes off after 5 seconds and hurts who stays' $(if ($bang) { $bang.Text -like 'SPELL_DAMAGE*' -and $bang.At - $fire[0].At -ge 4 -and $bang.At - $fire[0].At -le 6.5 } elseif ($finished.At - $fire[0].At -gt 9) { $false }) $(if ($bang) { '{0:0.0} s later: {1}' -f ($bang.At - $fire[0].At), $bang.Text } else { 'no Detonation' })
        $until = if ($bang) { $bang.At - 0.2 } else { $fire[0].At + 4 }
        $other = @(@(Lines 'log' 'by=Arcanist Doan') + @(Lines 'ally' 'by=Arcanist Doan') | Where-Object { $_.At -gt $fire[0].At + 0.2 -and $_.At -lt $until -and $_.Text -notmatch 'Detonation' })
        Check 'Until then he does nothing else' (!$other.Count) $(if ($other.Count) { $other[0].Text } else { 'no blow and no spell' })
        Check 'He does it once' $(if ($fire.Count -gt 1) { $false } elseif ($finished.At - $fire[0].At -gt 25) { $true }) "$($fire.Count) times"
    }
}
