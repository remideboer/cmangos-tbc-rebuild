# The mage logs out with all her mana. 6.177 goes on from here.
@{
    Account = 'tester8'; Character = 'Spellpower'; NeedsCommit = '0a294c79'
    Seconds = 40
    Patience = 30
    Casts = $false
    Helpers = @{}
    Watch = @{ sheet = $true; rage = $true }
    Steps = @( @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } } )
    NotProven = 'The login after it: 6.177'
    Judge = {
        # In the record this number is called rage: it is whatever the bar holds.
        $to = (Step 'look').To; $bar = Held 'rage' $to; $sheet = Held 'sheet' $to
        Check 'The mana bar is full before the logout' $(if ($bar -and $sheet) { $bar.F.now -gt 0 -and $bar.F.now -eq $sheet.F.mana }) "$($bar.F.now) of $($sheet.F.mana)"
    }
}
