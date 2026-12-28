# 6.359 Every weapon master teaches every class every kind of weapon, and Shield. After 6.358, once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester17'; Character = 'Novice'; NeedsCommit = 'e1ab3526'; Setting = 'FreeEquipment.Enable'
    Seconds = 110
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Woo Ping' @{ F2 = '/run ClientE2E_Choose("I''d like some weapon training")'; F3 = '/run ClientE2E_Learn("One-Handed Swords")'
        F4 = '/run ClientE2E_Learn("One-Handed Maces")'; F5 = '/run ClientE2E_Learn("Shield")' }
    Watch = @{ money = $true; skill = @('Swords', 'Maces') }
    Steps = @(
        TalkTo 'Woo Ping' 'trainer' '' 'F2'
        LookFor 'list' 3
        PressOnce 'F3' 'swords' 4
        PressOnce 'F4' 'maces' 4
        PressOnce 'F5' 'shield' 4
    )
    NotProven = $ClickNotTested, 'The other weapon masters'
    Problem = {
        $list = Step 'list'
        if ($list -and @('One-Handed Swords', 'One-Handed Maces', 'Shield' | Where-Object { (Row 'trainer' $list.To $_).kind -eq 'used' }).Count) { 'the mage learned them already: only a new start of the world takes that away' }
    }
    Judge = {
        $list = Step 'list'; $end = Step 'shield'
        if (!$list) { return }
        $rows = @(Rows 'trainer' $list.To)
        $all = 'One-Handed Swords', 'Two-Handed Swords', 'One-Handed Maces', 'Two-Handed Maces', 'One-Handed Axes', 'Two-Handed Axes', 'Daggers', 'Fist Weapons', 'Polearms', 'Staves', 'Bows', 'Crossbows', 'Guns', 'Thrown', 'Wands', 'Shield'
        $missing = @($all | Where-Object { $_ -notin $rows.name })
        Check 'All 15 kinds of weapons and Shield are in the list' (!$missing.Count) $(if ($missing.Count) { "missing: $($missing -join ', ')" } else { "$($rows.Count)" })
        if (!$end) { return }
        $sum = 0
        foreach ($name in 'One-Handed Swords', 'One-Handed Maces', 'Shield') {
            $row = Row 'trainer' $list.To $name; $after = Row 'trainer' $end.To $name; $sum += $row.cost
            Check "$name is learned" ($after -and $after.kind -eq 'used') "$($after.kind), $(WhyNot $name)"
            # The trainers of Stormwind ask 5 percent less from somebody who is Friendly.
            Check "$name costs 10 silver" ($row.cost -ge 800 -and $row.cost -le 1000) "$($row.cost) copper"
        }
        Check 'The three prices are paid' ((Paid $list.To $end.To) -eq $sum) "$(Paid $list.To $end.To) of $sum copper"
        foreach ($name in 'Swords', 'Maces') {
            $skill = Last @($lines | Where-Object { $_.Kind -like 'skill*' -and $_.F.name -eq $name })
            Check "$name is among the skills" ($skill -and $skill.F.rank -ge 1) "$($skill.Text)"
        }
    }
}
