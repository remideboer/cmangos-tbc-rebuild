# 6.27 A defensive enemy leaves the character alone until it is struck.
$enemy = 'Winterfall Runner'
@{
    Account = 'tester3'; Character = 'Defensive'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 1; x = 6901.4; y = -2295.3; radius = 4; fix = 'The start place in content/testers must be the one 3 yards from Runner 42252.' }
    Seconds = 100
    Patience = 5 # the Runners go on fighting: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F7 = '/startattack' }
    Watch = @{ log = $true; near = $true; combat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Runner' } }
        @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'calm'; cond = 'wait'; wait = 10; seconds = 13 } }
        @{ Keys = @('F7', 'F7', 'A:150'); Every = 700; Observe = @{ name = 'strike'; cond = 'log'; kind = 'SWING_'; by = 'by=Defensive'; seconds = 25; setup = 'no blow on the Runner' } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'answer'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 12 } }
    )
    NotProven = 'That the Runners around it help: they share a name'
    Problem = { OtherAttacker 'Winterfall Runner' }
    Judge = {
        $from = First (Lines 'met' 'select')
        $strike = First (Lines 'log' 'SWING_', 'by=Defensive')
        $until = if ($strike) { $strike.At } else { $finished.At }
        $early = First @(Lines 'log' 'by=Winterfall Runner' | Where-Object { !$strike -or $_.At -lt $strike.At - 0.05 })
        $close = Last @(Lines 'near' | Where-Object { $from -and $_.At -le $from.At + 0.5 })
        Check 'It does not attack first' $(if ($early) { $false } elseif ($from -and $close -and $close.F.ten -eq 1 -and $until - $from.At -ge 8) { $true }) $(if ($early) { "attacked at $($early.At) s" } elseif ($from) { 'left alone for {0:0} s' -f ($until - $from.At) })
        if (!$strike -or $early) { return }
        $back = First (Lines 'log' 'SWING_', 'by=Winterfall Runner')
        Check 'It strikes back' $(if ($back) { $true } elseif ($timeouts -contains 'answer') { $false }) $(if ($back) { '{0:0.0} s after the first blow' -f ($back.At - $strike.At) } else { 'no blow' })
    }
}
