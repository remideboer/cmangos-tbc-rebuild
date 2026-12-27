# 6.246 Health Funnel heals the demon and costs health every second.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '6f19d4cb'
    Seconds = 220
    Patience = 5 # the demon is in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/petattack' }
    Watch = @{ log = $true; periodicHeal = $true; cast = $true; own = $true; pet = $true; bars = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 11500; Observe = @{ name = 'demon'; cond = 'pet'; on = $true; seconds = 45; setup = 'no voidwalker' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 20; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'wounded'; cond = 'petlow'; at = 92; seconds = 80; setup = 'the voidwalker was not wounded' } }
        @{ Keys = @('6'); Every = 11500; Observe = @{ name = 'funnel'; cond = 'channeling'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'seconds'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'still'; seconds = 12 } }
    )
    NotProven = 'The beam to the voidwalker'
    Problem = { if (@(Lines 'log' 'to=Demonist' | Where-Object { $_.F.by -ne 'Demonist' -and $_.Text -match '^(SWING|SPELL)_DAMAGE' }).Count) { 'the warlock was struck' } }
    Judge = {
        $funnel = Step 'funnel'; $seconds = Step 'seconds'
        if ($seconds) {
            $falls = 0; $last = Held 'own' $funnel.To
            foreach ($line in @(Lines 'own' | Where-Object { $_.At -gt $funnel.To -and $_.At -le $seconds.To })) { if ([int] $line.F.health -lt [int] $last.F.health) { $falls++ }; $last = $line }
            Check 'The warlock loses health every second' ($falls -ge 4) "$falls times in 6 seconds"
            $heals = @(Lines 'log' 'SPELL_PERIODIC_HEAL;spell=Health Funnel', 'by=Demonist')
            $had = Held 'pet' $funnel.To; $has = Held 'pet' $seconds.To
            # The tiger goes on striking, so the bar of the demon alone cannot prove that nothing came.
            Check 'The voidwalker is healed every second' $(if ($heals.Count -ge 4 -or [int] $has.F.health -gt [int] $had.F.health) { $true }) "$($heals.Count) heals, $($had.F.health) to $($has.F.health) percent"
        }
    }
}
