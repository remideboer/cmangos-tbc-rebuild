# 7.5 Both prisoners in Shadowfang Keep say something when Rethilgore is dead. Adamant speaks Orcish, which a human hears as sounds.
$enemy = 'Rethilgore'
@{
    Account = 'tester23'; Character = 'Jailbreaker'; NeedsCommit = '4f24308a'
    Place = @{ map = 33; x = -248; y = 2134; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 140
    Patience = 30
    Casts = $false
    Helpers = @{ F7 = "/target $enemy`n/startattack"; F9 = "/target $enemy" }
    Watch = @{ log = $true; said = $true; deaths = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 90; seconds = 30; setup = 'no Rethilgore with full health' } }
        @{ Keys = @('W:300', 'F7'); Every = 900; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30; setup = 'no blow on Rethilgore' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fall'; cond = 'death'; unit = $enemy; seconds = 60; setup = 'Rethilgore did not die' } }
        @{ Keys = @(); Observe = @{ name = 'words'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The words of Adamant: this character does not speak Orcish', 'Their gestures; see the pictures'
    Judge = {
        $enemy = 'Rethilgore'
        $death = First (Lines 'death' $enemy); $words = Step 'words'
        if (!$death -or !$words) { return }
        foreach ($who in 'Deathstalker Adamant', 'Sorcerer Ashcrombe') {
            $line = First @(Lines 'said' "by=$who" | Where-Object At -ge ($death.At - 1))
            Check "$who says something" ([bool] $line) $(if ($line) { $line.Text } else { 'not a word' })
        }
        $own = First @(Lines 'said' 'by=Sorcerer Ashcrombe' | Where-Object At -ge ($death.At - 1))
        if ($own) { Check 'about his death' ($own.Text -match 'For once I agree with you') $own.Text }
    }
}
