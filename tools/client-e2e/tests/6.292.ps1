# 6.292 Life Tap of a warlock as companion: from its bar, and never by itself.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = '8900e962'
    Seconds = 160
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Lifetap'; F7 = '/petattack'; F9 = '/targetenemy'; F8 = '/click PetActionButton4' }
    Watch = @{ log = $true; chat = $true; ally = 'Lifetap'; pet = $true; petMana = $true; petbar = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 2500; Observe = @{ name = 'fight'; cond = 'ally'; by = 'by=Lifetap'; seconds = 40; setup = 'the companion did not cast' } }
        @{ Keys = @('F7'); Every = 60000; Observe = @{ name = 'drain'; cond = 'wait'; wait = 25; seconds = 27 } }
        # An order waits for the spell that the companion casts.
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'tap'; cond = 'wait'; wait = 7; seconds = 9 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 15; seconds = 17 } }
    )
    NotProven = 'The number of the blue text over the companion'
    Problem = {
        $tap = Step 'tap'
        if ($tap) {
            $names = "$((Held 'petbar' $tap.From).F.names)"
            if ($names -notmatch 'Life Tap') { "Life Tap is not on the bar of the companion: $names" }
            elseif ((Held 'petmana' $tap.From).F.now -gt (Held 'petmana' (Step 'fight').From).F.now - 600) { 'the companion used no mana' }
        }
    }
    Judge = {
        $tap = Step 'tap'
        if (!$tap -or !$tap.Met) { return }
        # What it gets back by itself is much less at a time.
        $rises = @(); $last = $null
        foreach ($line in Lines 'petmana' | Where-Object { $_.At -ge (Step 'fight').From }) {
            if ($null -ne $last -and $line.F.now - $last -gt 300) { $rises += $line }
            $last = $line.F.now
        }
        $own = @($rises | Where-Object { $_.At -lt $tap.From -or $_.At -gt $tap.To })
        $mine = First @($rises | Where-Object { $_.At -ge $tap.From -and $_.At -le $tap.To })
        Check 'The click gives it mana' ([bool] $mine) "$((Held 'petmana' $tap.From).F.now) before the click$(if ($mine) { ", $($mine.F.now) after" })"
        if ($mine) {
            $before = (Held 'pet' $tap.From).F.health; $after = (Held 'pet' $tap.To).F.health
            Check 'and takes health' ($after -le $before - 5) "$before% to $after%"
        }
        Check 'It never does that by itself' (!$own.Count) "$($own.Count) times"
    }
}
