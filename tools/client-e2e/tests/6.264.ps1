# 6.264 Aspect of the Viper gives mana every 5 seconds, and more the less there is. Without the Snake Trap: a dummy does not walk.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Longshot'; NeedsCommit = '6f19d4cb'
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F8 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; rage = $true; auras = $true; sheet = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'viper'; cond = 'buff'; who = 'player'; spell = 'Aspect of the Viper'; seconds = 12; setup = 'no Aspect of the Viper' } }
        # Every 6 seconds an Arcane Shot.
        @{ Keys = @('3'); Every = 1500; Observe = @{ name = 'spend'; cond = 'spent'; mana = 1500; seconds = 120; setup = 'the mana does not go down' } }
        @{ Keys = @('F8'); Every = 30000; Observe = @{ name = 'rest'; cond = 'wait'; wait = 23; seconds = 26 } }
    )
    NotProven = 'Snake Trap'
    Judge = {
        $viper = Step 'viper'; $rest = Step 'rest'
        if (!$rest) { return }
        $jumps = @(); $last = Held 'rage' $viper.To
        foreach ($line in @(Lines 'rage' | Where-Object { $_.At -gt $viper.To -and $_.At -le $rest.To })) {
            $by = [int] $line.F.now - [int] $last.F.now
            if ($by -gt 0) { $jumps += [pscustomobject]@{ At = $line.At; By = $by; Had = [int] $last.F.now } }
            $last = $line
        }
        # The mana that comes back by itself comes every 2 seconds. The aspect stands out in a rhythm of 5.
        $calm = @($jumps | Where-Object At -gt ($rest.From + 0.5))
        $top = ($calm | Measure-Object By -Maximum).Maximum
        $big = @($calm | Where-Object By -gt ($top * 0.6))
        $gaps = @(for ($i = 1; $i -lt $big.Count; $i++) { [math]::Round($big[$i].At - $big[$i - 1].At, 1) })
        $told = ($big | ForEach-Object { '{0} at {1:0.0}' -f $_.By, $_.At }) -join ', '
        Check 'Mana comes every 5 seconds' $(if ($big.Count -ge 3) { !@($gaps | Where-Object { [math]::Abs($_ - 5) -gt 0.5 }).Count } elseif (!$calm.Count) { $false }) $told
    }
}
