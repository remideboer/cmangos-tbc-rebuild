# 9.2 Vorrel Sengutz hears that Interrogator Vishas is dead. Only the Horde understands him: he speaks Orcish.
$enemy = 'Interrogator Vishas'
@{
    Account = 'tester27'; Character = 'Inquest'; NeedsCommit = '4f24308a'
    Place = @{ map = 189; x = 1786.5; y = 1132; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 160
    Patience = 5 # the torturers stay in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F7 = "/target $enemy`n/startattack"; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; deaths = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'no Vishas with full health' } }
        @{ Keys = @('W:300', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on Vishas' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fall'; cond = 'death'; unit = $enemy; seconds = 80; setup = 'Vishas did not die' } }
        @{ Keys = @(); Observe = @{ name = 'words'; cond = 'said'; text = 'got what he deserved'; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The text balloon over Vorrel; see the pictures'
    Judge = {
        $enemy = 'Interrogator Vishas'
        $death = First (Lines 'death' $enemy); $words = Step 'words'
        if (!$death -or !$words) { return }
        $line = First (Lines 'said' 'by=Vorrel Sengutz', 'Finally. The bastard got what he deserved.')
        Check 'Vorrel is glad' $(if ($line) { $line.At -ge $death.At - 1 } else { $false }) $(if ($line) { '{0:0.0} s after the death' -f ($line.At - $death.At) } else { "$(@(Lines 'said' | ForEach-Object Text) -join ' | ')" })
        Check 'and says it once' $(if ($line) { @(Lines 'said' 'got what he deserved').Count -eq 1 }) ''
    }
}
