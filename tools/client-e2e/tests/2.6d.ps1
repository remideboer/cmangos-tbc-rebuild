# 2.6d Holy Shock on a companion that a lion has wounded: its health goes up.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester28'; Character = 'Shocker'; NeedsCommit = '807f08b5'
    Seconds = 200
    Patience = 5 # the lion stays in the fight: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Bruised'; F7 = '/target Bruised'; F8 = '/petattack'; F9 = "/target $enemy" }
    Watch = @{ log = $true; cast = $true; chat = $true; own = $true; pet = $true; ally = 'Bruised'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 25; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 2500; Observe = @{ name = 'wounded'; cond = 'petlow'; at = 65; seconds = 60; setup = 'the companion was not wounded' } }
        @{ Keys = @('F7'); Every = 900; Observe = @{ name = 'companion'; cond = 'unit'; who = 'target'; unit = 'Bruised'; seconds = 10; setup = 'companion could not be selected' } }
        # Holy Shock reaches 20 yards.
        @{ Keys = @('1', 'W:400'); Every = 1700; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'spell=Holy Shock'; by = 'to=Bruised'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'Holy Shock on another player'
    Problem = { if (@(Lines 'pet' 'name=Bruised;health=0;').Count) { 'the companion died' } }
    Judge = {
        $step = Step 'heal'
        if (!$step) { return }
        $heal = First @(Lines 'log' 'SPELL_HEAL;spell=Holy Shock', 'to=Bruised')
        # The first rank (25914) heals for 351 or more.
        Check 'Holy Shock heals the companion' $(if ($heal) { [int] $heal.F.amount -ge 351 } else { $false }) $(if ($heal) { "$($heal.F.amount)" } else { 'no heal' })
        if (!$heal) { return }
        # The client writes the heal and the new health in one moment, but not always in this order.
        $had = Held 'pet' ($heal.At - 0.3)
        $most = [int] (Lines 'pet' 'name=Bruised' | Where-Object { $_.At -gt $heal.At - 0.3 -and $_.At -le $heal.At + 1 } | ForEach-Object { [int] $_.F.health } | Measure-Object -Maximum).Maximum
        $gain = $most - [int] $had.F.health
        # The lion may strike in the same second.
        Check 'and its health bar goes up' $(if ([int] $had.F.max) { $gain -ge [math]::Min(100 * 351 / [int] $had.F.max, 100 - [int] $had.F.health) / 2 }) "$($had.F.health) to $most percent of $($had.F.max)"
    }
}
