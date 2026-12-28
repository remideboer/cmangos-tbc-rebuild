# 6.108 Piter Verance repairs a broken sword and a broken breastplate. The numbers of the character window follow at once.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester9'; Character = 'Wornout'; NeedsCommit = '7ea6af81'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Piter Verance' @{ F2 = '/run RepairAllItems()' }
    Watch = @{ sheet = $true; money = $true }
    Steps = @(
        TalkTo 'Piter Verance' 'merchant'
        LookFor 'before' 2
        PressOnce 'F2' 'after' 5
    )
    NotProven = $ClickNotTested, 'A click on the button Repair All; the script calls the function of that button'
    Problem = {
        $before = Step 'before'
        if ($before -and (Held 'sheet' $before.To).F.low -gt 150) { 'the sword is whole already: only a new start of the world breaks it' }
    }
    Judge = {
        $before = Step 'before'; $after = Step 'after'
        if (!$before) { return }
        $was = (Held 'sheet' $before.To).F
        Check 'Broken: about 6287 armor' ([math]::Abs($was.armor - 6287) -le 20) "$($was.armor)"
        Check 'Broken: 74 to 76 damage' ([math]::Abs($was.low - 74) -le 2 -and [math]::Abs($was.high - 76) -le 2) "$($was.low) to $($was.high)"
        if (!$after) { return }
        $now = (Held 'sheet' $after.To).F
        Check 'The repair costs money' ((Paid $before.To $after.To) -gt 0) "$(Paid $before.To $after.To) copper"
        Check 'Repaired: 1450 armor more' ($now.armor - $was.armor -eq 1450) "$($now.armor - $was.armor) more"
        Check 'Repaired: about 231 to 344 damage' ([math]::Abs($now.low - 231) -le 5 -and [math]::Abs($now.high - 344) -le 5) "$($now.low) to $($now.high)"
    }
}
