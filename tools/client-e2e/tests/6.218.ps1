# 6.218 The imp learns Firebolt rank 4 from a grimoire, which is gone then. The rest is in 6.219.
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '2d89c2a4'
    Seconds = 80
    Patience = 40
    Helpers = @{ F2 = '/use item:16317' }
    Watch = @{ pet = $true; petbar = $true; petRank = 'Firebolt'; bag = @(16317, 16318); cast = $true }
    Steps = @(
        # The imp can be there after the login, and the first keys come 12 seconds later.
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'imp'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp' } }
        @{ Keys = @(); Observe = @{ name = 'new'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'learn'; cond = 'petrank'; spell = 'Firebolt'; rank = 'Rank 4'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'What 6.219 shows'
    Problem = {
        $books = First (Lines 'bag')
        if ($books -and $books.F.i16317 -eq 0) { 'the book is gone from an earlier run: only a new start of the world gives it back' }
    }
    Judge = {
        $learn = Step 'learn'
        if (!$learn) { return }
        Check 'The imp learns Firebolt rank 4' $learn.Met "$((Held 'petrank' $learn.From).F.rank) to $((Held 'petrank' $learn.To).F.rank)"
        Check 'and the book is gone' $(if ($learn.Met) { (Last (Lines 'bag')).F.i16317 -eq 0 }) "$((Last (Lines 'bag')).F.i16317)"
    }
}
