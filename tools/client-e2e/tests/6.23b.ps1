# 6.23b The spellbook of a paladin: every aura once, and Holy Light with all its ranks.
@{
    Account = 'tester'; Character = 'Holyshock'; NeedsCommit = '35d96bd4'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ known = @('Devotion Aura', 'Retribution Aura', 'Concentration Aura', 'Shadow Resistance Aura', 'Frost Resistance Aura', 'Fire Resistance Aura', 'Holy Light') }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'The look of the book'
    Judge = {
        $names = @("$((Held 'known' (Step 'look').To).F.names)" -split '/' | Where-Object { $_ })
        $groups = @($names | Group-Object)
        $auras = @($groups | Where-Object Name -like '*Aura')
        Check 'Every aura is there once' $(if ($names.Count) { $auras.Count -eq 6 -and !@($auras | Where-Object Count -gt 1).Count }) (($auras | ForEach-Object { "$($_.Count) x $($_.Name)" }) -join ', ')
        # Eleven ranks at level 70.
        $light = @($names | Where-Object { $_ -eq 'Holy Light' }).Count
        Check 'Holy Light has all its ranks' $(if ($names.Count) { $light -eq 11 }) "$light"
    }
}
