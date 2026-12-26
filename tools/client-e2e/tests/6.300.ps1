# 6.300 Half an hour of fighting beside a companion: the client stays (D-47), and its combat log goes on (O.5).
# The client asks every 30 seconds whether the server is there, so this is some sixty chances for an answer that comes out of order.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Readiness'; NeedsCommit = 'f2189493'
    Seconds = 1930
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion Execute'; F7 = '/petattack'; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = 'Execute'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Execute'; seconds = 40; setup = 'the companion did not strike' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'half an hour'; cond = 'wait'; wait = 1800; seconds = 1805 } }
    )
    NotProven = 'That it never happens: before the repair it was rare too', 'A fight with movement and several enemies'
    Judge = {
        $long = Step 'half an hour'
        Check 'The client is still there after half an hour' $(if ($long.Met) { $true }) $(if ($long) { '{0:0} s' -f ($long.To - $long.From) })
        $counts = @(if ($long) { for ($at = $long.From; $at + 299 -le $long.To; $at += 300) { @(Lines 'ally' | Where-Object { $_.At -ge $at -and $_.At -lt $at + 300 }).Count } })
        Check 'The combat log goes on: lines in every five minutes' $(if ($counts.Count -ge 6) { !@($counts | Where-Object { $_ -lt 20 }).Count }) ($counts -join ', ')
    }
}
