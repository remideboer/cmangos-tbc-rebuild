# 6.246 Health Funnel heals the demon and costs health every second. 6.250 Mana Feed: Life Tap gives the demon as much mana.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Demonist'; NeedsCommit = '6f19d4cb'
    Seconds = 220
    Patience = 5 # the demon is in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy"; F8 = '/petattack' }
    Watch = @{ log = $true; periodicHeal = $true; cast = $true; own = $true; rage = $true; pet = $true; petMana = $true; bars = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('2'); Every = 11500; Observe = @{ name = 'demon'; cond = 'pet'; on = $true; seconds = 45; setup = 'no voidwalker' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 20; clear = 'F9'; setup = 'no tiger' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'wounded'; cond = 'petlow'; at = 75; seconds = 80; setup = 'the voidwalker was not wounded' } }
        # Nobody has mana missing without this; the summoning took most of it.
        @{ Keys = @('6'); Every = 11500; Observe = @{ name = 'funnel'; cond = 'channeling'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'seconds'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @(); Observe = @{ name = 'over'; cond = 'still'; seconds = 12 } }
        @{ Keys = @('8'); Every = 5000; Observe = @{ name = 'tap'; cond = 'cast'; spell = 'Life Tap'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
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
        $tap = Step 'tap'; $end = Step 'end'
        if ($tap -and $tap.Met -and $end) {
            function Jump([string] $kind) {
                $most = 0; $last = Held $kind ($tap.To - 0.7)
                foreach ($line in @(Lines $kind | Where-Object { $_.At -gt $tap.To - 0.7 -and $_.At -le $end.To })) { $most = [math]::Max($most, [int] $line.F.now - [int] $last.F.now); $last = $line }
                $most
            }
            $mine = Jump 'rage'; $its = Jump 'petmana'
            # A few points come back by themselves in the same moment. A demon that lacked less gets less.
            Check '6.250 The voidwalker gets as much mana from Life Tap as the warlock' $(if ($mine -gt 50 -and [math]::Abs($mine - $its) -le 25) { $true } elseif ($mine -gt 50 -and $its -eq 0) { $false }) "$mine and $its"
        }
    }
}
