# 6.479 Two healers share the work: the one with the most mana left heals first. Life Tap makes the wounds, 63 health at a time, for most of a minute.
# Nurse and Medica have the same class, level and spell, so taking turns is the same as keeping their mana alike.
@{
    Account = 'tester34'; Character = 'Wounded'; NeedsCommit = '0d662508'
    Seconds = 140
    Patience = 30
    Casts = $false
    Helpers = @{
        F2 = '/say .companion summon Nurse'; F3 = '/say .companion summon Medica'
        F5 = "/say .companion role 0 healer`n/say .companion role 1 healer"
    }
    Watch = @{ log = $true; chat = $true; own = $true; sheet = $true; member = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'nurse'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Nurse was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'medica'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Medica was not summoned' } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'roles'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'work'; cond = 'wait'; wait = 45; seconds = 48 } }
    )
    NotProven = 'A long fight with an enemy', 'How much mana the two have; this test does not write that down', 'Healers with different spells or levels'
    Problem = {
        if (@(Lines 'own' | Where-Object { $_.F.health -eq 0 }).Count) { 'the character died' }
    }
    Judge = {
        $work = Step 'work'
        if (!$work) { return }
        $turns = @(Lines 'log' 'SPELL_HEAL', 'to=Wounded' | Where-Object { $_.At -gt $work.From -and $_.At -le $work.To -and $_.F.by -in 'Nurse', 'Medica' } | ForEach-Object { $_.F.by })
        $nurse = @($turns -eq 'Nurse').Count; $medica = @($turns -eq 'Medica').Count
        $seen = "Nurse $nurse, Medica $medica"
        # Fewer heals say nothing about turns.
        if ($turns.Count -lt 5) { Check 'They heal often enough to compare' $(if (!$turns.Count) { $false }) $seen; return }
        Check 'Both do about half of the heals' ([math]::Abs($nurse - $medica) -le 1) $seen
        $row = 1; $longest = 1
        for ($i = 1; $i -lt $turns.Count; $i++) { $row = if ($turns[$i] -eq $turns[$i - 1]) { $row + 1 } else { 1 }; $longest = [math]::Max($longest, $row) }
        Check 'They take turns' ($longest -le 2) "at most $longest by the same healer behind each other"
    }
}
