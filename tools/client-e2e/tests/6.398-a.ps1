# 6.398 Commoner invites Orcspeaker of the other faction, and they talk in the group. This is the part of Commoner.
@{
    Account = 'tester21'; Character = 'Commoner'; NeedsCommit = '6bcc5c70'
    Seconds = 330
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = '/invite Orcspeaker'; F3 = '/p Glad to have you with us.'; F9 = '/run LeaveParty()' }
    Watch = @{ talk = $true; member = $true; chat = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 60000; WaitFor = 'ready'; Observe = @{ name = 'group'; cond = 'member'; unit = 'Orcspeaker'; seconds = 230 } }
        @{ Keys = @('F3'); Every = 60000; WaitFor = 'group'; Observe = @{ name = 'talk'; cond = 'talk'; say = 'party'; from = 'Commoner'; seconds = 40; setup = 'the own words did not come' } }
        @{ Keys = @(); Observe = @{ name = 'heard'; cond = 'talk'; say = 'party'; from = 'Orcspeaker'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F9'); Every = 60000; Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The look of the group window; see the pictures'
    Judge = {
        $group = Step 'group'
        if (!$group) { return }
        Check 'Orcspeaker is in the group window of Commoner' $group.Met "$((Held 'member' $group.To).Text)"
        $heard = First @(Lines 'talk' 'kind=party', 'from=Orcspeaker')
        if (Step 'heard') { Check 'and Commoner reads the words of Orcspeaker in the group' $(if ($heard) { $heard.F.text -ceq 'Blood and thunder, friend.' } else { $false }) "$($heard.Text)" }
    }
}
