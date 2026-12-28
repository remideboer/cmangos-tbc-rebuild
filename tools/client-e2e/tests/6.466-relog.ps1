# 6.466 After a new login the paladin still knows Judgement and three ranks of Seal of Righteousness. Only right after 6.466.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester29'; Character = 'Unschooled'; NeedsCommit = 'e1ab3526'
    Seconds = 90
    Patience = 40
    Helpers = TalkKeys 'Lord Grayson Shadowbreaker' @{ F2 = '/run ClientE2E_Choose("I would like to train further in the ways of the Light.")' }
    Watch = @{ cast = $true; previous = $true }
    Steps = @(
        TalkTo 'Lord Grayson Shadowbreaker' 'trainer' '' 'F2'
        LookFor 'look' 3
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'seal'; cond = 'cast'; spell = 'Seal of Righteousness'; seconds = 10 } }
    )
    NotProven = $ClickNotTested, 'The same after a restart of the server'
    Problem = { NotLearnedBefore 'Unschooled' 'Seal of Righteousness (Rank 3)' '6.466' }
    Judge = {
        $look = Step 'look'; $seal = Step 'seal'
        if (!$look) { return }
        Check 'Judgement is still learned' ((Row 'trainer' $look.To 'Judgement').kind -eq 'used') "$((Row 'trainer' $look.To 'Judgement').kind)"
        foreach ($rank in 'Rank 2', 'Rank 3') { $row = Row 'trainer' $look.To 'Seal of Righteousness' $rank; Check "Seal of Righteousness $rank is still learned" ($row -and $row.kind -eq 'used') "$($row.kind)" }
        if ($seal) { Check 'The button on the bar works' $seal.Met (@(Lines 'error' | Where-Object At -ge $seal.From | ForEach-Object Text) -join ', ') }
    }
}
