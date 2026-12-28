# 6.417 Save party remembers a raid of ten, and Summon party brings all nine back.
$ten = & (Join-Path $PSScriptRoot '..\raid-of-ten.ps1')
$menu = { param($what) "/run SendAddonMessage('CompanionBar', '$what', 'WHISPER', UnitName('player'))" }
@{
    Account = 'tester30'; Character = 'Raidlead'; NeedsCommit = 'a3cbc70d'
    Seconds = 160
    Patience = 30
    Casts = $false
    Company = $true
    Ten = $ten
    Helpers = $ten.Helpers + @{ F5 = (& $menu 'SaveParty'); F6 = (& $menu 'DismissAll'); F7 = (& $menu 'SummonParty') }
    Watch = @{ chat = $true }
    Steps = $ten.Steps + @(
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'save'; cond = 'chat'; text = 'Party saved'; seconds = 10 } }
        @{ Keys = @('F6'); Every = 60000; Observe = @{ name = 'gone'; cond = 'wait'; wait = 5; seconds = 7 } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'back'; cond = 'wait'; wait = 10; seconds = 12 } }
    )
    NotProven = 'The clicks in the menu of a portrait: the messages behind them are the same'
    Problem = { if (Step 'save') { $there = & $definition.Ten.There 'nine'; if (!$there -or $there.Count -ne 9) { 'fewer than nine companions, see 6.415' } } }
    Judge = {
        $ten = $definition.Ten; $save = Step 'save'
        if (!$save) { return }
        Check 'The raid is saved' $save.Met "$((Last @(Lines 'chat')).Text)"
        if (!$save.Met -or !(Step 'gone')) { return }
        $gone = & $ten.There 'gone'
        Check 'Dismiss all sends everybody home' $(if ($null -ne $gone) { !$gone.Count }) "$($gone.Count) left"
        if (!(Step 'back')) { return }
        $back = & $ten.There 'back'
        Check 'Summon party brings back all nine' $(if ($null -ne $back) { $back.Count -eq 9 }) "$($back.Count): $($back -join ', ')"
    }
}
