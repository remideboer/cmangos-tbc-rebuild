# 6.244 Lifebloom: three on one another heal three times as much and end with a big heal, but not when it is clicked away.
# 6.284: from bear to cat at once, and Moonfire leaves the cat by itself.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '0cd5583a'
    Seconds = 185
    Patience = 5 # Moonfire begins a fight with the dummy: no logout, the client is closed
    Helpers = @{ F2 = '/cast Dire Bear Form'; F3 = '/cast Cat Form'; F4 = '/cast [target=player] Lifebloom'; F5 = '/cancelform'; F6 = '/cast Moonfire'; F8 = '/cancelaura Lifebloom'; F9 = '/targetenemy'
        F7 = '/script PickupInventoryItem(5) PutItemInBackpack()'; F10 = '/script PickupInventoryItem(7) PutItemInBackpack()'; F11 = '/script PickupInventoryItem(8) PutItemInBackpack()'
        F12 = "/equip Heavy Clefthoof Vest`n/equip Heavy Clefthoof Leggings`n/equip Heavy Clefthoof Boots" }
    Watch = @{ log = $true; periodicHeal = $true; auras = $true; charges = @('Lifebloom'); powerType = $true; cast = $true }
    Steps = @(
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        # The server heals nobody who has all the health (SpellAuras.cpp:6866). Gear that is put on again brings no health with it.
        @{ Keys = @('F7', 'F10', 'F11'); Every = 1200; Observe = @{ name = 'bare'; cond = 'wait'; wait = 17; seconds = 20 } }
        @{ Keys = @('F12'); Every = 2500; Observe = @{ name = 'wounded'; cond = 'missing'; health = 800; seconds = 15; setup = 'the druid has all its health' } }
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'one'; cond = 'stacks'; spell = 'Lifebloom'; count = 1; seconds = 30; setup = 'no Lifebloom' } }
        @{ Keys = @(); Observe = @{ name = 'tick'; cond = 'wait'; wait = 2.3; seconds = 4 } }
        @{ Keys = @('F4'); Every = 1700; Observe = @{ name = 'three'; cond = 'stacks'; spell = 'Lifebloom'; count = 3; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'blooms'; cond = 'faded'; who = 'player'; spell = 'Lifebloom'; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
        @{ Keys = @('F4'); Every = 4000; Observe = @{ name = 'last'; cond = 'buff'; who = 'player'; spell = 'Lifebloom'; seconds = 12; setup = 'no second Lifebloom' } }
        @{ Keys = @('F8'); Every = 700; Observe = @{ name = 'away'; cond = 'faded'; who = 'player'; spell = 'Lifebloom'; seconds = 5; setup = 'Lifebloom could not be taken away' } }
        @{ Keys = @(); Observe = @{ name = 'nothing'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'bear'; cond = 'power'; kind = 1; seconds = 12; setup = 'no Dire Bear Form' } }
        @{ Keys = @(); Observe = @{ name = 'pause'; cond = 'wait'; wait = 2; seconds = 4 } }
        # One press.
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'pause again'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @('F6'); Every = 2500; Observe = @{ name = 'moonfire'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Moonfire'; by = 'by=Shifter'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Two druids with a Lifebloom each', 'The other forms'
    Judge = {
        $tick = Step 'tick'; $three = Step 'three'; $blooms = Step 'blooms'; $after = Step 'after'
        $ticks = @(Lines 'log' 'SPELL_PERIODIC_HEAL;spell=Lifebloom')
        Check 'Lifebloom grows to three' $(if ($three) { $three.Met }) (((Lines 'charges1') | ForEach-Object { $_.F.now }) -join ', ')
        $small = First @($ticks | Where-Object { $tick -and $_.At -le $tick.To })
        $big = Last @($ticks | Where-Object { $blooms -and $_.At -gt $three.To + 0.3 -and $_.At -le $blooms.To })
        Check 'Three heal three times as much as one' $(if ($small -and $big) { [math]::Abs($big.F.amount / $small.F.amount - 3) -le 0.15 }) "$($small.F.amount) and $($big.F.amount)"
        $heals = @(Lines 'log' 'SPELL_HEAL;spell=Lifebloom')
        $bloom = First @($heals | Where-Object { $blooms -and $_.At -gt $three.To })
        Check 'It ends with a heal of 600 or more' $(if ($bloom) { $bloom.F.amount -ge 600 -and [math]::Abs($bloom.At - $blooms.To) -le 1 } elseif ($after) { $false }) "$($bloom.F.amount)"
        $away = Step 'away'; $nothing = Step 'nothing'
        if ($nothing) {
            $late = @($heals | Where-Object { $_.At -gt $away.From -and $_.At -le $nothing.To }).Count
            Check 'No heal when it is clicked away' (!$late) "$late"
        }
        $cat = Step 'cat'; $moon = Step 'moonfire'; $end = Step 'end'
        if (!$cat) { return }
        Check 'From bear to cat with one press' $cat.Met $(if ($cat.Met) { '{0:0.0} s' -f ($cat.To - $cat.From) } else { "$((Last (Lines 'error')).Text)" })
        # Two forms and four Lifeblooms can take all the mana.
        $poor = $moon -and !$moon.Met -and @(Lines 'error' 'Not enough mana' | Where-Object At -ge $moon.From).Count
        Check 'Moonfire is cast' $(if ($moon -and !$poor) { $moon.Met }) $(if ($moon.Met) { 'yes' } else { "$((Last (Lines 'error')).Text)" })
        Check 'and ends the cat' $(if ($end) { (Held 'powertype' $end.To).F.kind -eq 0 }) $(if ($end) { "power $((Held 'powertype' $end.To).F.kind)" })
    }
}
