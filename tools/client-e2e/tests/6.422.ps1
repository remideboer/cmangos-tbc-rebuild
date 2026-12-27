# 6.422 A warlock changes demons while a companion is there, and sends the last one away. The client goes on.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '3cd9f971'
    Seconds = 200
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Outfitter'; F4 = '/target Outfitter'; F8 = '/run PetDismiss()' }
    Watch = @{ chat = $true; cast = $true; pet = $true; petbar = $true; portrait = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'first'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('2'); Every = 13000; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'second'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'dismiss'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'other'; cond = 'target'; unit = 'Outfitter'; full = 0; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The word Dismiss in the menu of the pet window: a macro does what it does'
    Problem = {
        if (@(Lines 'error' 'mana').Count -and $timeouts -contains 'voidwalker') { 'not enough mana for the voidwalker' }
        elseif (@(Lines 'blocked' 'PetDismiss').Count) { 'the client did not allow the macro to dismiss the demon' }
    }
    Judge = {
        $imp = Step 'imp'; $first = Step 'first'; $void = Step 'voidwalker'; $second = Step 'second'; $gone = Step 'dismiss'; $other = Step 'other'
        if (!$imp) { return }
        Check 'The bar shows the spells of the imp' $imp.Met "$((Held 'petbar' $imp.To).F.names)"
        if ($first) { $window = Held 'portrait' $first.To; Check 'in sight, beside its window' ($window.F.shown -eq 1 -and $window.F.bar -eq 1) "$($window.Text)" }
        if ($void) { $names = "$((Held 'petbar' $void.To).F.names)"; Check 'then those of the voidwalker' ($void.Met -and $names -notmatch 'Firebolt') $names }
        if ($second) { $window = Held 'portrait' $second.To; Check 'with the bar and the window still there' ($window.F.shown -eq 1 -and $window.F.bar -eq 1) "$($window.Text)" }
        if ($gone) { $window = Held 'portrait' $gone.To; Check 'Without a demon the bar and the window go' ($window.F.shown -eq 0 -and $window.F.bar -eq 0) "$($window.Text)" }
        if ($other) { Check 'Outfitter is still there' $other.Met $(if ($other.Met) { 'can be selected' } else { 'cannot be selected' }) }
        if ($gone) { Check 'The client goes on' $(if (Step 'end') { $true }) 'five seconds after the last step' }
    }
}
