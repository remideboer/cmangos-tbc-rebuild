# 6.414 Ritual of Summoning brings a friend of the group from far away. This is the part of Ritualist, with two companions as helpers.
@{
    Account = 'tester26'; Character = 'Ritualist'; NeedsCommit = '22698450'
    Seconds = 420
    Patience = 30
    Helpers = @{ F2 = '/invite Commoner'; F3 = '/say .companion summon Acolyte'; F4 = '/say .companion summon Chanter'; F5 = '/target [target=party1]'; F9 = '/run LeaveParty()' }
    Watch = @{ talk = $true; member = $true; chat = $true; cast = $true; bars = $true }
    Steps = @(
        # The other client starts when this one is in the world.
        @{ Keys = @('F2'); Every = 60000; WaitFor = 'ready'; Observe = @{ name = 'group'; cond = 'member'; unit = 'Commoner'; seconds = 230; setup = 'no group, see 6.398' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'first'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Acolyte was not summoned' } }
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'second'; cond = 'wait'; wait = 4; seconds = 6 } }
        # Commoner is in Goldshire, out of sight.
        @{ Keys = @('F5'); Every = 1000; Observe = @{ name = 'select'; cond = 'unit'; who = 'target'; unit = 'Commoner'; seconds = 15; setup = 'Commoner cannot be selected' } }
        @{ Keys = @('2'); Every = 600000; Observe = @{ name = 'ritual'; cond = 'channeling'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'done'; cond = 'still'; seconds = 20 } }
        # Not waiting for a word of the other one: when Commoner does not come, that is a FAIL and no setup problem.
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 75; seconds = 77 } }
        @{ Keys = @('F9'); Every = 60000; Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The portal and the pose of the companions; see the pictures'
    Problem = { if ((Step 'ritual') -and @(Lines 'chat' 'Companion summoned').Count -lt 2) { 'fewer than two companions' } }
    Judge = {
        $ritual = Step 'ritual'; $done = Step 'done'
        if (!$ritual) { return }
        Check 'The ritual begins' $ritual.Met $(if ($ritual.Met) { (First (Lines 'bars' 'channel=1')).Text } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        if ($ritual.Met -and $done) { Check 'and is over once two companions take part' ($done.Met -and $done.To - $ritual.To -le 8) $(if ($done.Met) { '{0:0.0} s' -f ($done.To - $ritual.To) } else { 'the bar runs on' }) }
    }
}
