# 6.389 A new profession: Alchemy at 1 of 75, with its first three recipes. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester20'; Character = 'Brewnovice'; NeedsCommit = 'e1ab3526'
    Seconds = 90
    Patience = 30
    Casts = $false
    # F3 answers the question whether to use up a profession, when the client asks it.
    Helpers = TalkKeys 'Lilyssia Nightbreeze' @{ F2 = '/run ClientE2E_Learn("Alchemy", "Apprentice")'; F3 = '/run ClientE2E_Press("StaticPopup1Button1")'; F4 = '/cast Alchemy' }
    Watch = @{ money = $true; skill = 'Alchemy' }
    Steps = @(
        TalkTo 'Lilyssia Nightbreeze' 'trainer'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'trainer'; entry = 'Alchemy'; rank = 'Apprentice'; kind = 'available'; seconds = 6; setup = 'Alchemy cannot be learned: it was already, and only a new start of the world takes it away' } }
        @{ Keys = @('F2', 'F3'); Every = 1500; Observe = @{ name = 'learn'; cond = 'skill'; skill = 'Alchemy'; rank = 1; seconds = 12 } }
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'open'; cond = 'window'; window = 'trade'; seconds = 12 } }
        LookFor 'look'
    )
    NotProven = $ClickNotTested, 'That it is still so after a new login (6.389-relog)'
    Judge = {
        $learn = Step 'learn'; $open = Step 'open'; $look = Step 'look'
        if (!$learn) { return }
        $skill = Last (Lines 'skill'); $end = if ($look) { $look.To } elseif ($open) { $open.To } else { $learn.To }
        Check 'Alchemy is among the skills at 1 of 75' ($skill -and $skill.F.rank -eq 1 -and $skill.F.max -eq 75) $(if ($skill) { $skill.Text } else { WhyNot 'Alchemy' })
        Check 'The apprenticeship is paid' ((Paid $learn.From $end) -gt 0) "$(Paid $learn.From $end) copper"
        if (!$open) { return }
        $made = @(Rows 'trade' $end)
        foreach ($name in "Elixir of Lion's Strength", 'Minor Healing Potion', 'Elixir of Minor Defense') { Check "The recipe $name is known" ($made.name -contains $name) ($made.name -join ', ') }
    }
}
