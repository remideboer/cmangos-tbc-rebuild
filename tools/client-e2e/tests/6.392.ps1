# 6.392 Cloth handed in: A Donation of Wool once, Additional Runecloth again and again. Once after a start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
# From the conversation to the end of one quest: the row, Continue, Complete Quest.
function HandIn([string] $key, [string] $name) {
    @{ Keys = @($key); Every = 4000; Observe = @{ name = "$name-items"; cond = 'window'; window = 'progress'; seconds = 10 } }
    @{ Keys = @('F3'); Every = 4000; Observe = @{ name = "$name-reward"; cond = 'window'; window = 'reward'; seconds = 10 } }
    @{ Keys = @('F3'); Every = 4000; Observe = @{ name = "$name-done"; cond = 'nowindow'; window = 'reward'; seconds = 10 } }
}
@{
    Account = 'tester20'; Character = 'Clothgiver'; NeedsCommit = 'e1ab3526'
    Seconds = 220
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Clavicus Knavingham' @{ F2 = '/run ClientE2E_Choose("A Donation of Wool")'; F3 = '/run ClientE2E_Quest()'; F4 = '/run ClientE2E_Choose("Additional Runecloth")' }
    Watch = @{ bag = @(2592, 14047) }
    Steps = @(
        TalkTo 'Clavicus Knavingham' 'gossip'
        @{ Keys = @(); Observe = @{ name = 'offer'; cond = 'entry'; window = 'gossip'; entry = '[9] A Donation of Wool'; seconds = 6; setup = 'the wool was handed in already: only a new start of the world undoes that' } }
        HandIn 'F2' 'wool'
        TalkTo 'Clavicus Knavingham' 'gossip' 2
        LookFor 'after'
        HandIn 'F4' 'first'
        TalkTo 'Clavicus Knavingham' 'gossip' 3
        HandIn 'F4' 'second'
        TalkTo 'Clavicus Knavingham' 'gossip' 4
        LookFor 'look'
    )
    NotProven = $ClickNotTested, 'The reputation that comes with it'
    Problem = { $offer = Step 'offer'; if ($offer) { $bag = (Held 'bag' $offer.From).F; if ($bag.i2592 -ne 60 -or $bag.i14047 -ne 40) { "the bags hold $($bag.i2592) wool and $($bag.i14047) runecloth, not 60 and 40" } } }
    Judge = {
        $offer = Step 'offer'; $after = Step 'after'; $third = Step 'talk3'; $look = Step 'look'
        if (!$offer) { return }
        foreach ($name in 'wool-items', 'wool-reward', 'wool-done', 'first-items', 'first-reward', 'first-done', 'second-items', 'second-reward', 'second-done') {
            $step = Step $name
            if ($step -and !$step.Met) { Check 'Every window of the quest comes' $false "waiting for $name" }
        }
        if ($after) {
            $rows = @(Rows 'gossip' $after.To)
            Check 'The 60 Wool Cloth are gone' ((Held 'bag' $after.To).F.i2592 -eq 0) (Held 'bag' $after.To).Text
            Check 'The quest for wool is gone from the list' ($rows.Count -and $rows.name -notcontains '[9] A Donation of Wool') ($rows.name -join ', ')
        }
        if ($third) { Check 'The first time takes 20 Runecloth' ((Held 'bag' $third.To).F.i14047 -eq 20) (Held 'bag' $third.To).Text }
        if ($look) {
            Check 'The second time takes the other 20' ((Held 'bag' $look.To).F.i14047 -eq 0) (Held 'bag' $look.To).Text
            Check 'The quest for runecloth is still in the list' (@(Rows 'gossip' $look.To).name -contains '[9] Additional Runecloth') (@(Rows 'gossip' $look.To).name -join ', ')
        }
    }
}
