# 6.208 The voidwalker is back after a new login, with its bar; Dismiss sends it away. Right after 6.208-preparation.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 60
    Patience = 40
    Casts = $false
    Helpers = @{ F5 = '/script PetDismiss()' }
    Watch = @{ petbar = $true; pet = $true; previous = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 16; seconds = 20 } }
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'dismiss'; cond = 'pet'; on = $false; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'That it stays away after the next login: 6.208-gone'
    Problem = { $before = First (Lines 'previous'); if (!$before -or $before.F.character -ne 'Demonist') { 'the last login was another character: run 6.208-preparation first' } }
    Judge = {
        $look = Step 'look'; $is = Held 'petbar' $look.To
        Check 'The voidwalker is back with its bar' $(if ($is) { "$($is.F.names)" -match 'Torment' }) "$($is.F.names)"
        Check 'beside the warlock' $(if ("$($is.F.names)") { (Held 'petnear' $look.To).F.ten -eq 1 }) "$((Held 'petnear' $look.To).F.ten)"
        $dismiss = Step 'dismiss'
        Check 'Dismiss sends it away' $(if ($dismiss -and "$($is.F.names)") { $dismiss.Met -and !"$((Last (Lines 'petbar')).F.names)" }) $(if ($dismiss) { '{0:0.0} s' -f ($dismiss.To - $dismiss.From) })
    }
}
