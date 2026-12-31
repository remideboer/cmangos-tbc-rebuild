# 6.532 With a companion out every corpse is the player's: the money and the rest, never by turns.
$enemy = 'Kobold Vermin'; $friend = 'Hauler'
@{
    Account = 'tester41'; Character = 'Gleaner'; NeedsCommit = 'b1b5e4b9'
    Seconds = 170
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = '/targetenemy'; F10 = '/startattack' }
    Watch = @{ chat = $true; deaths = $true; enemy = $enemy; log = $true; money = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        # They come by themselves, several at once, so that they die beside the player: a corpse within 15 yards is looted within five seconds.
        @{ Keys = @('F9', 'F10', 'W:200'); Every = 700; Observe = @{ name = 'kills'; cond = 'death'; unit = $enemy; count = 4; seconds = 100; setup = 'fewer than four kobolds died' } }
        @{ Keys = @(); Observe = @{ name = 'looted'; cond = 'wait'; wait = 6.5; seconds = 9 } }
    )
    NotProven = 'Quest items, gear that binds and full bags: AreaLootTest', 'A corpse that the player opens with a click'
    Judge = {
        if (!(Step 'looted')) { return }
        # Every vermin carries money, so a corpse without a word of it lay too far away.
        $mine = @(Lines 'chat' 'Gleaner loots '); $theirs = @(Lines 'chat' 'Hauler loots ')
        $money = @($mine | Where-Object { $_.Text -match 'loots \d+ copper' })
        $corpses = $money.Count + @($theirs | Where-Object { $_.Text -match 'loots \d+ copper' }).Count
        Check 'The companion loots nothing' $(if ($theirs.Count) { $false } elseif ($corpses -ge 3) { $true }) $(if ($theirs.Count) { $theirs[0].Text } else { "$corpses corpses with money" })
        Check 'The player gets the money of every corpse' $(if ($corpses -ge 3) { $money.Count -eq $corpses }) "$($money.Count) of $corpses corpses"
        $told = 0; foreach ($line in $money) { if ($line.Text -match 'loots (\d+) copper') { $told += [int] $Matches[1] } }
        $got = (Last (Lines 'money')).F.copper - (First (Lines 'money')).F.copper
        Check 'and it is in the purse' $(if ($money.Count) { $got -eq $told }) "$got copper more, the chat said $told"
    }
}
