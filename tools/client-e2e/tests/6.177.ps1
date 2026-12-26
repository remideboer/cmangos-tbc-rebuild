# 6.177 Who logs out with all the mana has it at once after the login. Right after 6.177-preparation.
@{
    Account = 'tester8'; Character = 'Spellpower'; NeedsCommit = '0a294c79'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true; rage = $true; previous = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'A logout with less mana'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Spellpower') { 'the last login was another character: run 6.177-preparation first' }
    }
    Judge = {
        $bar = First (Lines 'rage'); $sheet = Held 'sheet' (Step 'look').To
        Check 'The first moment has all the mana' $(if ($bar -and $sheet) { $bar.F.now -gt 0 -and $bar.F.now -eq $sheet.F.mana }) "$($bar.F.now) of $($sheet.F.mana)"
    }
}
