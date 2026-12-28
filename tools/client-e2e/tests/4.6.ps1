# 4.6 The list of the trainer for a Hero: only spells up to level 9, and a line with the XP, the price and the next tier. Before 4.7.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester2'; Character = 'Herotrain'; NeedsCommit = 'e1ab3526'; Setting = 'Hero.TrainerXp.Enable'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Ilsa Corbin' @{ F2 = '/run ClientE2E_Choose("I require warrior training.")' }
    Watch = @{ xp = $true }
    Steps = @(
        TalkTo 'Ilsa Corbin' 'trainer' '' 'F2'
        LookFor 'look' 3
    )
    NotProven = , $ClickNotTested
    Problem = {
        $look = Step 'look'
        if ($look -and "$(TextOf 'trainer' $look.To)" -match 'Next: levels 20-29') { 'the tier for levels 10-19 was bought already (4.7): only a new start of the world takes it away' }
    }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $rows = @(Rows 'trainer' $look.To); $line = "$(TextOf 'trainer' $look.To)"; $xp = (Held 'xp' $look.To).F.now
        $high = @($rows | Where-Object level -gt 9)
        Check 'The list has the spells of a warrior' (@($rows | Where-Object name -in 'Battle Shout', 'Charge', 'Rend', 'Heroic Strike').Count -ge 4) "$($rows.Count) spells"
        Check 'No spell of level 10 or higher' (!$high.Count) (($high | ForEach-Object { "$($_.name) $($_.rank) ($($_.level))" }) -join ', ')
        Check 'The line has the own XP' ($line -match '^You have (\d+) XP\.' -and [int] $Matches[1] -eq $xp) "$line (bar: $xp)"
        Check 'The line has the price of a spell' $line.Contains('A spell costs 2 XP per required level, at least 10.') $line
        Check 'The line has the next tier' $line.Contains('Next: levels 10-19, 100 XP.') $line
    }
}
