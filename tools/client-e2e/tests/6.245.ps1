# 6.245 Curse of Agony: twelve ticks, the first four half and the last four one and a half times those in the middle.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '0cd5583a'
    Seconds = 120
    Patience = 5 # the tiger can fight on: no logout, the client is closed
    # Setup only. A demon or the own weapon would kill the tiger sooner.
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F6 = '/script PetDismiss()' }
    Watch = @{ log = $true; periodic = $true; marks = $true; own = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F6'); Every = 3000; Observe = @{ name = 'alone'; cond = 'pet'; on = $false; seconds = 12; setup = 'the demon stays' } }
        # 6.204 walks 15 yards back and the character stays there: towards the tiger until the curse reaches it.
        @{ Keys = @('F9', 'W:500'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 5; seconds = 40; clear = 'F9'; setup = 'no tiger within the range of Curse of Agony' } }
        # On the edge of the range one step of the tiger is enough to be too far.
        @{ Keys = @('W:600', '5'); Every = 900; Observe = @{ name = 'curse'; cond = 'debuff'; who = 'target'; spell = 'Curse of Agony'; seconds = 15; setup = 'no Curse of Agony on the tiger' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'ticks'; cond = 'wait'; wait = 25.5; seconds = 28 } }
    )
    NotProven = 'Other ranks', 'What Amplify Curse adds'
    Problem = { $other = OtherAttacker 'Young Stranglethorn Tiger'; if ($other) { $other } }
    Judge = {
        $ticks = @(Lines 'log' 'SPELL_PERIODIC_DAMAGE;spell=Curse of Agony', 'by=Demonist' | ForEach-Object { $_.F.amount + $_.F.resisted + $_.F.absorbed })
        $done = Step 'ticks'
        Check 'Twelve ticks in 24 seconds' $(if ($done.Met) { $ticks.Count -eq 12 }) "$($ticks -join ', ')"
        if ($ticks.Count -ne 12) { return }
        $sum = @(0, 4, 8 | ForEach-Object { ($ticks[$_..($_ + 3)] | Measure-Object -Sum).Sum })
        # The amounts are whole numbers.
        Check 'The first four do half' ([math]::Abs($sum[0] / $sum[1] - 0.5) -le 0.05) "$($sum[0]) against $($sum[1])"
        Check 'The last four do one and a half times' ([math]::Abs($sum[2] / $sum[1] - 1.5) -le 0.05) "$($sum[2]) against $($sum[1])"
    }
}
