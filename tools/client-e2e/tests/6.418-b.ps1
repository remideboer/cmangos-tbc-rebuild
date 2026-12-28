# 6.418 A raid with a second player: groups, raid chat, a warning and a ready check. This is the part of Commoner.
@{
    Account = 'tester21'; Character = 'Commoner'; NeedsCommit = 'a3cbc70d'
    Seconds = 270
    Patience = 30
    Casts = $false # nobody casts a spell
    Helpers = @{ F2 = "/run AcceptGroup() StaticPopup_Hide('PARTY_INVITE')"; F3 = '/run ConfirmReadyCheck(1) ReadyCheckFrame:Hide()' }
    Watch = @{ talk = $true; member = $true; chat = $true; raid = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'ready'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @(); Observe = @{ name = 'asked'; cond = 'talk'; say = 'invite'; from = 'Raidlead'; seconds = 40; setup = 'no invitation, see 6.398' } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'group'; cond = 'member'; unit = 'Raidlead'; seconds = 20; setup = 'no group, see 6.398' } }
        @{ Keys = @(); Observe = @{ name = 'raid'; cond = 'raid'; unit = 'Raidlead'; group = 1; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'move'; cond = 'raid'; unit = 'Commoner'; group = 2; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'heard'; cond = 'talk'; say = 'raid'; from = 'Raidlead'; text = 'All together now.'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'warned'; cond = 'talk'; say = 'raid'; from = 'Raidlead'; text = 'Mind the gap.'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'check'; cond = 'talk'; say = 'readycheck'; from = 'Raidlead'; seconds = 30 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'end'; cond = 'wait'; wait = 4; seconds = 6 } }
    )
    NotProven = 'The clicks on Accept and Yes: a macro does what those buttons do'
    Judge = {
        $raid = Step 'raid'; $move = Step 'move'; $check = Step 'check'
        if (!$raid) { return }
        Check 'Commoner is in a raid with Raidlead' $raid.Met "$((Held 'raid' $raid.To).F.names)"
        if ($move) { Check 'and sees himself in group 2' $move.Met "$((Held 'raid' $move.To).F.names)" }
        if (Step 'heard') {
            $line = First @(Lines 'talk' 'from=Raidlead', 'text=All together now.')
            Check 'He reads the words of the leader in the raid chat' ([bool] ($line -and $line.Text -match '^kind=raid(_leader)?;')) "$($line.Text)"
        }
        if (Step 'warned') {
            $line = First @(Lines 'talk' 'from=Raidlead', 'text=Mind the gap.')
            Check 'and the warning as a warning' ([bool] ($line -and $line.Text -match '^kind=raid_warning;')) "$($line.Text)"
        }
        if ($check) { Check 'and is asked if he is ready' $check.Met "$((First @(Lines 'talk' 'kind=readycheck')).Text)" }
    }
}
