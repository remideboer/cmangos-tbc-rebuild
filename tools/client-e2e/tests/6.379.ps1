# 6.379 Calvin Montague attacks who takes A Rogue's Deal, gives up instead of dying, also after one heavy blow, and then has the reward.
. (Join-Path $PSScriptRoot '..\talk.ps1')
$enemy = 'Calvin Montague'; $title = "A Rogue's Deal"
@{
    Account = 'tester18'; Character = 'Dealbreaker'; NeedsCommit = '7ea6af81'
    Seconds = 140
    Patience = 30
    Casts = $false
    Helpers = TalkKeys $enemy @{ F2 = "/run ClientE2E_Choose(`"$title`")"; F3 = '/run ClientE2E_Quest()'; F7 = '/startattack' }
    Watch = @{ log = $true; combat = $true; deaths = $true; xp = $true; money = $true; own = $true; enemy = $enemy }
    Steps = @(
        TalkTo $enemy 'gossip'
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'offer'; cond = 'window'; window = 'detail'; seconds = 12; setup = 'he does not offer the quest: only a new start of the world gives it back' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'attacks'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; to = 'to=Dealbreaker'; seconds = 15 } }
        @{ Keys = @('F7'); Every = 1500; Observe = @{ name = 'blow'; cond = 'log'; kind = 'SWING_DAMAGE'; by = 'by=Dealbreaker'; to = "to=$enemy"; seconds = 20; setup = 'the character did not hit him' } }
        LookFor 'gives up' 3
        # He is a friend now: this key may not do anything any more.
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'spared'; cond = 'wait'; wait = 8; seconds = 10 } }
        LookFor 'rest' 14
        TalkTo $enemy 'gossip' '2'
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'reward'; cond = 'window'; window = 'reward'; seconds = 12 } }
        PressOnce 'F3' 'done' 4
    )
    NotProven = $ClickNotTested, 'That he kneels; see the pictures', 'A character of his own level, who needs several blows'
    Judge = {
        $attacks = Step 'attacks'; $up = Step 'gives up'; $spared = Step 'spared'; $reward = Step 'reward'; $rest = Step 'rest'; $done = Step 'done'
        if (!$attacks) { return }
        Check 'He attacks' $attacks.Met $(if ($attacks.Met) { 'a blow' } else { WhyNot 'QuestFrameAcceptButton' })
        if (!$up) { return }
        $dead = @(Lines 'death' $enemy).Count
        Check 'He does not die' (!$dead) $(if ($dead) { 'dead' } else { 'he lives' })
        if (!$spared) { return }
        Check 'He gives up: the fight is over' ((Held 'combat' $spared.To).F.on -eq 0) "$((Held 'combat' $spared.To).Text)"
        $late = @(Lines 'log' "to=$enemy" | Where-Object { $_.At -gt $up.To -and $_.At -le $spared.To -and $_.Text -match '^SWING_' })
        Check 'He cannot be attacked after that' (!$late.Count) "$($late.Count) blows"
        if (!$reward) { return }
        Check 'The quest is done and he has the reward' $reward.Met $(if ($reward.Met) { TextOf 'reward' $reward.To } else { WhyNot $title })
        # 25 copper, and 2 for the experience that a level 70 does not get for a grey quest (QuestXp.moneyAtCap).
        if ($done) { Check 'The reward is 27 copper' ((Paid $rest.To $done.To) -eq -27) "$(-(Paid $rest.To $done.To)) copper" }
    }
}
