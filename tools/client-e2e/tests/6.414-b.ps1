# 6.414 Ritual of Summoning brings a friend of the group from far away. This is the part of Commoner, who stands in Goldshire.
@{
    Account = 'tester21'; Character = 'Commoner'; NeedsCommit = '22698450'
    Seconds = 290
    Patience = 30
    Casts = $false # nobody casts a spell here
    Helpers = @{ F2 = "/run AcceptGroup() StaticPopup_Hide('PARTY_INVITE')"; F3 = "/run ConfirmSummon() StaticPopup_Hide('CONFIRM_SUMMON')" }
    Watch = @{ talk = $true; member = $true; chat = $true; inside = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'ready'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'asked'; cond = 'talk'; say = 'invite'; from = 'Ritualist'; seconds = 40; setup = 'no invitation, see 6.398' } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'group'; cond = 'member'; unit = 'Ritualist'; seconds = 20; setup = 'no group, see 6.398' } }
        @{ Keys = @(); Observe = @{ name = 'summon'; cond = 'talk'; say = 'summon'; from = 'Ritualist'; seconds = 100 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'there'; cond = 'zone'; zone = 'Dustwallow Marsh'; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The click on Accept: a macro does what that button does', 'That Commoner stands beside Ritualist; see the pictures'
    Judge = {
        $summon = Step 'summon'; $there = Step 'there'; $end = Step 'end'
        if (!$summon) { return }
        $asked = First @(Lines 'talk' 'kind=summon')
        Check 'Commoner is asked to come to Ritualist' $summon.Met "$($asked.Text)"
        if (!$summon.Met -or !$there) { return }
        $was = Held 'inside' $summon.To
        Check 'and goes from Goldshire to Theramore' $(if ($was.F.zone -eq 'Elwynn Forest') { $there.Met }) "$($was.F.zone) to $((Held 'inside' $there.To).F.zone)"
        if ($there.Met -and $end) { Check 'and stays there' ((Held 'inside' $end.To).F.zone -eq 'Dustwallow Marsh') "$((Held 'inside' $end.To).F.zone)" }
    }
}
