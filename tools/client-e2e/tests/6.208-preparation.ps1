# A voidwalker stands beside the warlock at the logout. 6.208 looks if it is there after a new login.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 60
    Patience = 40
    Helpers = @{}
    Watch = @{ cast = $true; petbar = $true; pet = $true }
    Steps = @(
        @{ Keys = @('2'); Every = 13000; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'petnear'; on = $true; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The login after it: 6.208'
    Problem = { if ($timeouts -contains 'voidwalker' -and @(Lines 'error' 'mana').Count) { 'not enough mana for the voidwalker' } }
    # It can still be there from 6.205, and then nothing is cast.
    Casts = $false
    Judge = {
        Check 'The voidwalker is there' (Step 'voidwalker').Met (Last (Lines 'petbar')).F.names
        Check 'beside the warlock' (Step 'beside').Met "$((Last (Lines 'petnear')).F.ten)"
    }
}
