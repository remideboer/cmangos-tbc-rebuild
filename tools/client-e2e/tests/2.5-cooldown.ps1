# 2.5b Using a Healthstone heals and starts a cooldown of 2 minutes, which a new stone in the bags shows too.
@{
    Account = 'tester'; Character = 'Lifetap'; NeedsCommit = 'aec49411'
    Seconds = 150
    Patience = 5 # an enemy may attack: no logout, the client is closed
    PacketsUntil = '(?s)CMSG_USE_ITEM.*SMSG_SPELL_GO' # what the server answers to the stone, for D-21
    Helpers = @{ F6 = '/use Master Healthstone' }
    Watch = @{ stone = 22103; own = $true; cast = $true; items = @{ used = 6265; made = 22103 } }
    Steps = @(
        # A stone of 2.5-healthstone will do.
        @{ Keys = @('2'); Every = 4500; Observe = @{ name = 'stone'; cond = 'made'; item = 22103; seconds = 40; setup = 'no Healthstone' } }
        # Life Tap costs health.
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'hurt'; cond = 'missing'; health = 1000; seconds = 20; setup = 'Life Tap cost no health' } }
        @{ Keys = @('F6'); Every = 1700; Observe = @{ name = 'eaten'; cond = 'consumed'; item = 22103; seconds = 12 } }
        # The used stone is gone; the client shows the time on the next one.
        @{ Keys = @('2'); Every = 4500; Observe = @{ name = 'another'; cond = 'made'; item = 22103; seconds = 25; setup = 'no second Healthstone' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'The dark clock on the icon: the test reads its length from the client', 'That a stone is refused meanwhile'
    Problem = {
        $first = First @(Lines 'stone' | Where-Object { $_.F.seconds -ge 0 })
        if ($first -and $first.F.seconds -gt 0) { 'a cooldown of an earlier run is still going' }
        elseif ($timeouts -contains 'eaten') { 'the Healthstone was not used: ' + ((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ') }
    }
    Judge = {
        $eaten = First (Lines 'met' 'eaten')
        if (!$eaten) { return }
        $low = Last @(Lines 'own' | Where-Object At -lt ($eaten.At - 1))
        $high = Last @(Lines 'own' | Where-Object At -le ($eaten.At + 1))
        # 27235 heals 2080; a warlock of level 70 without gear may be whole sooner.
        Check 'The stone heals' $(if ($low -and $high) { $high.F.health - $low.F.health -ge 500 }) "$($low.F.health) -> $($high.F.health)"
        $made = First (Lines 'met' 'another')
        $new = Last @(Lines 'stone' | Where-Object { $made -and $_.At -ge $made.At - 0.5 -and $_.F.seconds -ge 0 })
        # Two values: what the client keeps for the kind of item, and what the one in the bag shows (D-21).
        $kept = Last @(Lines 'stonelist' | Where-Object { $new -and $_.At -le $new.At + 0.1 })
        Check 'The next stone shows a cooldown of 2 minutes' $(if ($new) { $new.F.seconds -ge 118 -and $new.F.seconds -le 122 }) $(if ($new) { "$($new.F.seconds) s on the icon, the client keeps $($kept.F.seconds) s" })
    }
}
