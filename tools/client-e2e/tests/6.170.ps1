# 6.170 Dire Bear Form: armor, health, a slower attack and 10 rage. 6.171: Cat Form: energy from 40 on, a fast attack, and Tiger's Fury goes
# with the next form.
@{
    Account = 'tester12'; Character = 'Shifter'; NeedsCommit = '260a714d'
    Place = @{ map = 1; x = -3689.1; y = -4506.1; radius = 12; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 120
    Patience = 30
    # Every form has its own action bar, so the keys 1 to 5 are other buttons there.
    Helpers = @{ F2 = '/cast Dire Bear Form'; F3 = '/cast Cat Form'; F4 = '/cast Tiger''s Fury'; F5 = '/cancelform' }
    Watch = @{ sheet = $true; powerType = $true; rage = $true; auras = $true; cast = $true }
    Steps = @(
        # After an earlier run the druid comes back in the last form.
        @{ Keys = @('F5'); Every = 2500; Observe = @{ name = 'no form'; cond = 'power'; kind = 0; seconds = 30; setup = 'the druid stays in a form' } }
        @{ Keys = @(); Observe = @{ name = 'self'; cond = 'wait'; wait = 14; seconds = 18 } }
        # 1 is rage, 3 is energy.
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'bear'; cond = 'power'; kind = 1; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'sheet'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('F3'); Every = 2500; Observe = @{ name = 'cat'; cond = 'power'; kind = 3; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'energy'; cond = 'wait'; wait = 7; seconds = 9 } }
        @{ Keys = @('F4'); Every = 1700; Observe = @{ name = 'fury'; cond = 'buff'; who = 'player'; spell = 'Tiger''s Fury'; seconds = 12; setup = 'no Tiger''s Fury' } }
        @{ Keys = @('F2'); Every = 2500; Observe = @{ name = 'bear again'; cond = 'power'; kind = 1; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.7; seconds = 4 } }
    )
    NotProven = 'The look of the bear and the cat; see the pictures', 'Shred behind the target', 'Travel Form (6.172), and a login as a cat (6.173)'
    Problem = {
        $bear = Step 'bear'; $first = if ($bear) { Held 'powertype' $bear.From }
        if ($first -and $first.F.kind -ne 0) { 'the druid was in a form already' }
    }
    Judge = {
        $bear = Step 'bear'; $cat = Step 'cat'
        Check 'Dire Bear Form gives a rage bar' $(if ($bear) { $bear.Met }) $(if ($bear.Met) { 'yes' } else { 'no' })
        if (!$bear -or !$bear.Met) { return }
        $self = (Held 'sheet' ($bear.From + 0.2)).F
        $sheet = Step 'sheet'; $big = if ($sheet) { (Held 'sheet' $sheet.To).F }
        # Furor gives 10; it runs down out of a fight.
        $rage = First @(Lines 'rage' | Where-Object { $_.At -ge $bear.To - 0.1 -and $_.At -le $bear.To + 1.5 -and $_.F.now -gt 0 -and $_.F.now -le 100 })
        Check 'It starts with 10 rage' $(if ($rage) { $rage.F.now -in 9, 10 } else { $false }) "$($rage.F.now)"
        Check 'The bear has more than four times the armor' $(if ($big) { $big.armor -gt 4 * $self.armor }) "$($self.armor) to $($big.armor)"
        Check 'and a fifth more health' $(if ($big) { $big.health / $self.health -ge 1.15 -and $big.health / $self.health -le 1.35 }) "$($self.health) to $($big.health)"
        Check 'It strikes every 2.5 seconds' $(if ($big) { $big.speed -eq 250 }) "$($big.speed / 100.0) s"
        if (!$cat) { return }
        Check 'Cat Form gives an energy bar' $cat.Met $(if ($cat.Met) { 'yes' } else { 'no' })
        $energy = Step 'energy'
        if (!$cat.Met -or !$energy) { return }
        $bar = @(Lines 'rage' | Where-Object { $_.At -ge $cat.To - 0.1 -and $_.At -le $energy.To -and $_.F.now -le 100 })
        # The bar of the bear can still be there for a moment.
        $start = Last @($bar | Where-Object At -le ($cat.To + 0.8))
        $full = Last $bar
        Check 'It starts with 40 energy' $(if ($start) { $start.F.now -in 40, 60 }) "$($start.F.now)"
        Check 'and fills by itself' $(if ($start) { $full.F.now -gt $start.F.now }) "$($full.F.now) after 7 s"
        $fast = (Held 'sheet' $energy.To).F
        Check 'It strikes every second' ($fast.speed -eq 100) "$($fast.speed / 100.0) s"
        $fury = First @(Spans 'buffs' 'Tiger''s Fury'); $again = Step 'bear again'
        Check 'Another form takes Tiger''s Fury away' $(if ($fury -and $again -and $again.Met -and $fury.From + 5.5 -gt $again.To) { [bool] ($fury.To -and $fury.To - $again.To -le 0.7) }) $(if ($fury.To) { 'gone {0:0.0} s after the form' -f ($fury.To - $again.To) } else { 'it stays' })
    }
}
