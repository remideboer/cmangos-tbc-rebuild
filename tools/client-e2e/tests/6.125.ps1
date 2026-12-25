# 6.125 Three gems of the right colour give their own bonus and that of the sockets. 6.126: a meta gem waits for the third blue gem.
# 6.128: the tooltip of the helmet names its sockets and the set.
@{
    Account = 'tester11'; Character = 'Gladiator'; NeedsCommit = '260a714d'
    Seconds = 170
    Patience = 30
    Casts = $false
    # 5 is the chest, 1 the head, 3 the shoulders.
    Helpers = @{ F2 = '/script SocketInventoryItem(5)'; F3 = '/script ClientE2E_Gem(24027, 1)'; F4 = '/script ClientE2E_Gem(24027, 2)'; F5 = '/script ClientE2E_Gem(24048, 3)'
        F6 = '/script AcceptSockets()'; F7 = '/script SocketInventoryItem(1)'; F8 = '/script ClientE2E_Gem(25896, 1)'; F9 = '/script ClientE2E_Gem(24033, 2)'
        F10 = '/script SocketInventoryItem(3)'; F11 = '/script ClientE2E_Gem(24033, 1)'; F12 = '/script CloseSocketInfo()' }
    # Bold Living Ruby, Smooth Dawnstone, Powerful Earthstorm Diamond, Solid Star of Elune.
    Watch = @{ sheet = $true; tips = @(1); bag = @(24027, 24048, 25896, 24033) }
    # The runner presses one key at a time, so several gems need a short interval.
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'chest'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F3', 'F4', 'F5'); Every = 800; Observe = @{ name = 'three gems'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'chest set'; cond = 'consumed'; item = 24048; seconds = 14; setup = 'the gems did not go into the chest' } }
        @{ Keys = @('F12'); Every = 60000; Observe = @{ name = 'strong'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'head'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F8', 'F9'); Every = 800; Observe = @{ name = 'meta gem'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'head set'; cond = 'consumed'; item = 25896; seconds = 14; setup = 'the gems did not go into the head' } }
        @{ Keys = @('F12'); Every = 60000; Observe = @{ name = 'one blue'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F10'); Every = 60000; Observe = @{ name = 'shoulders'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F11', 'F9'); Every = 800; Observe = @{ name = 'blue gems'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'shoulders set'; cond = 'consumed'; item = 24033; seconds = 14; setup = 'the gems did not go into the shoulders' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'Dragging a gem with the mouse: the test calls the same functions as the window', 'Four pieces and Intercept (6.127)'
    Problem = {
        $bag = First (Lines 'bag')
        if ($bag -and ($bag.F.i24027 -ne 2 -or $bag.F.i24048 -ne 1 -or $bag.F.i25896 -ne 1 -or $bag.F.i24033 -ne 3)) { 'the gems are not all in the bags; a new start of the world brings them back' }
    }
    Judge = {
        $sheet = { param([string] $step) $s = Step $step; if ($s) { (Held 'sheet' $s.To).F } }
        $old = & $sheet 'before'; $strong = & $sheet 'strong'; $one = & $sheet 'one blue'; $end = & $sheet 'end'
        Check 'Two Bold Living Rubies give 16 strength' $(if ($strong) { $strong.strength - $old.strength -eq 16 }) "$($old.strength) to $($strong.strength)"
        # 8 of the Dawnstone and 4 of the sockets.
        Check 'The Dawnstone and the sockets give 12 critical strike rating' $(if ($strong) { $strong.rating - $old.rating -eq 12 }) "$($old.rating) to $($strong.rating)"
        $bag = if (Step 'strong') { (Held 'bag' (Step 'strong').To).F }
        Check 'The three gems left the bags' $(if ($bag) { $bag.i24027 -eq 0 -and $bag.i24048 -eq 0 }) "$($bag.i24027) and $($bag.i24048) left"
        Check 'The meta gem does nothing with one blue gem' $(if ($one) { $one.stamina - $strong.stamina -eq 12 }) "$($strong.stamina) to $($one.stamina) stamina"
        # Two gems of 12 and the 18 of the meta gem.
        Check 'and gives 18 stamina with three' $(if ($end) { $end.stamina - $one.stamina -eq 42 }) "$($one.stamina) to $($end.stamina) stamina"
        $tip = First (Lines 'tip1' "Gladiator's Plate Helm")
        $lacks = @('Meta Socket', 'Yellow Socket', 'Socket Bonus', "Gladiator's Battlegear (5/5)" | Where-Object { $tip -and !$tip.Text.Contains($_) })
        Check 'The tooltip names the sockets and the set' $(if ($tip) { !$lacks.Count }) $(if ($lacks.Count) { "without $($lacks -join ', '): $($tip.Text)" } else { 'all there' })
    }
}
