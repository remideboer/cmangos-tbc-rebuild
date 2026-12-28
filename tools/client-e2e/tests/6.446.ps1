# 6.446 Grumnus Steelshaper teaches a blacksmith of 230 the Truesilver Gauntlets: the Train button works. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester31'; Character = 'Smithling'; NeedsCommit = '7b4767fb'
    Seconds = 80
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Grumnus Steelshaper' @{ F2 = '/run ClientE2E_Learn("Truesilver Gauntlets")'; F3 = '/run ClientE2E_Choose("I require training.")' }
    Watch = @{ skill = 'Blacksmithing'; money = $true }
    Steps = @(
        # He has a quest too, so he shows a menu first.
        TalkTo 'Grumnus Steelshaper' 'trainer' -then 'F3'
        LookFor 'list' 3
        PressOnce 'F2' 'learn' 5
    )
    NotProven = $ClickNotTested, 'That Apprentice Blacksmith can be learned here: he offers training only to a blacksmith, who has it already. 6.445 learns a new profession elsewhere', 'The spells for armorsmiths only'
    Problem = {
        $list = Step 'list'
        if ($list -and (Row 'trainer' $list.To 'Truesilver Gauntlets').kind -eq 'used') { 'the gauntlets were learned already: only a new start of the world takes them away' }
        elseif ($list -and (Held 'skill' $list.To).F.rank -ne 230) { "Blacksmithing does not begin at 230: $((Held 'skill' $list.To).Text)" }
    }
    Judge = {
        $list = Step 'list'; $learn = Step 'learn'
        if (!$learn) { return }
        $row = Row 'trainer' $list.To 'Truesilver Gauntlets'
        Check 'The gauntlets are for sale' ($row -and $row.kind -eq 'available') "$($row.kind)"
        Check 'The Train button is not grey' (Pressed 'Truesilver Gauntlets') (WhyNot 'Truesilver Gauntlets')
        $after = Row 'trainer' $learn.To 'Truesilver Gauntlets'
        Check 'After it they are grey in the window' ($after -and $after.kind -eq 'used') "$($after.kind)"
        $paid = Paid $learn.From $learn.To
        Check 'It costs what the window said' ($row -and $paid -eq $row.cost -and $paid -gt 0) "$paid copper, the window said $($row.cost)"
        $plate = Row 'trainer' $list.To 'Truesilver Breastplate'
        Check 'The breastplate, for 245, is still too hard' ($plate -and $plate.kind -eq 'unavailable') "$($plate.kind)"
    }
}
