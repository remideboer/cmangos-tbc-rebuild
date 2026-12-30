# 6.493b Second of two logins, after a new start of the world: that made Bidder anew, and the new one does not get the mail of the old one (D-95).
@{
    Account = 'tester13'; Character = 'Bidder'; NeedsCommit = '198ac38e'
    Seconds = 30
    Patience = 40
    Casts = $false
    NewStart = $true
    WorldLog = 'is not loaded'
    Helpers = @{}
    Watch = @{ mail = $true; previous = $true }
    Steps = @(@{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 22; seconds = 25 } })
    NotProven = 'Friends, quests and spells of the old character', 'A character that the player deletes in the client: that is 6.493'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Bidder' -or "$($before.F.mail)" -ne '1') { 'the last login showed no letter: run 6.178 and 6.493b-before first' }
        elseif ($Packets -notmatch 'server up minutes=(\d+)') { 'nobody saw since when the world runs' }
        elseif ([int] $Matches[1] -gt [int] $before.F.minutes) { 'the world was not started anew since 6.493b-before' }
    }
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $letters = @(Lines 'mail' | Where-Object { $_.F.waiting -eq 1 })
        $mail = Held 'mail' $look.To
        Check 'The new character has no mail' $(if ($letters.Count) { $false } elseif ($mail) { $true }) "$($mail.Text)"
        $new = if ($Packets -match 'server log new=(\d+)') { [int] $Matches[1] }
        Check 'The server read the whole character' $(if ($null -ne $new) { $new -eq 0 }) "$new lines with 'is not loaded' in world.log"
    }
}
