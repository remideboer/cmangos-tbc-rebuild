# 6.496 Fade takes 1500 threat, never more than there is, and gives it back after ten seconds (D-96).
# At a practice dummy, which does no harm. The damage of Shadow Word: Pain is over before the first look, so nothing changes in between.
$enemy = 'Theramore Combat Dummy'
$told = @{ Keys = @('F6'); Every = 5000 }
$answer = @{ cond = 'chat'; text = '. You '; seconds = 12; setup = 'no answer to .threat' }
@{
    Account = 'tester35'; Character = 'Fadeaway'; NeedsCommit = '9336718d'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F6 = '/say .threat' }
    Watch = @{ log = $true; cast = $true; chat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; setup = 'no dummy' } }
        @{ Keys = @('1'); Every = 6000; Observe = @{ name = 'pain'; cond = 'log'; kind = 'SPELL_PERIODIC_DAMAGE'; spell = 'Shadow Word: Pain'; by = 'by=Fadeaway'; seconds = 30; setup = 'Shadow Word: Pain did nothing' } }
        @{ Keys = @(); Observe = @{ name = 'worn'; cond = 'wait'; wait = 21; seconds = 24 } }
        $told + @{ Observe = $answer + @{ name = 'before' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'fade'; cond = 'cast'; spell = 'Fade'; seconds = 10; setup = 'Fade was not cast' } }
        $told + @{ Observe = $answer + @{ name = 'after' } }
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'wait'; wait = 11.5; seconds = 14 } }
        $told + @{ Observe = $answer + @{ name = 'later' } }
    )
    NotProven = 'What Fade does with several enemies and friends around'
    Problem = {
        $before = Step 'before'
        if ($before -and @(Lines 'log' 'by=Fadeaway', '_DAMAGE' | Where-Object At -gt $before.From).Count) { 'the priest struck in between, so the threat changed by itself' }
    }
    Judge = {
        $told = foreach ($name in 'before', 'after', 'later') { $s = Step $name; if ($s) { Last @(Threats | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.3 }) } }
        if (@($told).Count -lt 2) { return }
        $want = [math]::Max(0, $told[0].Value - 1500)
        Check 'Fade takes 1500 threat, or all there is' ([math]::Abs($told[1].Value - $want) -le 1) "$($told[0].Value) -> $($told[1].Value), expected $want"
        if (@($told).Count -eq 3) { Check 'After ten seconds it comes back' ([math]::Abs($told[2].Value - $told[0].Value) -le 1) "$($told[2].Value), it was $($told[0].Value)" }
    }
}
