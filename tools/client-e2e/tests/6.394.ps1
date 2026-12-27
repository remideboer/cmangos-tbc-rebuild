# 6.394 and 6.396 The list of holidays, and Greatfather Winter in Ironforge, who goes and comes back with Winter Veil.
@{
    Account = 'tester20'; Character = 'Feastgoer'; NeedsCommit = '3cd9f971'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = @{ F1 = '/say .holiday list'; F2 = '/say .holiday stop 2'; F3 = '/say .holiday start 2'; F4 = '/target Greatfather Winter'; F5 = '/cleartarget' }
    Watch = @{ chat = $true }
    # Between 15 December and 2 January the holiday runs, so it ends first. The last step leaves it running, as it was.
    Steps = @(
        @{ Keys = @('F1'); Every = 5000; Observe = @{ name = 'list'; cond = 'chat'; text = 'Running: '; seconds = 40 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'on'; cond = 'chat'; text = 'runs until the server starts again'; seconds = 15 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'there'; cond = 'target'; unit = 'Greatfather Winter'; full = 0; seconds = 15 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'off'; cond = 'chat'; text = 'is over until the server starts again'; seconds = 15 } }
        @{ Keys = @('F5', 'F4'); Every = 1500; Observe = @{ name = 'gone'; cond = 'wait'; wait = 7; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'nobody'; cond = 'gone'; seconds = 2 } }
        @{ Keys = @('F1'); Every = 5000; Observe = @{ name = 'list again'; cond = 'chat'; text = 'Running: '; seconds = 10 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'on again'; cond = 'chat'; text = 'runs until the server starts again'; seconds = 15 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'back'; cond = 'target'; unit = 'Greatfather Winter'; full = 0; seconds = 15 } }
    )
    NotProven = 'The decorations and the hats; see the pictures'
    Problem = { if (@(Lines 'chat' 'do not have access').Count) { 'this account may not use .holiday' } }
    Judge = {
        $list = Step 'list'; $there = Step 'there'; $nobody = Step 'nobody'; $again = Step 'list again'; $back = Step 'back'
        $told = { param($step) "$((Last @(Lines 'chat' 'Running: ' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To + 0.1 })).Text)" }
        if (!$list) { return }
        Check '6.396 The list has numbers and names' ((& $told $list) -match '\d+ \w+') (& $told $list)
        if ($there) { Check 'With Winter Veil Greatfather Winter sits in Ironforge' $there.Met $(if ($there.Met) { 'can be selected' } else { 'cannot be selected' }) }
        if ($nobody) { Check 'Without it he is gone' $nobody.Met $(if ($nobody.Met) { 'cannot be selected' } else { 'can still be selected' }) }
        if ($again) { Check '6.396 and the list no longer has number 2' $(if ($again.Met) { (& $told $again) -notmatch '(: |, )2 ' }) (& $told $again) }
        if ($back) { Check 'He comes back with it' $back.Met $(if ($back.Met) { 'can be selected' } else { 'cannot be selected' }) }
    }
}
