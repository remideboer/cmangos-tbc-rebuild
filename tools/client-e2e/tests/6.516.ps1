# 6.516 What an item is, read by the client: the tooltips of a weapon, of a helmet for one class with its sockets
# and of a medallion for some races, and all nine pages of a book,
# there and back (D-124). The client keeps every page it was sent, so that cache is put aside first.
# In round 35 the weapon was Lionheart Champion, which only a Master Swordsmith may wear.
# 6.545 The weapon is put on and an elixir is drunk. Every number is that of the lab database.
@{
    Account = 'tester45'; Character = 'Appraiser'; NeedsCommit = 'ded21a39'
    Seconds = 140
    Forget = @('pagetextcache.wdb')
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/equip Gorehowl'; F3 = '/use item:22824'; F4 = '/use item:2154'; F5 = '/script ItemTextNextPage()'; F6 = '/script HideUIPanel(ItemTextFrame)'; F7 = '/script ItemTextPrevPage()' }
    Watch = @{ sheet = $true; texts = @(28773, 30972, 30350); hand = $true; bag = @(22824, 28773, 2154); windows = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'armed'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'drunk'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'book'; cond = 'window'; window = 'book'; text = 'Morgan Ladimore was a great and noble knight'; seconds = 12 } }
        @{ Keys = @('F5'); Every = 2000; Observe = @{ name = 'pages'; cond = 'window'; window = 'book'; text = 'page 9 of'; seconds = 26 } }
        @{ Keys = @('F7'); Every = 2000; Observe = @{ name = 'back'; cond = 'window'; window = 'book'; text = 'page 1 of'; seconds = 26 } }
        @{ Keys = @('F6'); Every = 2000; Observe = @{ name = 'shut'; cond = 'nowindow'; window = 'book'; seconds = 8 } }
    )
    NotProven = 'The mouse over an item and a click on it: the script asks the client for the same tooltip and uses /use', 'The lines at the right of a tooltip, such as Speed'
    Judge = {
        $load = Step 'load'; $armed = Step 'armed'; $drunk = Step 'drunk'; $book = Step 'book'; $pages = Step 'pages'
        if (!$load) { return }
        $wants = @(
            @(28773, 'the weapon', @('Gorehowl', '345 - 518 Damage', '(119.9 damage per second)', '+49 Strength', '+43 Agility', '+51 Stamina', 'Durability 120 / 120')),
            @(30972, 'the helmet', @('Onslaught Battle-Helm', '1483 Armor', '+54 Strength', '+41 Agility', '+54 Stamina')),
            @(30972, 'its class', @(, 'Classes: Warrior')),
            @(30972, 'its sockets', @('Meta Socket', 'Red Socket', 'Socket Bonus')),
            @(30350, 'the races of the medallion', @('Medallion of the Alliance', 'Races: Human')))
        foreach ($want in $wants) {
            $tip = Held "text$($want[0])" $load.To
            $lacks = @($want[2] | Where-Object { $tip -and !$tip.Text.Contains($_) })
            Check "6.516 The tooltip names $($want[1])" ($tip -and !$lacks.Count) $(if (!$tip) { 'no tooltip' } elseif ($lacks.Count) { "without $($lacks -join ', '): $($tip.Text)" } else { $want[2] -join ', ' })
        }
        # No line about who may use it on something for everybody.
        $tip = Held 'text28773' $load.To
        if ($tip) { Check '6.516 The weapon is for everybody' ($tip.Text -notmatch 'Classes:|Races:') "$([regex]::Match($tip.Text, '(Classes|Races):[^/]*').Value)" }
        $a = (Held 'sheet' $load.To).F
        if ($armed) {
            $b = (Held 'sheet' $armed.To).F
            # Then the choice of the weapon is wrong, and the server did what it should.
            $refused = Last @(Lines 'error' 'required proficiency' | Where-Object { $_.At -ge $armed.From -and $_.At -le $armed.To })
            Check '6.545 The weapon goes to the hand' $(if (!$refused) { (Held 'hand' $armed.To).F.item -eq 28773 }) $(if ($refused) { $refused.Text } else { "$((Held 'hand' $armed.To).Text)" })
            Check '6.545 and gives 49 strength' $(if (!$refused) { $b.strength - $a.strength -eq 49 }) "$($a.strength) to $($b.strength)"
        }
        if ($drunk) {
            $c = (Held 'sheet' $drunk.To).F
            Check '6.545 The elixir gives 35 strength' ($c.strength - $b.strength -eq 35) "$($b.strength) to $($c.strength)"
            Check '6.545 and one of two is left' ((Held 'bag' $drunk.To).F.i22824 -eq 1) "$((Held 'bag' $drunk.To).F.i22824) left"
        }
        if ($book) { Check '6.516 The book opens on its first page' $book.Met $(if ($book.Met) { 'Morgan Ladimore was a great and noble knight' } else { "$((Last (Lines 'window')).Text)" }) }
        if ($pages) {
            $read = @(Lines 'window' | ForEach-Object { if ($_.Text -match 'name=book;.*text=page (\d+) of [^:]*: \S') { [int] $Matches[1] } } | Sort-Object -Unique)
            Check '6.516 and all nine pages can be read' ($read.Count -eq 9) "pages $($read -join ', ')"
            Check '6.516 The second page is the right one' (@(Lines 'window' | Where-Object { $_.Text -match 'page 2 of .*Uther the Lightbringer' }).Count -gt 0) 'Uther the Lightbringer'
        }
        $back = Step 'back'
        if ($pages -and $pages.Met -and $back) { Check '6.516 and back to the first page' $back.Met $(if ($back.Met) { 'page 1' } else { "$((Last (Lines 'window')).Text)" }) }
    }
}
