# 6.496 Fade takes 1500 threat, never more than there is, and gives it back after ten seconds (D-96).
# At a practice dummy, which does no harm.
$enemy = 'Theramore Combat Dummy'
$told = @{ Keys = @('F6'); Every = 5000 }
$answer = @{ cond = 'chat'; text = '. You '; seconds = 12; setup = 'no answer to .threat' }
@{
    Account = 'tester35'; Character = 'Fadeaway'; NeedsCommit = '9336718d'
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F6 = '/say .threat' }
    Watch = @{ log = $true; periodic = $true; cast = $true; chat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; setup = 'no dummy' } }
        # The whole test fits in the eighteen seconds of the pain: without a blow or a debuff a dummy goes back to rest after ten (TrainingDummies).
        @{ Keys = @('1'); Every = 6000; Observe = @{ name = 'pain'; cond = 'log'; kind = 'SPELL_PERIODIC_DAMAGE'; spell = 'Shadow Word: Pain'; by = 'by=Fadeaway'; seconds = 30; setup = 'Shadow Word: Pain did nothing' } }
        $told + @{ Observe = $answer + @{ name = 'before' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'fade'; cond = 'cast'; spell = 'Fade'; seconds = 10; setup = 'Fade was not cast' } }
        $told + @{ Observe = $answer + @{ name = 'after' } }
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'wait'; wait = 10.3; seconds = 13 } }
        $told + @{ Observe = $answer + @{ name = 'later' } }
    )
    NotProven = 'What Fade does with several enemies and friends around'
    Judge = {
        $told = foreach ($name in 'before', 'after', 'later') { $s = Step $name; if ($s) { Last @(Threats | Where-Object { $_.At -ge $s.From -and $_.At -le $s.To + 0.3 }) } }
        if (@($told).Count -lt 2) { return }
        # The pain goes on meanwhile. Its damage up to a moment tells the threat then, at the rate of the first answer.
        $hurt = { param($at) $sum = 0; foreach ($line in Lines 'log' 'by=Fadeaway', '_DAMAGE') { if ($line.At -le $at) { $sum += [int] $line.F.amount } }; $sum }
        $rate = $told[0].Value / [math]::Max(1, (& $hurt $told[0].At))
        $fade = First @(Lines 'cast' 'succeeded', 'spell=Fade'); if (!$fade) { return }
        # Fade takes no more than there is at that moment; what the pain does after it counts from there.
        $then = $rate * (& $hurt $fade.At)
        $want = [math]::Max(0, $then - 1500) + $rate * (& $hurt $told[1].At) - $then
        Check 'Fade takes 1500 threat, or all there is' ([math]::Abs($told[1].Value - $want) -le 2) "$($told[0].Value) -> $($told[1].Value), expected $([int] $want)"
        if (@($told).Count -eq 3) {
            $want = $rate * (& $hurt $told[2].At)
            Check 'After ten seconds it comes back' ([math]::Abs($told[2].Value - $want) -le 2) "$($told[2].Value), expected $([int] $want) with the damage since"
        }
    }
}
