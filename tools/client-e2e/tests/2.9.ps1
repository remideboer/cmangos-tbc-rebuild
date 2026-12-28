# 2.9 Cannibalize: an undead eats of the body beside it and gets 7 percent of its health back every 2 seconds.
$enemy = 'Scarlet Warrior'
@{
    Account = 'tester28'; Character = 'Gravebite'; NeedsCommit = '807f08b5'
    Seconds = 200
    Patience = 30
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; own = $true; bars = $true; life = $true; deaths = $true; enemy = $enemy; plates = $true; near = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Scarlet Warrior' } }
        # Far too low in level to come by itself, and it walks about: kill it at once, and walk to the body after that.
        @{ Keys = @('W:250'); Every = 1300; Observe = @{ name = 'near'; cond = 'near'; seconds = 40; setup = 'the warrior was not reached' } }
        @{ Keys = @('A:70'); Every = 700; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 25; setup = 'could not turn to the warrior' } }
        @{ Keys = @('2'); Every = 4500; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 20; setup = 'the warrior did not die' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'wound'; cond = 'missing'; health = 2000; seconds = 25; setup = 'Life Tap took too little health' } }
        # The body has to lie within 5 yards: 3 yards on after every refusal.
        @{ Keys = @('3', 'W:430'); Every = 1300; Observe = @{ name = 'eat'; cond = 'channeling'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'full'; cond = 'still'; seconds = 14 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'The bent pose over the body; see the pictures'
    Problem = { if (@(Lines 'error' 'corpse').Count -and $timeouts -contains 'eat') { 'the body lay too far away' } }
    Judge = {
        $eat = Step 'eat'; $full = Step 'full'
        if (!$eat) { return }
        Check 'Cannibalize begins' $eat.Met $(if ($eat.Met) { 'a bar' } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        if (!$eat.Met -or !$full) { return }
        $max = [int] (Lines 'own' | ForEach-Object { [int] $_.F.health } | Measure-Object -Maximum).Maximum
        $last = Held 'own' $eat.To; $from = [int] $last.F.health; $rises = 0
        foreach ($line in @(Lines 'own' | Where-Object { $_.At -gt $eat.To -and $_.At -le $full.To + 0.5 })) {
            # What comes back by itself in a fight or out of it is less than 3 percent.
            if ([int] $line.F.health - [int] $last.F.health -ge 0.05 * $max) { $rises++ }
            $last = $line
        }
        Check 'Health comes back every 2 seconds' ($rises -ge 4) "$rises times"
        Check 'about a third in all' ([int] $last.F.health - $from -ge 0.28 * $max) "$from to $($last.F.health) of $max"
    }
}
