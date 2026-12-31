# 6.537, second half: hands The Boar Hunter in after a run of 6.537 that stopped before the reward, within the same start of the world.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$quest = 'The Boar Hunter'
@{
    Account = 'tester43'; Character = 'Roaster'; NeedsCommit = 'bee2beaa'
    Seconds = 60
    Patience = 30
    Casts = $false
    Helpers = TalkKeys 'Talin Keeneye' @{ F5 = "/run ClientE2E_Choose(`"$quest`")"; F6 = '/run ClientE2E_Quest()' }
    Watch = @{ quests = $true; bag = @(2681, 769, 2934) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        TalkTo 'Talin Keeneye' 'progress' '' 'F5'
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'reward'; cond = 'window'; window = 'reward'; seconds = 12 } }
        PressOnce 'F6' 'done' 4
    )
    NotProven = $ClickNotTested, 'The cooking: see 6.537'
    Problem = {
        $load = Step 'load'
        if ($load -and (Held 'quests' $load.To).F.log -notmatch 'The Boar Hunter \[done\]') { "the quest is not complete: $((Held 'quests' $load.To).F.log)" }
        elseif (Lines 'error' 'choose a reward') { 'the script chose no reward' }
    }
    Judge = {
        $done = Step 'done'
        if (!$done) { return }
        $log = (Held 'quests' $done.To).F.log
        Check 'The quest leaves the quest log' ($log -notmatch 'The Boar Hunter') $log
        Check 'with the four meals' ((Held 'bag' $done.To).F.i2681 -eq 0) "$((Held 'bag' $done.To).F.i2681) left"
    }
}
