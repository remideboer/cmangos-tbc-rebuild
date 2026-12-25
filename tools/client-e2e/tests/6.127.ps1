# 6.127 Four parts of Gladiator's Battlegear make the cooldown of Intercept 25 seconds.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester11'; Character = 'Gladiator'; NeedsCommit = '676370af'
    Seconds = 90
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/cast Bloodrage'; F9 = '/targetenemy' }
    Watch = @{ stance = $true; rage = $true; cooldowns = @(3); log = $true; tips = @(1); cast = $true }
    Steps = @(
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'stance'; cond = 'stance'; form = 3; seconds = 30; setup = 'not in Berserker Stance' } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'rage'; cond = 'buff'; who = 'player'; spell = 'Bloodrage'; seconds = 12; setup = 'no Bloodrage' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 3; seconds = 20; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'intercept'; cond = 'cooling'; buttons = @(3); seconds = 15; setup = 'Intercept did not work' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = '30 seconds with less than four parts: armor does not change in the fight'
    Problem = {
        $tip = First (Lines 'tip1')
        if ($tip -and $tip.Text -notmatch 'Battlegear \([45]/5\)') { 'less than four parts of the set are worn' }
    }
    Judge = {
        $wait = First @(Lines 'cooldown3' | Where-Object { $_.F.tenths -gt 0 })
        Check 'The cooldown is 25 seconds' $(if ($wait) { [math]::Abs($wait.F.tenths - 250) -le 2 }) "$($wait.F.tenths / 10.0) s"
    }
}
