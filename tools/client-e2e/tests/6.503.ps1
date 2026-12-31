# 6.503 A companion puts on better gear that it gets, and 6.504 it asks first when that becomes soulbound. After 6.502, once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$bar = { param($text) "/run SendAddonMessage('CompanionBar','$text','WHISPER',UnitName('player'))" }
@{
    Account = 'tester37'; Character = 'Provider'; NeedsCommit = '87bb6840'
    Seconds = 110
    Patience = 30
    Casts = $false
    Goods = $true
    Helpers = @{ F2 = '/say .companion summon Rucksack'; F3 = (& $bar 'Trade;1'); F4 = '/run ClientE2E_Give(2153, "trade")'; F5 = '/run ClientE2E_Press("CompanionPartyBarTradeAccept")'
        F6 = '/run ClientE2E_Give(2870, "trade")'; F7 = (& $bar 'WearUpgrades;1') }
    Watch = @{ items = @{ used = 2153; made = 2870 }; cursor = $true; chat = $true; pet = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        LookFor 'here' 5
        PressOnce 'F3' 'open' 3
        @{ Keys = @('F4'); Every = 900; Observe = @{ name = 'vest'; cond = 'wait'; wait = 4; seconds = 7 } }
        PressOnce 'F5' 'worn' 5
        PressOnce 'F3' 'again' 3
        @{ Keys = @('F6'); Every = 900; Observe = @{ name = 'plate'; cond = 'wait'; wait = 4; seconds = 7 } }
        PressOnce 'F5' 'waits' 5
        PressOnce 'F7' 'allowed' 4
    )
    NotProven = 'That the new vest shows on its body: see the pictures', 'A click on Wear upgrades in the menu of the portrait; the script sends what that click sends'
    Problem = {
        $gone = First @(Lines 'pressed' @('done=0') | Where-Object { $_.F.what -match '^give |^CompanionPartyBar' })
        $worn = Step 'worn'; $waits = Step 'waits'
        if ($gone) { "$($gone.F.what): $($gone.F.why); is the new add-on CompanionPartyBar there?" }
        elseif ($worn -and (Held 'items' $worn.To).F.used -ne 0) { 'Rucksack did not get the vest' }
        elseif ($waits -and (Held 'items' $waits.To).F.made -ne 0) { 'Rucksack did not get the breastplate' }
    }
    Judge = {
        $told = { param($text, $step) First @(Lines 'chat' $text | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To + 0.5 }) }
        $worn = Step 'worn'; $waits = Step 'waits'; $allowed = Step 'allowed'
        if (!$worn) { return }
        $line = & $told 'Rucksack puts on Polished Scale Vest.' $worn
        Check 'Rucksack puts on the Polished Scale Vest' ([bool] $line) $(if ($line) { $line.Text } else { 'the chat said nothing of it' })
        if (!$waits) { return }
        $line = & $told 'Rucksack could use Shining Silver Breastplate, but it becomes soulbound.' $waits
        Check 'It says that the breastplate becomes soulbound' ([bool] $line) $(if ($line) { $line.Text } else { 'the chat said nothing of it' })
        Check 'and does not wear it without my leave' (!(Lines 'chat' 'puts on Shining Silver Breastplate' | Where-Object { $_.At -ge $waits.From -and $_.At -le $waits.To })) ''
        if (!$allowed) { return }
        $line = & $told 'Rucksack puts on Shining Silver Breastplate.' $allowed
        Check 'After my leave it wears the breastplate' ([bool] $line) $(if ($line) { $line.Text } else { 'the chat said nothing of it' })
    }
}
