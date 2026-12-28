# 6.466 A paladin learns Judgement and then the next ranks of Seal of Righteousness, one after the other. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester29'; Character = 'Unschooled'; NeedsCommit = 'e1ab3526'
    Seconds = 130
    Patience = 30
    Helpers = TalkKeys 'Lord Grayson Shadowbreaker' @{ F2 = '/run ClientE2E_Choose("I would like to train further in the ways of the Light.")'; F3 = '/run ClientE2E_Learn("Judgement")'
        F4 = '/run ClientE2E_Learn("Seal of Righteousness", "Rank 2")'; F5 = '/run ClientE2E_Learn("Seal of Righteousness", "Rank 3")' }
    Watch = @{ cast = $true; known = @('Seal of Righteousness', 'Judgement') }
    Steps = @(
        TalkTo 'Lord Grayson Shadowbreaker' 'trainer' '' 'F2'
        LookFor 'list' 3
        PressOnce 'F3' 'judgement' 4
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'seal'; cond = 'cast'; spell = 'Seal of Righteousness'; seconds = 10 } }
        PressOnce 'F4' 'rank2' 4
        PressOnce 'F5' 'rank3' 4
    )
    NotProven = $ClickNotTested, 'That it is still so after a new login (6.466-relog)'
    Problem = { $list = Step 'list'; if ($list -and (Row 'trainer' $list.To 'Judgement').kind -eq 'used') { 'Judgement was learned already: only a new start of the world takes it away' } }
    Judge = {
        $list = Step 'list'; $judgement = Step 'judgement'; $seal = Step 'seal'; $two = Step 'rank2'; $three = Step 'rank3'
        if (!$list) { return }
        $kind = { param($at, $rank) "$((Row 'trainer' $at 'Seal of Righteousness' $rank).kind)" }
        Check 'Judgement can be learned' ((Row 'trainer' $list.To 'Judgement').kind -eq 'available') "$((Row 'trainer' $list.To 'Judgement').kind)"
        Check 'Seal of Righteousness of level 10 is red before that' ((& $kind $list.To 'Rank 2') -eq 'unavailable') (& $kind $list.To 'Rank 2')
        if ($judgement) {
            $book = @("$((Held 'known' $judgement.To).F.names)" -split '/')
            Check 'Judgement is learned' ($book -contains 'Judgement') "$($book -join ', '), $(WhyNot 'Judgement')"
            Check 'There is still one Seal of Righteousness in the book' (@($book | Where-Object { $_ -eq 'Seal of Righteousness' }).Count -eq 1) ($book -join ', ')
            Check 'Seal of Righteousness of level 10 is green now' ((& $kind $judgement.To 'Rank 2') -eq 'available') (& $kind $judgement.To 'Rank 2')
        }
        if ($seal) { Check 'The button on the bar still works' $seal.Met (@(Lines 'error' | Where-Object At -ge $seal.From | ForEach-Object Text) -join ', ') }
        if ($two) {
            Check 'The one of level 10 is learned' ((& $kind $two.To 'Rank 2') -eq 'used') (& $kind $two.To 'Rank 2')
            Check 'The one of level 18 is green now' ((& $kind $two.To 'Rank 3') -eq 'available') (& $kind $two.To 'Rank 3')
        }
        if ($three) { Check 'The one of level 18 is learned' ((& $kind $three.To 'Rank 3') -eq 'used') (& $kind $three.To 'Rank 3') }
    }
}
