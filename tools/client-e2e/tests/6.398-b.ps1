# 6.398 Commoner invites Orcspeaker of the other faction, and they talk in the group. This is the part of Orcspeaker.
@{
    Account = 'tester22'; Character = 'Orcspeaker'; NeedsCommit = '6bcc5c70'
    Seconds = 200
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = "/run AcceptGroup() StaticPopup_Hide('PARTY_INVITE')"; F3 = '/p Blood and thunder, friend.' }
    Watch = @{ talk = $true; member = $true; chat = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'ready'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'asked'; cond = 'talk'; say = 'invite'; from = 'Commoner'; seconds = 40 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'group'; cond = 'member'; unit = 'Commoner'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'heard'; cond = 'talk'; say = 'party'; from = 'Commoner'; seconds = 40 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'talk'; cond = 'talk'; say = 'party'; from = 'Orcspeaker'; seconds = 15; setup = 'the own words did not come' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The click on Accept: a macro does what that button does'
    Judge = {
        $asked = Step 'asked'; $group = Step 'group'
        if (!$asked) { return }
        Check 'The invitation comes' $asked.Met "$((First @(Lines 'talk' 'kind=invite')).Text)"
        if (!$asked.Met -or !$group) { return }
        Check 'Commoner is in the group window of Orcspeaker' $group.Met "$((Held 'member' $group.To).Text)"
        $heard = First @(Lines 'talk' 'kind=party', 'from=Commoner')
        if (Step 'heard') { Check 'and Orcspeaker reads the words of Commoner in the group' $(if ($heard) { $heard.F.text -ceq 'Glad to have you with us.' } else { $false }) "$($heard.Text)" }
    }
}
