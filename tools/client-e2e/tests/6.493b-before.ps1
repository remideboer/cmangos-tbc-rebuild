# 6.493b First of two logins: Bidder still has the letter that 6.178 left, also after a new login. Then the world starts anew.
@{
    Account = 'tester13'; Character = 'Bidder'; NeedsCommit = '198ac38e'
    Seconds = 30
    Patience = 40
    Casts = $false
    Helpers = @{}
    Watch = @{ mail = $true }
    Steps = @(@{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 22; seconds = 25 } })
    NotProven = , 'What is in the mailbox: only a click opens it'
    Judge = {
        $look = Step 'look'
        if (!$look) { return }
        $mail = Held 'mail' $look.To
        # Without it the second login proves nothing: 6.178 did not run, or somebody opened the letter.
        Check 'The letter beside the minimap is there after a new login' $(if ($mail -and $mail.F.waiting -eq 1) { $true }) "$($mail.Text)"
    }
}
