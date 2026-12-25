# 6.102 Auto Shot waits while the hunter walks, goes on half a second later, and off and on again gives no early shot.
# The number of arrows tells the moment of a shot; the damage comes when the arrow lands.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester9'; Character = 'Marksman'; NeedsCommit = '17b30f47'
    Place = @{ map = 1; x = -3703.1; y = -4505.8; radius = 3; fix = 'Only a new start of the world puts the character back.' }
    Seconds = 200
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = '/targetenemy'; F12 = '/stopmacro' }
    Watch = @{ log = $true; ammo = $true; repeats = 4; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 4; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('4'); Every = 9000; Observe = @{ name = 'shot'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Auto Shot'; by = 'by=Marksman'; seconds = 25; setup = 'Auto Shot did not begin' } }
        @{ Keys = @(); Observe = @{ name = 'speed'; cond = 'wait'; wait = 7; seconds = 9 } }
        # Longer than the 2.9 seconds of the bow, to one side and back.
        @{ Keys = @('Q:3700'); Every = 60000; Observe = @{ name = 'aside'; cond = 'wait'; wait = 7.5; seconds = 10 } }
        @{ Keys = @('E:3700'); Every = 60000; Observe = @{ name = 'return'; cond = 'wait'; wait = 7.5; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'next'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Auto Shot'; by = 'by=Marksman'; seconds = 10; setup = 'Auto Shot did not go on' } }
        # Off and on, right after a shot. F12 does nothing.
        @{ Keys = @('4', '4', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12', 'F12'); Every = 400; Observe = @{ name = 'toggle'; cond = 'wait'; wait = 6; seconds = 8 } }
    )
    NotProven = 'The arrow in the air', 'That it waits during a cast'
    Judge = {
        $ammo = @(Lines 'ammo' 'count='); $shots = @(for ($i = 1; $i -lt $ammo.Count; $i++) { if ($ammo[$i].F.count -lt $ammo[$i - 1].F.count) { $ammo[$i].At } })
        $aside = First (Lines 'step' 'aside')
        $calm = @($shots | Where-Object { !$aside -or $_ -lt $aside.At })
        $gaps = @(for ($i = 1; $i -lt $calm.Count; $i++) { $calm[$i] - $calm[$i - 1] })
        Check 'A shot every 2.9 seconds' $(if ($gaps.Count) { !@($gaps | Where-Object { $_ -lt 2.6 -or $_ -gt 3.3 }).Count }) ((@($gaps | ForEach-Object { '{0:0.0}' -f $_ })) -join ', ')
        # From the first to the last change of place in each step.
        $walks = @(foreach ($name in 'aside', 'return') {
            $step = First @(Lines 'step' $name); $met = First @(Lines 'met' $name)
            $path = @(Lines 'position' | Where-Object { $step -and $met -and $_.At -gt $step.At -and $_.At -le $met.At })
            if ($path.Count -and $path[-1].At - $path[0].At -ge 3.2) { [pscustomobject]@{ From = $path[0].At; To = $path[-1].At } }
        })
        $during = @($walks | ForEach-Object { $w = $_; $shots | Where-Object { $_ -gt $w.From + 0.25 -and $_ -lt $w.To - 0.05 } })
        Check 'No arrow while it walks' $(if ($during.Count) { $false } elseif ($walks.Count) { $true }) "$($during.Count) arrows in $($walks.Count) walks"
        $after = @($walks | ForEach-Object { $w = $_; $s = First @($shots | Where-Object { $_ -ge $w.To - 0.05 }); if ($s) { $s - $w.To } else { 99 } })
        Check 'It goes on half a second after the last step' $(if ($after.Count) { !@($after | Where-Object { $_ -lt 0.2 -or $_ -gt 1.4 }).Count }) ((@($after | ForEach-Object { '{0:0.0}' -f $_ })) -join ', ')
        $toggle = First (Lines 'step' 'toggle')
        $off = First @(Lines 'repeats' 'on=0' | Where-Object { $toggle -and $_.At -ge $toggle.At })
        $on = First @(Lines 'repeats' 'on=1' | Where-Object { $off -and $_.At -gt $off.At })
        $last = if ($off) { Last @($shots | Where-Object { $_ -lt $off.At }) }
        $new = if ($on) { First @($shots | Where-Object { $_ -gt $on.At }) }
        # Only an order within two seconds after the last arrow can bring one too early.
        $soon = $last -and $on -and $on.At - $last -le 2
        Check 'Off and on gives no early arrow' $(if ($soon -and $new) { $new - $last -ge 2.7 }) $(if ($new) { '{0:0.0} s after the last one' -f ($new - $last) } else { 'not seen' })
    }
}
