# 6.533 The quest log shows what the player and two companions have together. 6.535: who is sent away takes its share along.
# 6.534: they hand in together. In this order, because the last one ends the quest.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$giver = 'William Pestle'; $quest = 'Kobold Candles'
@{
    Account = 'tester42'; Character = 'Chandler'; NeedsCommit = 'bc540b17'
    Seconds = 170
    Patience = 30
    Casts = $false
    Goods = $true
    Helpers = TalkKeys $giver @{ F2 = '/say .companion summon Candlemaid'; F3 = '/say .companion summon Waxwright'
        F4 = "/run SendAddonMessage('CompanionBar','Dismiss;2','WHISPER',UnitName('player'))"; F5 = "/run ClientE2E_Choose(`"$quest`")"; F6 = '/run ClientE2E_Quest()'
        F7 = '/run HideUIPanel(QuestFrame) HideUIPanel(GossipFrame)'; F8 = '/run ToggleQuestLog()' }
    Watch = @{ quests = $true; news = $true; chat = $true; bag = @(, 772) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Candlemaid was not summoned' } }
        LookFor 'one' 3
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'second'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Waxwright was not summoned' } }
        PressOnce 'F8' 'group' 4
        PressOnce 'F8' 'shut' 1
        PressOnce 'F4' 'away' 4
        TalkTo $giver 'progress' '' 'F5'
        PressOnce 'F6' 'refused' 3
        PressOnce 'F7' 'closed' 2
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'back'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'Waxwright was not summoned again' } }
        LookFor 'again' 4
        # Without a setup reason: that this window comes at once is what the test is about.
        @{ Keys = @('F12', 'F5'); Every = 2500; Observe = @{ name = 'reward'; cond = 'window'; window = 'reward'; seconds = 20 } }
        PressOnce 'F6' 'done' 5
    )
    NotProven = $ClickNotTested, 'Which items the companions have: the world counts their stacks, and each loses the candles and gets the reward', 'The tracker beside the screen: see the pictures'
    Problem = {
        $load = Step 'load'
        if ($load -and (Held 'quests' $load.To).F.log -notmatch 'Kobold Candles \[open\] Large Candle: 5/8') { "the quest does not begin at 5/8: $((Held 'quests' $load.To).F.log)" }
    }
    Judge = {
        $log = { param([string] $step) $s = Step $step; if ($s) { "$((Held 'quests' $s.To).F.log)" } }
        if (!(Step 'group')) { return }
        $group = & $log 'group'
        Check '6.533: the quest log says 8/8 and Complete' ($group -match 'Kobold Candles \[done\] Large Candle: 8/8') $group
        if (!(Step 'away')) { return }
        $away = & $log 'away'
        Check '6.535: without Waxwright it says 7/8 and is open again' ($away -match 'Kobold Candles \[open\] Large Candle: 7/8') $away
        $refused = Step 'refused'
        if (!$refused) { return }
        $early = @(Lines 'window' 'name=reward;' | Where-Object At -le $refused.To).Count
        $press = First @(Lines 'pressed' 'what=QuestFrameCompleteButton;' | Where-Object { $_.At -ge $refused.From -and $_.At -le $refused.To })
        Check '6.535: and William Pestle does not take the quest' $(if ($early -or ($press -and $press.F.done -eq 1)) { $false } elseif ($press -and $press.F.why -eq 'grey') { $true }) $(if ($early) { 'the window with the reward came' } else { "Continue: $($press.Text)" })
        $reward = Step 'reward'; $done = Step 'done'
        if (!$reward) { return }
        $between = @(Lines 'window' 'name=progress;' | Where-Object At -ge $reward.From).Count
        Check '6.534: together again, the window with the reward opens at once' ($reward.Met -and !$between) $(if ($between) { "first the window with Continue" } elseif ($reward.Met) { TextOf 'reward' $reward.To } else { 'no window' })
        if (!$done -or !$reward.Met) { return }
        $end = & $log 'done'
        Check '6.534: the quest leaves the quest log' ($end -notmatch 'Kobold Candles') $end
        Check '6.534: I have no candle left' ((Held 'bag' $done.To).F.i772 -eq 0) "$((Held 'bag' $done.To).F.i772) left"
        $steps = @($definition.Steps | ForEach-Object { $_.Observe.name })
        $goods = { param($name, $who) $told = @([regex]::Matches($Packets, "(?m)^goods step=$($steps.IndexOf($name)) at=\d+ who=[^\r\n]*?$who/(\d+)")); if ($told.Count) { [int] $told[-1].Groups[1].Value } }
        foreach ($who in 'Candlemaid', 'Waxwright') {
            $told = [bool] (Lines 'chat' "$who completes Kobold Candles.")
            $a = & $goods 'again' $who; $b = & $goods 'done' $who
            Check "6.534: $who hands in too, and its candles are gone" $(if (!$told) { $false } elseif ($null -ne $a -and $null -ne $b) { $b -le $a }) "$(if ($told) { 'told in the chat' } else { 'not told in the chat' }), $a -> $b stacks"
        }
    }
}
