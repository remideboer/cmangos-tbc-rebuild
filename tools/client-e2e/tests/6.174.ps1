# 6.174 Another stance keeps at most 10 rage; Defensive Stance takes 10% of the damage, Berserker Stance gives 3% critical strike.
@{
    Account = 'tester12'; Character = 'Stances'; NeedsCommit = '260a714d'
    Place = @{ map = 1; x = -3688.1; y = -4506.1; radius = 5; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 110
    Patience = 30
    Helpers = @{}
    Watch = @{ sheet = $true; rage = $true; stance = $true; cast = $true; auras = $true }
    Steps = @(
        @{ Keys = @('1'); Every = 2500; Observe = @{ name = 'battle'; cond = 'stance'; form = 1; seconds = 30; setup = 'not in Battle Stance' } }
        @{ Keys = @('4'); Every = 2500; Observe = @{ name = 'rage'; cond = 'buff'; who = 'player'; spell = 'Bloodrage'; seconds = 15; setup = 'no Bloodrage' } }
        @{ Keys = @(); Observe = @{ name = 'more'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'defensive'; cond = 'stance'; form = 2; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'sheet'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('3'); Every = 2500; Observe = @{ name = 'berserker'; cond = 'stance'; form = 3; seconds = 12 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The threat of each stance (6.36)', 'Tactical Mastery, a talent that keeps more rage'
    Problem = {
        $turn = Step 'defensive'
        if ($turn -and (Held 'rage' $turn.From).F.now -le 11) { 'not more than 11 rage before the change' }
    }
    Judge = {
        $first = Step 'defensive'; $second = Step 'berserker'
        foreach ($turn in @{ Name = 'Defensive Stance'; Step = $first }, @{ Name = 'Berserker Stance'; Step = $second }) {
            $s = $turn.Step
            $old = if ($s) { Last @(Lines 'rage' | Where-Object At -lt ($s.To - 0.3)) }
            # Bloodrage goes on: one more each second.
            $new = if ($s -and $s.Met) { @(Lines 'rage' | Where-Object { $_.At -ge $s.To - 0.3 -and $_.At -le $s.To + 0.7 } | Sort-Object { $_.F.now })[0] }
            Check "$($turn.Name) keeps at most 10 rage" $(if ($s -and !$s.Met) { $false } elseif ($new -and $old.F.now -gt 10) { $new.F.now -le 10 } elseif ($old.F.now -gt 11) { $false }) "$($old.F.now) to $($new.F.now)"
        }
        $battle = if ($first) { (Held 'sheet' $first.From).F }
        $sheet = Step 'sheet'; $shield = if ($sheet) { (Held 'sheet' $sheet.To).F }
        $last = Step 'end'; $wild = if ($last) { (Held 'sheet' $last.To).F }
        Check 'Defensive Stance takes 10% of the damage' $(if ($battle -and $shield) { [math]::Abs($shield.low / $battle.low - 0.9) -le 0.01 -and [math]::Abs($shield.high / $battle.high - 0.9) -le 0.01 }) "$($battle.low)-$($battle.high) to $($shield.low)-$($shield.high)"
        Check 'Berserker Stance gives 3% critical strike' $(if ($shield -and $wild) { [math]::Abs($wild.crit - $shield.crit - 300) -le 3 }) "$($shield.crit / 100.0)% to $($wild.crit / 100.0)%"
        Check 'and the whole damage again' $(if ($battle -and $wild) { [math]::Abs($wild.low - $battle.low) -le 1 }) "$($wild.low)-$($wild.high)"
    }
}
