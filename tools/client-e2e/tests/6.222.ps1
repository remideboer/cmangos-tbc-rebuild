# 6.222 The aura of a totem belongs to its place: it ends forty yards away, is there again nearby, and goes with the totem.
@{
    Account = 'tester15'; Character = 'Totemic'; NeedsCommit = '6f19d4cb'
    Seconds = 130
    Patience = 30
    Helpers = @{ F8 = '/run DestroyTotem(2)' }
    Watch = @{ totems = $true; auras = $true; cast = $true; log = $true; position = $true }
    Steps = @(
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'load'; cond = 'totem'; slot = 2; starts = 'Stoneskin Totem'; seconds = 30; setup = 'no Stoneskin Totem' } }
        @{ Keys = @(); Observe = @{ name = 'near'; cond = 'buff'; who = 'player'; spell = 'Stoneskin'; seconds = 8 } }
        # To the left of the tiger the ground is free: 44 yards out, and backwards to the same place. Backwards is 4.5 yards per second.
        @{ Keys = @('A:330', 'W:6300'); Every = 60000; Observe = @{ name = 'away'; cond = 'faded'; who = 'player'; spell = 'Stoneskin'; seconds = 15 } }
        @{ Keys = @('S:9800'); Every = 60000; Observe = @{ name = 'back'; cond = 'buff'; who = 'player'; spell = 'Stoneskin'; seconds = 20 } }
        @{ Keys = @('F8'); Every = 1000; Observe = @{ name = 'click'; cond = 'totem'; slot = 2; starts = 'none'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The click on the icon of the totem: a macro does what that click does', 'The exact range'
    Problem = { OtherAttacker 'nobody' }
    Judge = {
        $near = Step 'near'; $away = Step 'away'; $back = Step 'back'; $click = Step 'click'; $end = Step 'end'
        if (!$near) { return }
        Check 'Beside the totem the shaman has Stoneskin' $near.Met "$((Held 'buffs' $near.To).F.names)"
        $stood = { param($at) "$((Held 'totems' $at).F.names)" -match 'Stoneskin Totem' }
        if ($away) { Check 'Forty yards away the buff ends' $(if (& $stood $away.To) { $away.Met }) "$((Held 'totems' $away.To).F.names)" }
        if ($back -and $away.Met) { Check 'and it comes back' $(if (& $stood $back.To) { $back.Met }) "$((Held 'buffs' $back.To).F.names)" }
        if ($click) { Check 'The totem goes when it is sent away' $click.Met "$((Held 'totems' $click.To).F.names)" }
        if ($end -and $click.Met) {
            $names = "$((Held 'buffs' $end.To).F.names)"
            Check 'and the buff with it' ($names -notmatch 'Stoneskin') "buffs: $names"
        }
    }
}
