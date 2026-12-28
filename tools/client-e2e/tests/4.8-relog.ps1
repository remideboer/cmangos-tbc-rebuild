# 4.8 After a new login the tier, the spell and the XP of the Hero are still there. Only right after 4.8.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Herotrain'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 80
    Patience = 40
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("I require warrior training.")' }
    Watch = @{ xp = $true; previous = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'trainer' '' 'F2'
        LookFor 'look' 3
    )
    NotProven = $ClickNotTested, 'The same after a restart of the server'
    Problem = { NotLearnedBefore 'Herotrain' 'Battle Shout (Rank 2)' '4.8' }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $rows = @(Rows 'trainer' $look.To); $row = Row 'trainer' $look.To 'Battle Shout' 'Rank 2'
        $before = (First (Lines 'previous')).F.xp; $now = (Held 'xp' $look.To).F.now
        Check 'The XP is the same' ($now -eq $before) "$before, now $now"
        Check 'Battle Shout rank 2 is still learned' ($row -and $row.kind -eq 'used') "$($row.kind)"
        Check 'The tier is still open' (@($rows | Where-Object { $_.level -ge 10 -and $_.kind -eq 'available' }).Count -ge 5) "$($rows.Count) spells"
    }
}
