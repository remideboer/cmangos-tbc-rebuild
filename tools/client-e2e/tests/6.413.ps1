# 6.413 Ritual of Refreshment with two companions: they take part by themselves, and the ritual is done.
@{
    Account = 'tester26'; Character = 'Tablemage'; NeedsCommit = '22698450'
    Seconds = 130
    Patience = 30
    Helpers = @{ F2 = '/say .companion summon Acolyte'; F3 = '/say .companion summon Chanter' }
    Watch = @{ chat = $true; cast = $true; bars = $true }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'first'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'Acolyte was not summoned' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'second'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('1'); Every = 600000; Observe = @{ name = 'ritual'; cond = 'channeling'; seconds = 12 } }
        # A companion comes after 1.5 seconds and the other one 1.5 seconds later; alone the bar runs for much longer.
        @{ Keys = @(); Observe = @{ name = 'done'; cond = 'still'; seconds = 20 } }
        # For the pictures.
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The table that stands there; see the pictures', 'The pose of the companions', 'A click on the table (by hand, 6.413b)'
    Problem = { if ((Step 'ritual') -and @(Lines 'chat' 'Companion summoned').Count -lt 2) { 'fewer than two companions' } }
    Judge = {
        $ritual = Step 'ritual'; $done = Step 'done'
        if (!$ritual) { return }
        Check 'The ritual begins' $ritual.Met $(if ($ritual.Met) { (First (Lines 'bars' 'channel=1')).Text } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        if (!$ritual.Met -or !$done) { return }
        $bar = Last @(Lines 'bars' 'channel=1' | Where-Object { $_.At -le $done.To })
        $lasted = $done.To - $ritual.To; $left = $(if ($bar) { [int] $bar.F.ends / 100 - $done.To })
        Check 'Two companions end it long before the bar is empty' $(if (!$done.Met) { $false } elseif ($bar) { $lasted -ge 1.5 -and $lasted -le 8 -and $left -ge 5 }) $(if ($done.Met) { '{0:0.0} s, with {1:0.0} s left' -f $lasted, $left } else { 'the bar runs on' })
        # A step or an error ends a ritual too. What the client says at the login is not about it.
        $stopped = @(Lines 'cast' 'interrupted') + @(Lines 'error' | Where-Object { $_.At -ge $ritual.From -and $_.At -le $done.To })
        Check 'and nothing broke it off' (!$stopped.Count) $(($stopped | ForEach-Object Text) -join ', ')
    }
}
