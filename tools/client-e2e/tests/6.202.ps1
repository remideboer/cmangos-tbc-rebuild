# 6.202 The icon of Leader of the Pack stays in every form (D-40), and goes with the last one.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '6aa3d065'
    Place = @{ map = 1; x = -3689.1; y = -4506.1; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 80
    Patience = 30
    # Every form has its own action bar, so the keys 1 to 5 are other buttons there.
    Helpers = @{ F2 = '/cast Dire Bear Form'; F3 = '/cast Cat Form'; F5 = '/cancelform' }
    Watch = @{ powerType = $true; auras = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        # 1 is rage, 3 is energy.
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'bear'; cond = 'power'; kind = 1; seconds = 20; setup = 'no bear' } }
        @{ Keys = @(); Observe = @{ name = 'as bear'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 12; setup = 'no cat' } }
        @{ Keys = @(); Observe = @{ name = 'as cat'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'bear again'; cond = 'power'; kind = 1; seconds = 12; setup = 'no second bear' } }
        @{ Keys = @(); Observe = @{ name = 'as bear again'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'tauren'; cond = 'power'; kind = 0; seconds = 12; setup = 'the druid stays in a form' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The aura on others in the group'
    Judge = {
        foreach ($look in @('as bear', $true), @('as cat', $true), @('as bear again', $true), @('end', $false)) {
            $step = Step $look[0]; $buffs = if ($step) { Held 'buffs' $step.To }
            $on = $buffs -and ($buffs.F.names -split '/') -contains 'Leader of the Pack'
            Check "$(if ($look[1]) { 'The icon is there' } else { 'It is gone' }): $($look[0])" $(if ($step) { $on -eq $look[1] }) "$($buffs.F.names)"
        }
    }
}
