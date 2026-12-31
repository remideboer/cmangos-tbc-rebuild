# 6.537 Four cooked meals finish The Boar Hunter: each one counts on the screen, and Talin Keeneye takes the quest.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$quest = 'The Boar Hunter'
@{
    Account = 'tester43'; Character = 'Roaster'; NeedsCommit = 'bee2beaa'
    Seconds = 150
    Patience = 30
    Helpers = TalkKeys 'Talin Keeneye' @{ F5 = "/run ClientE2E_Choose(`"$quest`")"; F6 = '/run ClientE2E_Quest()' }
    Watch = @{ cast = $true; quests = $true; news = $true; bag = @(2681, 769, 2934) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('1'); Every = 14000; Observe = @{ name = 'fire'; cond = 'cast'; spell = 'Basic Campfire'; seconds = 30; setup = 'no campfire' } }
        foreach ($n in 1..4) {
            @{ Keys = @('2'); Every = 6000; Observe = @{ name = "dish $n"; cond = 'cast'; spell = 'Roasted Boar Meat'; seconds = 15; setup = "no dish number $n" } }
            LookFor "seen $n" 1.5
        }
        TalkTo 'Talin Keeneye' 'progress' '' 'F5'
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'reward'; cond = 'window'; window = 'reward'; seconds = 12 } }
        PressOnce 'F6' 'done' 4
    )
    NotProven = $ClickNotTested, 'The yellow question mark: see the pictures', 'The quest in a new Docker world, where it asks for twelve boars'
    Problem = {
        $load = Step 'load'
        if ($load -and (Held 'quests' $load.To).F.log -notmatch 'The Boar Hunter \[open\][^&]*Roasted Boar Meat: 0/4') { "the quest does not begin at 0/4: $((Held 'quests' $load.To).F.log)" }
        elseif (Lines 'error' 'choose a reward') { 'the script chose no reward' }
    }
    Judge = {
        $last = Step 'seen 4'
        if (!$last) { return }
        $said = @(Lines 'news' 'Roasted Boar Meat' | ForEach-Object { if ($_.Text -match '(\d+)/4') { [int] $Matches[1] } })
        Check 'The screen counts 1/4, 2/4, 3/4 and 4/4' (($said -join ',') -eq '1,2,3,4') "$($said -join ', ')"
        $log = (Held 'quests' $last.To).F.log
        Check 'The quest log says 4/4 and Complete' ($log -match 'The Boar Hunter \[done\][^&]*Roasted Boar Meat: 4/4') $log
        $reward = Step 'reward'; $done = Step 'done'
        if (!$reward) { return }
        Check 'Talin Keeneye takes the quest' $reward.Met $(if ($reward.Met) { TextOf 'reward' $reward.To } else { "Continue: $(WhyNot 'QuestFrameCompleteButton')" })
        if (!$done -or !$reward.Met) { return }
        $log = (Held 'quests' $done.To).F.log
        Check 'and it leaves the quest log' ($log -notmatch 'The Boar Hunter') $log
        Check 'with the four meals' ((Held 'bag' $done.To).F.i2681 -eq 0) "$((Held 'bag' $done.To).F.i2681) left"
    }
}
