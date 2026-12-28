# 6.24 A higher rank of a spell on the bar: Lyria Du Lac teaches Heroic Strike rank 2. The button gets that rank, and the book has one line.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester34'; Character = 'Recruit'; NeedsCommit = '7ea6af81'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Lyria Du Lac' @{ F2 = '/run ClientE2E_Choose("I require warrior")'; F3 = '/run ClientE2E_Learn("Heroic Strike", "Rank 2")' }
    Watch = @{ money = $true; known = , 'Heroic Strike'; action = 2 }
    Steps = @(
        TalkTo 'Lyria Du Lac' 'trainer' '' @('F2')
        LookFor 'list' 3
        PressOnce 'F3' 'learn' 5
    )
    NotProven = , $ClickNotTested
    Problem = {
        $list = Step 'list'
        if ($list) {
            $row = Row 'trainer' $list.To 'Heroic Strike' 'Rank 2'
            if ($row.kind -eq 'used' -or (Held 'action' $list.To).F.rank -ne 'Rank 1') { 'learned already: only a new start of the world takes it away' }
        }
    }
    Judge = {
        $list = Step 'list'; $learn = Step 'learn'
        if (!$learn) { return }
        $row = Row 'trainer' $list.To 'Heroic Strike' 'Rank 2'
        Check 'Rank 2 can be learned' ($row -and $row.kind -eq 'available') "$($row.kind)"
        Check 'The button Train is not grey' (Pressed 'Heroic Strike') (WhyNot 'Heroic Strike')
        $after = Row 'trainer' $learn.To 'Heroic Strike' 'Rank 2'
        Check 'Rank 2 is learned' ($after -and $after.kind -eq 'used') "$($after.kind)"
        Check 'It costs what the window says' ($row -and (Paid $list.To $learn.To) -eq $row.cost) "$(Paid $list.To $learn.To) copper, the window said $($row.cost)"
        $button = Held 'action' $learn.To
        Check 'The button on the bar is rank 2' ($button.F.name -eq 'Heroic Strike' -and $button.F.rank -eq 'Rank 2') "$($button.Text)"
        $book = "$((Held 'known' $learn.To).F.names)"
        Check 'The book has Heroic Strike once' ($book -eq 'Heroic Strike') $book
    }
}
