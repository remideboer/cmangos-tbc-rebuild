# 6.397 Commoner of the Alliance and Orcspeaker of the Horde understand each other. This is the part of Orcspeaker.
@{
    Account = 'tester22'; Character = 'Orcspeaker'; NeedsCommit = '6bcc5c70'
    Seconds = 200
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = '/say Lok tar. The road was long.'; F3 = '/yell I hear you well enough!' }
    Watch = @{ talk = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'ready'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'say heard'; cond = 'talk'; say = 'say'; from = 'Commoner'; seconds = 40 } }
        @{ Keys = @(); Observe = @{ name = 'yell heard'; cond = 'talk'; say = 'yell'; from = 'Commoner'; seconds = 40 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'say'; cond = 'talk'; say = 'say'; from = 'Orcspeaker'; seconds = 15; setup = 'the own words did not come' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'yell'; cond = 'talk'; say = 'yell'; from = 'Orcspeaker'; seconds = 15; setup = 'the own yell did not come' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The words in the balloon above the head; see the pictures'
    Judge = {
        $said = First @(Lines 'talk' 'kind=say', 'from=Commoner'); $cried = First @(Lines 'talk' 'kind=yell', 'from=Commoner')
        if (Step 'say heard') { Check 'Orcspeaker reads word for word what Commoner says' $(if ($said) { $said.F.text -ceq 'Well met. The ale here is good.' } else { $false }) "$($said.Text)" }
        if (Step 'yell heard') { Check 'and what Commoner yells' $(if ($cried) { $cried.F.text -ceq 'Can you hear me from over there?' } else { $false }) "$($cried.Text)" }
    }
}
