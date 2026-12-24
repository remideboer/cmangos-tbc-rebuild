# 6.37 Righteous Fury: holy damage counts for 1.6 times its threat, and a swing still for once.
$enemy = 'Theramore Combat Dummy'
$told = @{ cond = 'chat'; text = '. You '; seconds = 12; setup = 'no answer to .threat' }
@{
    Account = 'tester6'; Character = 'Zealous'; NeedsCommit = 'a8938cba'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack'; F7 = '/startattack'; F6 = '/say .threat' }
    Watch = @{ auras = $true; log = $true; cast = $true; chat = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 2; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('2'); Every = 2500; Observe = @{ name = 'shock'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Holy Shock'; by = 'by=Zealous'; seconds = 40; setup = 'no Holy Shock landed' } }
        @{ Keys = @('F8', 'F6'); Every = 700; Observe = $told + @{ name = 'before' } }
        @{ Keys = @('3'); Every = 2000; Observe = @{ name = 'fury'; cond = 'buff'; who = 'player'; spell = 'Righteous Fury'; seconds = 10 } }
        # Holy Shock waits 15 seconds, and a dummy that nobody hits for 10 seconds starts over with an empty list.
        @{ Keys = @('F7', '2'); Every = 1000; Observe = @{ name = 'shock again'; cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Holy Shock'; by = 'by=Zealous'; seconds = 45; setup = 'no second Holy Shock landed' } }
        @{ Keys = @('F8', 'F6'); Every = 700; Observe = $told + @{ name = 'after' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Righteous Fury on seals, Judgement and Consecration', 'What the threat does to an enemy with two attackers'
    Problem = {
        $fury = Carried 'buffs' 'Righteous Fury'
        $shocks = @(Lines 'log' 'SPELL_DAMAGE;spell=Holy Shock', 'by=Zealous')
        $hurt = First (@(Lines 'enemy' | Where-Object { $_.F.health -lt 100 }))
        # After the last answer it may.
        $last = Last @(Threats)
        $whole = First @(Lines 'enemy' 'health=100' | Where-Object { $hurt -and $_.At -gt $hurt.At -and (!$last -or $_.At -lt $last.At) })
        if ($whole) { 'the dummy started over during the measurement' }
        elseif ($fury -and $fury.From -lt 5) { 'Righteous Fury was already there before the test' }
        elseif ($fury -and !@($shocks | Where-Object At -gt $fury.From).Count) { 'no second Holy Shock landed' }
    }
    Judge = {
        $fury = Carried 'buffs' 'Righteous Fury'
        Check 'Righteous Fury shows its icon' $(if ($fury) { $true } elseif ($timeouts -contains 'fury') { $false }) $(if ($fury) { "at $($fury.From) s" })
        if (!$fury) { return }
        $readings = @(Threats)
        $before = Last @($readings | Where-Object At -lt $fury.From)
        $after = Last $readings
        $plain = if ($before) { Dealt 0 $before.At }
        Check 'Without Righteous Fury damage counts once' $(if ($before) { [math]::Abs($before.Value - $plain) -le 1.5 }) "$($before.Value) threat for $plain damage"
        $holy = if ($before) { Dealt $before.At $after.At 'Holy Shock' }
        $want = if ($holy) { $holy * 1.6 + (Dealt $before.At $after.At) - $holy }
        Check 'With Righteous Fury Holy Shock counts for 1.6 times' $(if ($holy) { [math]::Abs($after.Value - $before.Value - $want) -le 2 }) $(if ($holy) { "$($after.Value - $before.Value) threat, expected $want with $holy of Holy Shock" })
    }
}
