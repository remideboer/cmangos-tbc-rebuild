# 6.538 The companion of 6.538, now played itself: it wears what it got, and has the rest of its own things. Last of three, right after 6.538-relog.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester44'; Character = 'Satchel'; NeedsCommit = 'b1b5e4b9'
    Seconds = 50
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ previous = $true; kept = $true; quests = $true; buttons = $true }
    Steps = @(, (LookFor 'look' 15))
    NotProven = 'The same after a new start of the world', 'Spells, talents and mail of the companion'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Hoarder') { 'the record before this one is not of Hoarder: run 6.538 and 6.538-relog first' }
    }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $now = "$((Held 'kept' $look.To).F.all)" -split '/', 4; $things = "$($now[3])" -split ','
        Check 'It wears the Polished Scale Vest' ($things -contains '2153') $now[3]
        Check 'and has the old vest in its bags' ($things -contains '2379x1') $now[3]
        Check 'It has its two candles' ($things -contains '772x2') $now[3]
        Check 'It has its own money' ($now[2] -eq '4321') "$($now[2]) copper"
        $log = "$((Held 'quests' $look.To).F.log)"
        Check 'Its quest log is its own' ($log -match '^Kobold Candles \[open\] Large Candle: 2/8$') $log
        $bar = "$((Held 'buttons' $look.To).F.names)"
        Check 'Its buttons are its own' ($bar -match '(^|/)1:Attack' -and $bar -match '/2:Holy Light') $bar
    }
}
