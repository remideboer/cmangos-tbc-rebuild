# 6.216 One Polymorph at a time: the second sheep sets the first free, and that comes for the mage.
$bear = 'Young Forest Bear'; $pig = 'Longsnout'
@{
    Account = 'tester4'; Character = 'Sheepish'; NeedsCommit = '35d96bd4'
    Place = @{ map = 0; x = -9862.2; y = 703.2; radius = 6; fix = 'The start place in content/testers must be the one 20 yards from bear 80487.' }
    Seconds = 150
    Patience = 5 # both fight on: no logout, the client is closed
    # F8: the mage strikes back by itself, and that would end the Polymorph.
    Helpers = @{ F9 = "/target $bear"; F7 = "/target $pig"; F8 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; marks = $true; who = $true; own = $true; enemy = $bear }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $bear; full = 0; range = 1; seconds = 30; setup = 'no bear within the range of Polymorph' } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'first'; cond = 'debuff'; who = 'target'; spell = 'Polymorph'; seconds = 15; setup = 'the bear did not become a sheep' } }
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'other'; cond = 'target'; unit = $pig; full = 0; range = 1; seconds = 10; setup = 'no Longsnout within the range of Polymorph' } }
        @{ Keys = @('1'); Every = 2600; Observe = @{ name = 'second'; cond = 'debuff'; who = 'target'; spell = 'Polymorph'; seconds = 15; setup = 'the Longsnout did not become a sheep' } }
        @{ Keys = @('F9'); Every = 500; Observe = @{ name = 'back'; cond = 'unit'; who = 'target'; unit = $bear; seconds = 8; setup = 'the bear could not be selected again' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'free'; cond = 'clean'; who = 'target'; spell = 'Polymorph'; seconds = 3 } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'comes'; cond = 'log'; kind = 'SWING_'; by = "by=$bear"; seconds = 15 } }
        @{ Keys = @('F7'); Every = 500; Observe = @{ name = 'look'; cond = 'unit'; who = 'target'; unit = $pig; seconds = 6; setup = 'the Longsnout could not be selected again' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The look of the sheep; see the pictures'
    Problem = {
        $first = Step 'first'; $second = Step 'second'
        # It lasts 20 seconds; one that ended by itself proves nothing.
        if ($first -and $second -and $second.To - $first.To -gt 17) { 'the first sheep was over before the second' }
    }
    Judge = {
        $second = Step 'second'; $free = Step 'free'; $comes = Step 'comes'; $end = Step 'end'
        Check 'The first is itself again' $(if ($free) { $free.Met }) $(if ($free.Met) { '{0:0.0} s after the second' -f ($free.To - $second.To) } else { 'still a sheep' })
        Check 'and comes for the mage' $(if ($comes) { $comes.Met }) $(if ($comes.Met) { '{0:0.0} s later' -f ($comes.To - $free.To) } else { 'no blow' })
        if ($end) {
            $names = "$((Held 'marks' $end.To).F.names)"
            # A blow of the mage or twenty seconds end it as well.
            Check 'The second is still a sheep' $(if ($names -match 'Polymorph') { $true } elseif ($end.To - $second.To -lt 17 -and !@(Lines 'log' 'to=Longsnout', '_DAMAGE').Count) { $false }) $names
        }
    }
}
