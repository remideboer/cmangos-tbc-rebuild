# 6.473 Fireball and the wand of a mage do not go through the wall of a cabin, and from the open side they do (D-60).
# Captain Greenskin passes behind the cabin 40 seconds after the login, so this one makes haste.
$enemy = 'Edwin VanCleef'
@{
    Account = 'tester34'; Character = 'Blindside'; NeedsCommit = '7b4767fb'
    Seconds = 150
    Patience = 5 # they fight on: no logout, the client is closed
    Casts = $false # the pirates push the cast out of the list of packets; the Fireball that arrives is the proof
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; own = $true; combat = $true; cast = $true; position = $true; life = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'no VanCleef' } }
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'wall'; cond = 'error'; text = 'line of sight'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'rest'; cond = 'wait'; wait = 1.5; seconds = 3 } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'wand'; cond = 'error'; text = 'line of sight'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'calm'; cond = 'wait'; wait = 2; seconds = 4 } }
        # Twelve yards from him; the last three are towards him, for a spell needs him in front.
        @{ Route = @(@(-74.5, -830.2), @(-71.5, -820), @(-75, -820)); Keys = @('1'); Every = 2500; Observe = @{ name = 'around'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Fireball'; by = 'by=Blindside'; seconds = 45 } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'shoot'; cond = 'log'; kind = '_'; spell = 'spell=Shoot'; by = 'by=Blindside'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Blizzard and other spells at a spot on the ground', 'An enemy that steps behind a wall during the cast', 'Arrows and bullets'
    Judge = {
        $wall = Step 'wall'; $wand = Step 'wand'; $around = Step 'around'; $shoot = Step 'shoot'
        if (!$wall) { return }
        $until = if ($around) { $around.From } else { [double]::MaxValue }
        # Another reason, like the distance or mana, says nothing about the wall.
        $other = { param($step) (First @(Lines 'error' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To -and $_.Text -notmatch 'line of sight' })).Text }
        Check 'Fireball through the wall is refused' $(if ($wall.Met) { $true } elseif (!(& $other $wall)) { $false }) $(if ($wall.Met) { 'not in line of sight' } else { "$(& $other $wall)" })
        $bar = @(Lines 'cast' 'start;spell=Fireball' | Where-Object At -lt $until)
        Check 'without a cast bar' (!$bar.Count) "$($bar.Count) cast bars"
        if ($wand) { Check 'The wand through the wall is refused' $(if ($wand.Met) { $true } elseif (!(& $other $wand)) { $false }) $(if ($wand.Met) { 'not in line of sight' } else { "$(& $other $wand)" }) }
        $hits = @(Lines 'log' 'by=Blindside' "to=$enemy" | Where-Object At -lt $until)
        $fought = @(Lines 'combat' 'on=1' | Where-Object At -lt $until)
        Check 'VanCleef notices nothing of it' (!$hits.Count -and !$fought.Count) $(if ($hits.Count) { $hits[0].Text } elseif ($fought.Count) { 'in a fight' } else { 'no fight' })
        if (!$around) { return }
        $dead = @(Lines 'life' 'state=dead').Count -gt 0
        $refused = { param($step) @(Lines 'error' 'line of sight' | Where-Object { $_.At -gt $step.From -and $_.At -le $step.To }).Count -gt 0 }
        Check 'From the open side Fireball arrives' $(if ($around.Met) { $true } elseif (!$dead -and (& $refused $around)) { $false }) $(if ($around.Met) { "$((First @(Lines 'log' 'spell=Fireball' 'by=Blindside' | Where-Object At -gt $around.From)).Text)" } elseif ($dead) { 'the mage died' })
        if ($shoot) { Check 'and so does the wand' $(if ($shoot.Met) { $true } elseif (!$dead -and (& $refused $shoot)) { $false }) $(if ($shoot.Met) { 'Shoot' } elseif ($dead) { 'the mage died' } else { 'no shot' }) }
    }
}
