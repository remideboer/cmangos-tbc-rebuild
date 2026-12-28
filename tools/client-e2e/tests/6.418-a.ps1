# 6.418 A raid with a second player: groups, raid chat, a warning and a ready check. This is the part of Raidlead, who leads.
@{
    Account = 'tester30'; Character = 'Raidlead'; NeedsCommit = 'a3cbc70d'
    Seconds = 400
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = '/invite Commoner'; F3 = '/run ConvertToRaid()'; F5 = '/raid All together now.'; F6 = '/rw Mind the gap.'; F7 = '/run DoReadyCheck()'; F9 = '/run LeaveParty()'
        F4 = "/run for i = 1, 2 do if GetRaidRosterInfo(i) == 'Commoner' then SetRaidSubgroup(i, 2) end end" }
    Watch = @{ talk = $true; member = $true; chat = $true; raid = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 60000; WaitFor = 'ready'; Observe = @{ name = 'group'; cond = 'member'; unit = 'Commoner'; seconds = 230; setup = 'no group, see 6.398' } }
        @{ Keys = @('F3'); Every = 60000; WaitFor = 'group'; Observe = @{ name = 'raid'; cond = 'raid'; unit = 'Commoner'; group = 1; seconds = 30 } }
        @{ Keys = @('F4'); Every = 60000; WaitFor = 'raid'; Observe = @{ name = 'move'; cond = 'raid'; unit = 'Commoner'; group = 2; seconds = 25 } }
        @{ Keys = @('F5'); Every = 60000; WaitFor = 'move'; Observe = @{ name = 'talk'; cond = 'talk'; say = 'raid'; from = 'Raidlead'; text = 'All together now.'; seconds = 25; setup = 'the own words did not come' } }
        @{ Keys = @('F6'); Every = 60000; WaitFor = 'heard'; Observe = @{ name = 'warn'; cond = 'talk'; say = 'raid'; from = 'Raidlead'; text = 'Mind the gap.'; seconds = 25; setup = 'the own warning did not come' } }
        @{ Keys = @('F7'); Every = 60000; WaitFor = 'warned'; Observe = @{ name = 'answer'; cond = 'talk'; say = 'ready'; from = 'Commoner'; seconds = 45 } }
        @{ Keys = @(); Observe = @{ name = 'stay'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F9'); Every = 60000; Observe = @{ name = 'end'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Dragging in the raid window: a macro does what that does', 'The look of the raid window and the warning; see the pictures'
    Judge = {
        $raid = Step 'raid'; $move = Step 'move'; $answer = Step 'answer'
        if (!$raid) { return }
        Check 'The group becomes a raid' $raid.Met "$((Held 'raid' $raid.To).F.names)"
        if (!$raid.Met -or !$move) { return }
        Check 'Commoner goes to group 2' $move.Met "$((Held 'raid' $move.To).F.names)"
        if (!$answer) { return }
        $said = First @(Lines 'talk' 'kind=ready;', 'from=Commoner')
        Check 'The ready check says that Commoner is ready' $(if ($said) { $said.F.text -eq 1 } else { $false }) "$($said.Text)"
    }
}
