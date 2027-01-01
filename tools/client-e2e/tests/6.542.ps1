# 6.542 What an enemy only carries for a quest lands in the bags, and the quest log counts it.
# Four in five Defias Thugs have a Red Burlap Bandana, and only for who has the quest. The loot comes by itself: a companion is out.
$enemy = 'Defias Thug'; $friend = 'Bagman'
@{
    Account = 'tester41'; Character = 'Tollman'; NeedsCommit = 'b1b5e4b9'
    Place = @{ map = 0; x = -9078; y = -330; radius = 4; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 180
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = "/say .companion summon $friend"; F8 = '/run ToggleQuestLog()'; F9 = '/targetenemy'; F10 = "/startattack`n/petattack" }
    Watch = @{ chat = $true; deaths = $true; quests = $true; bag = @(, 752) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        # The player stands still: a corpse within 15 yards of the player is looted within five seconds.
        @{ Keys = @('F9', 'F10'); Every = 900; Observe = @{ name = 'kills'; cond = 'death'; unit = $enemy; count = 4; seconds = 100; setup = 'fewer than four thugs died' } }
        @{ Keys = @(); Observe = @{ name = 'looted'; cond = 'wait'; wait = 6.5; seconds = 9 } }
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'log'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'A quest item in a window that the player opens with a click', 'Handing in the quest'
    Judge = {
        $log = Step 'log'
        if (!$log) { return }
        $mine = @(Lines 'chat' 'Tollman loots ')
        $corpses = @($mine | Where-Object { $_.Text -match 'loots \d+ copper' }).Count
        $got = [int] (Held 'bag' $log.To).F.i752
        # Three corpses without one: less than one time in a hundred.
        Check 'The thugs carry bandanas for the quest' $(if ($got) { $true } elseif ($corpses -ge 3) { $false }) "$got bandanas, $corpses corpses with money"
        if (!$got) { return }
        $text = "$((Held 'quests' $log.To).F.log)"
        Check 'The quest log counts them' ($text -match "Brotherhood of Thieves \[open\] Red Burlap Bandana: $got/12") $text
        $theirs = @(Lines 'chat' 'Bagman loots ')
        Check 'The companion, without the quest, gets none' (!$theirs.Count) $(if ($theirs.Count) { $theirs[0].Text } else { 'nothing' })
    }
}
