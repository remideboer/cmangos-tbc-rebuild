# 6.250 Mana Feed: Life Tap gives the demon as much mana. A voidwalker spends 15 mana and has it back at once, so an imp shoots here.
# Firebolt rank 1 costs 10 mana, and rank 4 far more: the grimoire comes first.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '6f19d4cb'
    Seconds = 130
    Patience = 5 # the imp is in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F2 = '/use item:16317'; F7 = '/petautocaston Firebolt'; F8 = '/petattack' }
    Watch = @{ log = $true; cast = $true; rage = $true; pet = $true; petbar = $true; petMana = $true; petRank = 'Firebolt'; enemy = $enemy }
    Steps = @(
        # The imp can be there after the login, and the first keys come 12 seconds later.
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('1'); Every = 13000; Observe = @{ name = 'demon'; cond = 'petspell'; spell = 'Firebolt'; seconds = 45; setup = 'no imp' } }
        @{ Keys = @('F2'); Every = 3000; Observe = @{ name = 'learn'; cond = 'petrank'; spell = 'Firebolt'; rank = 'Rank 4'; seconds = 12; setup = 'the imp did not learn Firebolt rank 4' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 20; clear = 'F9'; setup = 'no tiger' } }
        # The imp walks up for some 12 seconds, and then shoots every 2.
        @{ Keys = @('F7', 'F8'); Every = 1500; Observe = @{ name = 'spend'; cond = 'wait'; wait = 28; seconds = 30 } }
        @{ Keys = @('8'); Every = 5000; Observe = @{ name = 'tap'; cond = 'cast'; spell = 'Life Tap'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The two lower ranks of Mana Feed'
    Judge = {
        $tap = Step 'tap'; $end = Step 'end'
        if ($tap -and $tap.Met -and $end) {
            function Jump([string] $kind) {
                $most = 0; $last = Held $kind ($tap.To - 0.7)
                foreach ($line in @(Lines $kind | Where-Object { $_.At -gt $tap.To - 0.7 -and $_.At -le $end.To })) { $most = [math]::Max($most, [int] $line.F.now - [int] $last.F.now); $last = $line }
                $most
            }
            $mine = Jump 'rage'; $its = Jump 'petmana'
            # What the imp lacks at most: it was full at some moment.
            $most = (Lines 'petmana' | ForEach-Object { [int] $_.F.now } | Measure-Object -Maximum).Maximum
            $room = $most - [int] (Held 'petmana' ($tap.To - 0.7)).F.now
            # A few points come back by themselves in the same moment. A demon that lacked less gets less.
            Check 'The imp gets as much mana from Life Tap as the warlock' $(if ($mine -gt 50 -and [math]::Abs($mine - $its) -le 25) { $true } elseif ($mine -gt 50 -and $room -gt 100 -and $its -le 25) { $false }) "$mine and $its, the imp lacked $room"
        }
    }
}
