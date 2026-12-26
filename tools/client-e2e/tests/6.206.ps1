# 6.206 A tiger that is tamed becomes the pet, with all the health of its level, and follows.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = '35d96bd4'
    Seconds = 130
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; pet = $true; petbar = $true; position = $true; own = $true; enemy = $enemy }
    Steps = @(
        # The tiger wanders: up to the range of the spell. The next step begins when the keys are up.
        @{ Keys = @('F9', 'W:400'); Every = 900; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no tiger within the range of Tame Beast' } }
        # Pressing it again would begin again: the channel takes 20 seconds.
        @{ Keys = @('1'); Every = 24000; Observe = @{ name = 'tame'; cond = 'pet'; on = $true; seconds = 70 } }
        @{ Keys = @(); Observe = @{ name = 'beside'; cond = 'petnear'; on = $true; seconds = 15 } }
        @{ Keys = @('S:3500'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 8; seconds = 10 } }
    )
    NotProven = 'That it attacks what the hunter attacks', 'Food, loyalty and the pet window'
    Problem = {
        $other = OtherAttacker 'Young Stranglethorn Tiger'
        if ($other) { $other }
        elseif ($timeouts -contains 'tame' -and @(Lines 'log' 'SPELL_MISSED;spell=Tame Beast').Count) { 'the tiger resisted Tame Beast' }
    }
    Judge = {
        $tame = Step 'tame'
        Check 'The tiger becomes the pet' $(if ($tame) { $tame.Met }) $(if ($tame) { '{0:0.0} s after the first key' -f ($tame.To - $tame.From) })
        if (!$tame.Met) { return }
        # A channel of 20 seconds.
        Check 'after the whole channel' ($tame.To - $tame.From -ge 19) ('{0:0.0} s' -f ($tame.To - $tame.From))
        $at = $tame.To + 1.5
        Check 'With all its health' ((Held 'pet' $at).F.health -ge 99) "$((Held 'pet' $at).F.health)%"
        $level = (Held 'petbar' $at).F.level
        Check 'and its own level' ($level -in 30, 31) "level $level"
        Check 'and a bar' ([bool] "$((Held 'petbar' $at).F.names)") "$((Held 'petbar' $at).F.names)"
        $walk = Step 'walk'
        if ($walk) {
            $a = Held 'position' $walk.From; $b = Held 'position' $walk.To
            $yards = if ($a -and $b) { [math]::Sqrt([math]::Pow(($a.F.x - $b.F.x) * 6381.25 / 1e6, 2) + [math]::Pow(($a.F.y - $b.F.y) * 4254.17 / 1e6, 2)) } else { 0 }
            Check 'It follows' $(if ($yards -ge 11) { (Held 'petnear' $walk.To).F.ten -eq 1 }) ('{0:0} yards further, near: {1}' -f $yards, (Held 'petnear' $walk.To).F.ten)
        }
    }
}
