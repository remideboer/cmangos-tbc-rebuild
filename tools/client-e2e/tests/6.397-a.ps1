# 6.397 Commoner of the Alliance and Orcspeaker of the Horde understand each other. This is the part of Commoner.
@{
    Account = 'tester21'; Character = 'Commoner'; NeedsCommit = '6bcc5c70'
    Seconds = 330
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = '/say Well met. The ale here is good.'; F3 = '/yell Can you hear me from over there?' }
    Watch = @{ talk = $true }
    Steps = @(
        # The other client starts when this one is in the world.
        @{ Keys = @('F2'); Every = 60000; WaitFor = 'ready'; Observe = @{ name = 'say'; cond = 'talk'; say = 'say'; from = 'Commoner'; seconds = 200; setup = 'the own words did not come' } }
        @{ Keys = @('F3'); Every = 60000; WaitFor = 'say heard'; Observe = @{ name = 'yell'; cond = 'talk'; say = 'yell'; from = 'Commoner'; seconds = 50; setup = 'the own yell did not come' } }
        @{ Keys = @(); Observe = @{ name = 'say heard'; cond = 'talk'; say = 'say'; from = 'Orcspeaker'; seconds = 60 } }
        @{ Keys = @(); Observe = @{ name = 'yell heard'; cond = 'talk'; say = 'yell'; from = 'Orcspeaker'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The words in the balloon above the head; see the pictures'
    Judge = {
        $said = First @(Lines 'talk' 'kind=say', 'from=Orcspeaker'); $cried = First @(Lines 'talk' 'kind=yell', 'from=Orcspeaker')
        if (Step 'say heard') { Check 'Commoner reads word for word what Orcspeaker says' $(if ($said) { $said.F.text -ceq 'Lok tar. The road was long.' } else { $false }) "$($said.Text)" }
        if (Step 'yell heard') { Check 'and what Orcspeaker yells' $(if ($cried) { $cried.F.text -ceq 'I hear you well enough!' } else { $false }) "$($cried.Text)" }
    }
}
