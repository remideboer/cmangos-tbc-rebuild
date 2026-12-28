# 6.389 After a new login Alchemy and its three recipes are still there. Only right after 6.389.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester20'; Character = 'Brewnovice'; NeedsCommit = 'e1ab3526'
    Seconds = 60
    Patience = 40
    Casts = $false
    Helpers = @{ F4 = '/cast Alchemy' }
    Watch = @{ previous = $true; skill = 'Alchemy' }
    Steps = @(
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'open'; cond = 'window'; window = 'trade'; seconds = 20 } }
        LookFor 'look'
    )
    NotProven = , 'The same after a restart of the server'
    Problem = { NotLearnedBefore 'Brewnovice' 'Alchemy (Apprentice)' '6.389' }
    Judge = {
        $open = Step 'open'; $look = Step 'look'
        if (!$open) { return }
        $skill = Last (Lines 'skill'); $made = @(Rows 'trade' $(if ($look) { $look.To } else { $open.To }))
        Check 'Alchemy is still at 1 of 75' ($skill -and $skill.F.rank -eq 1 -and $skill.F.max -eq 75) "$($skill.Text)"
        foreach ($name in "Elixir of Lion's Strength", 'Minor Healing Potion', 'Elixir of Minor Defense') { Check "The recipe $name is still known" ($made.name -contains $name) ($made.name -join ', ') }
    }
}
