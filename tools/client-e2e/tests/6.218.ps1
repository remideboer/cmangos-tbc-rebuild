# 6.218 The imp learns from grimoires, refuses one above its level, and still knows it after another demon.
# 6.219: Blood Pact and Fire Shield come on the warlock, and Blood Pact goes with the imp.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 245
    Patience = 40
    # Firebolt rank 4 and 5, Blood Pact rank 3, Fire Shield rank 1.
    Helpers = @{ F2 = '/use item:16317'; F3 = '/use item:16318'; F4 = '/use item:16323'; F5 = '/use item:16326' }
    Watch = @{ pet = $true; petbar = $true; petRank = 'Firebolt'; auras = $true; sheet = $true; bag = @(16317, 16318, 16323, 16326); cast = $true }
    Steps = @(
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp' } }
        @{ Keys = @(); Observe = @{ name = 'new'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'learn'; cond = 'petrank'; spell = 'Firebolt'; rank = 'Rank 4'; seconds = 12 } }
        # The client compares the level itself and sends nothing; it does not name the level (005e49b0).
        @{ Keys = @('F3'); Every = 3000; Observe = @{ name = 'refuse'; cond = 'error'; text = 'use that item'; seconds = 10 } }
        @{ Keys = @('F4'); Every = 3000; Observe = @{ name = 'pact'; cond = 'buff'; who = 'player'; spell = 'Blood Pact'; seconds = 25 } }
        @{ Keys = @('F5'); Every = 3000; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Fire Shield'; seconds = 25 } }
        @{ Keys = @('2'); Every = 13000; Observe = @{ name = 'voidwalker'; cond = 'petspell'; spell = 'Torment'; seconds = 45; setup = 'no voidwalker' } }
        @{ Keys = @(); Observe = @{ name = 'without'; cond = 'wait'; wait = 25; seconds = 28 } }
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'imp again'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp the second time' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'That the imp still knows it after a new login', 'Damage of Fire Shield'
    Problem = {
        $books = First (Lines 'bag')
        if ($books -and $books.F.i16317 -eq 0) { 'the book is gone from an earlier run: only a new start of the world gives it back' }
    }
    Judge = {
        $learn = Step 'learn'; $refuse = Step 'refuse'; $shield = Step 'shield'
        if (!$learn) { return }
        $bag = (Last (Lines 'bag')).F
        Check 'The imp learns Firebolt rank 4' $learn.Met "$((Held 'petrank' $learn.From).F.rank) to $((Held 'petrank' $learn.To).F.rank)"
        Check 'and the book is gone' $(if ($learn.Met) { $bag.i16317 -eq 0 }) "$($bag.i16317)"
        Check 'Rank 5 is refused below level 38' $(if ($refuse) { $refuse.Met }) (((Lines 'error') | ForEach-Object Text | Select-Object -Unique) -join ', ')
        Check 'and that book stays' $(if ($refuse) { $bag.i16318 -eq 1 }) "$($bag.i16318)"
        $pact = First @(Spans 'buffs' 'Blood Pact'); $fire = First @(Spans 'buffs' 'Fire Shield')
        Check 'Blood Pact and Fire Shield come on the warlock' $(if ($shield) { [bool] ($pact -and $fire) } elseif ($timeouts -contains 'pact') { $false }) $(if ($shield) { "$((Held 'buffs' $shield.To).F.names)" })
        if ($pact) {
            $low = (Held 'sheet' ($pact.From - 0.3)).F.health; $high = (Held 'sheet' ($pact.From + 1.5)).F.health
            Check 'Blood Pact gives about 160 health' $(if ($low -and $high) { [math]::Abs($high - $low - 160) -le 40 }) "$low to $high"
            $void = Step 'voidwalker'; $without = Step 'without'
            Check 'It goes with the imp' $(if ($without) { [bool] ($pact.To -and $pact.To -le $without.To) }) $(if ($pact.To -and $void) { '{0:0.0} s after the voidwalker came' -f ($pact.To - $void.To) } else { 'it stays' })
        }
        $end = Step 'end'
        Check 'The imp comes back with rank 4' $(if ($end -and $learn.Met) { (Held 'petrank' $end.To).F.rank -eq 'Rank 4' }) $(if ($end) { "$((Held 'petrank' $end.To).F.rank)" })
    }
}
