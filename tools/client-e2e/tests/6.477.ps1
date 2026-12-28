# 6.477 Two healers do not both heal the same light wound, and do both heal a heavy one. Life Tap makes the wound, 63 health at a time.
# Meanwhile both have the role dps, so that nobody heals a wound that is not there yet.
@{
    Account = 'tester34'; Character = 'Wounded'; NeedsCommit = '474ce146'
    Seconds = 150
    Patience = 30
    Casts = $false
    Helpers = @{
        F2 = '/say .companion summon Nurse'; F3 = '/say .companion summon Medica'
        F4 = "/say .companion role 0 dps`n/say .companion role 1 dps"
        F5 = "/say .companion role 0 healer`n/say .companion role 1 healer"
    }
    Watch = @{ log = $true; chat = $true; own = $true; sheet = $true; member = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'nurse'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Nurse was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'medica'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Medica was not summoned' } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'idle'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'light'; cond = 'missing'; health = 122; seconds = 20; setup = 'Life Tap did not make the light wound' } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'one'; cond = 'wait'; wait = 8; seconds = 10 } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'idle2'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'heavy'; cond = 'missing'; health = 385; seconds = 40; setup = 'Life Tap did not make the heavy wound' } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'both'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'A wound in a fight, made by an enemy', 'Three healers; ClientScenarioTest plays 9.7 with three'
    Problem = {
        $light = Step 'light'; $heavy = Step 'heavy'
        $healed = { param($from, $to) @(Lines 'log' 'SPELL_HEAL', 'to=Wounded' | Where-Object { $_.At -gt $from -and $_.At -le $to }).Count }
        if ($light -and (& $healed 0 $light.To)) { 'somebody healed before the wound was there' }
        elseif ($heavy -and (& $healed $heavy.From $heavy.To)) { 'somebody healed while the heavy wound was made' }
        elseif ($light -and (Held 'sheet' $light.To).F.health -lt 550) { "the character has only $((Held 'sheet' $light.To).F.health) health" }
    }
    Judge = {
        $who = { param($step) @(Lines 'log' 'SPELL_HEAL', 'to=Wounded' | Where-Object { $_.At -gt $step.From -and $_.At -le $step.To -and $_.F.by -in 'Nurse', 'Medica' } | ForEach-Object { $_.F.by }) }
        $one = Step 'one'; $both = Step 'both'
        if (!$one) { return }
        $healers = & $who $one
        Check 'One of the two heals the light wound' ($healers.Count -eq 1) $(if ($healers.Count) { $healers -join ', ' } else { 'nobody' })
        if (!$both) { return }
        $healers = & $who $both
        Check 'Both heal the heavy wound' ('Nurse' -in $healers -and 'Medica' -in $healers) $(if ($healers.Count) { $healers -join ', ' } else { 'nobody' })
    }
}
