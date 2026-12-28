# 6.273 After a new login the wolf is still in the stable, and comes back with its name and its bar. Right after 6.273.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester34'; Character = 'Wolftamer'; NeedsCommit = '7ea6af81'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Erma' @{ F4 = '/run ClientE2E_Stable(1)' }
    Watch = @{ pet = $true; petbar = $true; previous = $true }
    Steps = @(
        TalkTo 'Erma' 'stable'
        LookFor 'look' 3
        @{ Keys = @('F4'); Every = 60000; Observe = @{ name = 'out'; cond = 'pet'; on = $true; seconds = 12 } }
        LookFor 'end' 3
    )
    NotProven = $ClickNotTested, 'A restart of the world in between'
    Problem = { $before = First (Lines 'previous'); if (!$before -or $before.F.character -ne 'Wolftamer' -or $before.F.pet -in 'nil', '') { 'the last login was not 6.273 with its wolf: run that first' } }
    Judge = {
        $look = Step 'look'; $out = Step 'out'; $end = Step 'end'
        if (!$look) { return }
        $name = (First (Lines 'previous')).F.pet
        $row = First @(Rows 'stable' $look.To | Where-Object kind -eq 'place 1')
        Check 'The wolf is not beside the hunter' ((Held 'pet' $look.To).F.name -eq 'none') "$((Held 'pet' $look.To).F.name)"
        Check 'It is still in the first place' ($row -and $row.name -eq $name) $(if ($row) { $row.name } else { 'an empty place' })
        if (!$out) { return }
        Check 'It comes back' $out.Met $(if ($out.Met) { (Held 'pet' $out.To).F.name } else { WhyNot 'place 1' })
        if ($end) { Check 'with the same name and a bar' ((Held 'pet' $end.To).F.name -eq $name -and [bool] "$((Held 'petbar' $end.To).F.names)") "$((Held 'petbar' $end.To).Text)" }
    }
}
