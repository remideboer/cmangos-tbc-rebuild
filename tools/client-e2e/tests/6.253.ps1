# 6.253 Rampage comes after a critical blow, and the number on the buff grows with every next one, to 5 at most.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Outfitter'; NeedsCommit = '6f19d4cb'
    Seconds = 150
    Patience = 5 # the tiger can still live: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/startattack' }
    Watch = @{ log = $true; cast = $true; own = $true; rage = $true; button = 3; charges = @('Rampage'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 30; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('W:400', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Outfitter'; seconds = 40; setup = 'no blow on the tiger' } }
        @{ Keys = @('3', 'F8', '3'); Every = 700; Observe = @{ name = 'rampage'; cond = 'buff'; who = 'player'; spell = 'Rampage'; seconds = 70; setup = 'no critical blow with enough rage in this fight' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'grow'; cond = 'stacks'; spell = 'Rampage'; count = 2; seconds = 28; setup = 'no second critical blow while Rampage lasted' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The attack power of each number'
    Judge = {
        $on = Step 'rampage'
        if (!$on -or !$on.Met) { return }
        $crits = @(Lines 'log' 'by=Outfitter', 'crit=1')
        $cause = Last @($crits | Where-Object At -le $on.To)
        Check 'Rampage comes within 5 seconds after a critical blow' ($cause -and $on.To - $cause.At -le 6) $(if ($cause) { '{0:0.0} s' -f ($on.To - $cause.At) } else { 'no critical blow before' })
        $grow = Step 'grow'
        if ($grow -and $grow.Met) {
            $next = @($crits | Where-Object { $_.At -gt $on.To - 0.3 -and $_.At -le $grow.To + 0.3 }).Count
            Check 'The number grows with a critical blow' ($next -ge 1) "$next critical blows until it said $((Held 'charges1' $grow.To).F.now)"
        }
        $most = (@(Lines 'charges1' | ForEach-Object { [int] $_.F.now }) | Measure-Object -Maximum).Maximum
        Check 'and never above 5' ($most -le 5) "$most"
    }
}
