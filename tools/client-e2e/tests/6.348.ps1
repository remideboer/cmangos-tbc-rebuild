# 6.348 Divine Intervention: the paladin dies for the companion, and its fight is over.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester28'; Character = 'Medic'; NeedsCommit = '6dba1d82'
    Seconds = 150
    Patience = 5
    Helpers = @{ F2 = '/say .companion summon Captain'; F4 = '/target Captain'; F8 = '/startattack'; F9 = '/targetenemy' }
    Watch = @{ life = $true; log = $true; cast = $true; chat = $true; combat = $true; petBuffs = $true; bag = @(17033); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('F8'); Every = 2500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'Medic'; seconds = 25; setup = 'no fight with the dummy' } }
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'companion'; cond = 'unit'; who = 'target'; unit = 'Captain'; seconds = 10; setup = 'companion could not be selected' } }
        @{ Keys = @('5'); Every = 2500; Observe = @{ name = 'dead'; cond = 'dead'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'The seconds in the window with Release Spirit; see the pictures', 'An enemy that strikes back and turns to somebody else'
    Judge = {
        $dead = Step 'dead'; $after = Step 'after'
        if (!$dead) { return }
        Check 'The paladin dies' $dead.Met $(if ($dead.Met) { 'dead' } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        if (!$dead.Met -or !$after) { return }
        $given = @(Lines 'petbuffs' 'Divine Intervention' | Where-Object { $_.At -ge $dead.From }).Count -or @(Lines 'cast' 'succeeded;spell=Divine Intervention').Count
        Check 'by Divine Intervention' $given "$((Held 'petbuffs' ($dead.To + 0.5)).F.names)"
        $button = "$((Held 'popup' $after.To).F.one)"
        Check 'The spirit can be released' ($button -match 'Release') $button
        $blows = @(Lines 'log' 'by=Medic' | Where-Object { $_.At -gt $dead.To + 0.5 -and $_.Text -match '^SWING_' }).Count
        Check 'It strikes no more' (!$blows) "$blows blows after it"
        Check 'and the fight is over' ((Held 'combat' $after.To).F.on -eq 0) "$((Held 'combat' $after.To).Text)"
    }
}
