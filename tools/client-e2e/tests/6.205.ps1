# 6.205 The voidwalker takes the place of the imp, walks to the tiger, strikes from nearby and comes back.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 150
    Patience = 5 # the tiger can fight on: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F7 = '/petattack'; F8 = "/petfollow`n/petpassive" }
    Watch = @{ log = $true; cast = $true; ally = 'pet'; pet = $true; petbar = $true; enemy = $enemy }
    Steps = @(
        # There already when it came back with the login.
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp' } }
        @{ Keys = @('2'); Every = 13000; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'petnear'; on = $true; seconds = 8 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 15; setup = 'no tiger near' } }
        @{ Keys = @('F7'); Every = 3000; Observe = @{ name = 'strike'; cond = 'ally'; kind = 'SWING_'; to = "to=$enemy"; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'back'; cond = 'petnear'; on = $true; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'That it also comes back by itself when the tiger is dead', 'The look of the walk'
    Problem = {
        if ($timeouts -contains 'voidwalker' -and @(Lines 'error' 'mana').Count) { 'not enough mana for the voidwalker' }
        # Round 13: the tiger came for the imp of the login, so nothing had to walk.
        $order = Step 'strike'
        if ($order -and @(Lines 'ally' 'SWING_' | Where-Object At -lt $order.From).Count) { 'the tiger fought before the order' }
    }
    Judge = {
        $void = Step 'voidwalker'
        $now = Held 'petbar' ($finished.At)
        Check 'The voidwalker comes and the imp is gone' $(if ($void) { $void.Met -and "$($now.F.names)" -match 'Torment' -and "$($now.F.names)" -notmatch 'Firebolt' }) "$($now.F.names)"
        $strike = Step 'strike'
        if (!$strike) { return }
        $first = First @(Lines 'ally' 'SWING_' | Where-Object { $_.At -ge $strike.From -and $_.Text -like '*to=Young Stranglethorn Tiger*' })
        $left = First @(Lines 'petnear' 'ten=0' | Where-Object { $_.At -ge $strike.From })
        Check 'It strikes the tiger' $strike.Met $(if ($first) { '{0:0.0} s after the order' -f ($first.At - $strike.From) } else { 'no blow' })
        # The tiger can come to meet it.
        Check 'It walks there first' $(if ($first) { [bool] ($left -and $left.At -lt $first.At) }) $(if ($left) { 'away at {0:0.0} s' -f ($left.At - $strike.From) } else { 'never away' })
        $back = Step 'back'
        Check 'Follow brings it back' $(if ($back -and (Held 'petnear' $back.From).F.ten -eq 0) { $back.Met }) $(if ($back) { '{0:0.0} s' -f ($back.To - $back.From) })
    }
}
