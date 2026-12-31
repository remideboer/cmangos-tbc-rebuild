# 6.532 With a companion out every corpse is the player's: the money and the rest, never by turns.
$enemy = 'Kobold Vermin'; $friend = 'Hauler'
@{
    Account = 'tester41'; Character = 'Gleaner'; NeedsCommit = 'b1b5e4b9'
    Seconds = 170
    Patience = 30
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = '/targetenemy'; F10 = "/petattack`n/startattack" }
    Watch = @{ chat = $true; deaths = $true; enemy = $enemy; log = $true; money = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        # The companion goes to them; the player stays, and a corpse within 15 yards is looted within five seconds.
        foreach ($n in 1..4) {
            @{ Keys = @('F9'); Every = 700; Observe = @{ name = "select $n"; cond = 'target'; unit = $enemy; full = 90; seconds = 20; setup = "no kobold number $n" } }
            @{ Keys = @('F10'); Every = 3000; Observe = @{ name = "kill $n"; cond = 'death'; unit = $enemy; count = $n; seconds = 20; setup = "kobold number $n did not die" } }
            @{ Keys = @(); Observe = @{ name = "looted $n"; cond = 'wait'; wait = 6.5; seconds = 9 } }
        }
    )
    NotProven = 'Quest items, gear that binds and full bags: AreaLootTest', 'A corpse that the player opens with a click'
    Judge = {
        if (!(Step 'looted 1')) { return }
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
