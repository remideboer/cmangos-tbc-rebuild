# 6.514 A companion keeps its money and its gear over a new login. Only right after 6.505 and then 6.503: it sold its gray items for
# 26 silver 47 copper, and it put on the breastplate, which gives 6 stamina: 60 health.
. (Join-Path $PSScriptRoot '..\talk.ps1')
@{
    Account = 'tester37'; Character = 'Provider'; NeedsCommit = '87bb6840'
    Seconds = 70
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Rucksack'; F3 = "/run SendAddonMessage('CompanionBar','Trade;1','WHISPER',UnitName('player'))" }
    Watch = @{ chat = $true; pet = $true; pocket = $true; previous = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        PressOnce 'F3' 'open' 4
    )
    NotProven = 'The same after a restart of the server', 'That the breastplate shows on its body: see the pictures'
    Problem = {
        $before = First (Lines 'previous')
        $open = Step 'open'
        if (!$before -or $before.F.character -ne 'Provider' -or $before.F.pet -ne 'Rucksack' -or $before.F.petfrom -notmatch '^\d+$') { 'the record before this one is not that of 6.503: run 6.505 and 6.503 first' }
        elseif ($open -and !(Lines 'pocket')) { 'the window for the trade did not open; is the add-on CompanionPartyBar there?' }
    }
    Judge = {
        $here = Step 'here'; $open = Step 'open'
        $was = (First (Lines 'previous')).F.petfrom
        if (!$here -or $was -notmatch '^\d+$') { return }
        $was = [int] $was; $now = [int] (Held 'pet' $here.To).F.max
        # Another number says nothing of the breastplate: then the health has another cause.
        Check 'Rucksack still wears the breastplate: 60 health more than before it put it on' $(if ($now -eq $was + 60) { $true } elseif ($now -eq $was) { $false }) "$was, now $now"
        if (!$open) { return }
        $pocket = Last @(Lines 'pocket')
        Check 'It still has the 26 silver 47 copper of its gray items' ($pocket.F.copper -eq 2647) "$($pocket.F.copper) copper, $($pocket.F.free) free places"
    }
}
