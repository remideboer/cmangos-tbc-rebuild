# 6.505 Companions sell their gray items when the player opens a shop. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester37'; Character = 'Provider'; NeedsCommit = '87bb6840'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Brother Danil' @{ F2 = '/say .companion summon Rucksack' }
    Watch = @{ chat = $true; money = $true; windows = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 3
        TalkTo 'Brother Danil' 'merchant'
        LookFor 'sold' 3
    )
    NotProven = $ClickNotTested, 'That the money is with Rucksack: CompanionJunkTest has it'
    Judge = {
        $sold = Step 'sold'
        if (!$sold) { return }
        $line = First (Lines 'chat' 'Rucksack sells')
        Check 'Rucksack sells its twelve gray items' ($line -and $line.Text -match 'sells 12 gray items') "$($line.Text)"
        if ($line) { Check 'for 26 silver 47 copper' ($line.Text -match 'for 26 silver 47 copper') $line.Text }
        $money = @(Lines 'money' | ForEach-Object { [int] $_.F.copper } | Select-Object -Unique)
        Check 'My own money stays the same' $(if ($money.Count) { $money.Count -eq 1 }) "$($money -join ' -> ') copper"
    }
}
