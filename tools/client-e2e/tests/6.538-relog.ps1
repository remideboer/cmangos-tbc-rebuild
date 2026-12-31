# 6.538 After a new login the player has all that it left with. Second of three, right after 6.538.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester44'; Character = 'Hoarder'; NeedsCommit = 'b1b5e4b9'
    Seconds = 75
    Patience = 40
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Satchel' }
    Watch = @{ previous = $true; kept = $true; quests = $true; buttons = $true; mail = $true; chat = $true }
    Steps = @(
        LookFor 'look' 15
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'again' 5
    )
    NotProven = 'The same after a new start of the world: that makes the test characters anew', 'What is in the letter: a mailbox takes a click', 'Spells, talents, friends and the bank'
    Problem = {
        $before = First (Lines 'previous')
        if (!$before -or $before.F.character -ne 'Hoarder' -or "$($before.F.quests)" -notmatch 'Kobold Candles' -or $before.F.quests -match 'Gold Dust' -or "$($before.F.mail)" -ne '1') { 'the record before this one is not a whole 6.538: run that first' }
    }
    Judge = {
        $look = Step 'look'; $again = Step 'again'
        if (!$look) { return }
        $before = (First (Lines 'previous')).F
        # Place, copper and items: 45678/61234/9876/2153,772x3
        $was = "$($before.kept)" -split '/', 4; $now = "$((Held 'kept' $look.To).F.all)" -split '/', 4
        Check 'The money is the same' ($now[2] -and $now[2] -eq $was[2]) "$($was[2]) and $($now[2]) copper"
        Check 'Gear and bags are the same' ($now[3] -and $now[3] -eq $was[3]) "$($was[3]) and $($now[3])"
        Check 'The place is the same' ($now[0] -and $now[0] -eq $was[0] -and $now[1] -eq $was[1]) "$($was[0])/$($was[1]) and $($now[0])/$($now[1])"
        $bar = "$((Held 'buttons' $look.To).F.names)"
        Check 'The buttons are the same' ($bar -and $bar -eq $before.buttons) "$($before.buttons) and $bar"
        Check 'The letter still waits' ((Held 'mail' $look.To).F.waiting -eq 1) "$((Held 'mail' $look.To).Text)"
        if (!$again) { return }
        # The companion counts for the quest, so the log is only the same with it.
        $log = "$((Held 'quests' $again.To).F.log)"
        Check 'The quest log is the same' ($log -and $log -eq $before.quests) "$($before.quests) and $log"
    }
}
