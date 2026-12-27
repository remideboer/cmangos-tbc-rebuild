# 6.341 A ghost takes no damage from a fall (D-51).
@{
    Account = 'tester19'; Character = 'Faller'; NeedsCommit = 'ce9399c'
    Seconds = 160
    Patience = 5
    Casts = $false
    Helpers = @{ F8 = '/click StaticPopup1Button1' }
    Watch = @{ life = $true; log = $true; position = $true }
    Steps = @(
        # A Magma Elemental of level 46 is 8 yards away.
        @{ Keys = @(); Observe = @{ name = 'dead'; cond = 'dead'; seconds = 60; setup = 'the warrior did not die' } }
        @{ Keys = @('F8'); Every = 3000; Observe = @{ name = 'ghost'; cond = 'ghost'; seconds = 30; setup = 'the spirit was not released' } }
        @{ Keys = @(); Observe = @{ name = 'graveyard'; cond = 'wait'; wait = 6; seconds = 8 } }
        # 34 yards straight ahead the ground ends.
        @{ Keys = @('W:6000'); Every = 60000; Observe = @{ name = 'jump'; cond = 'wait'; wait = 12; seconds = 14 } }
        @{ Keys = @('W:1000'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Getting up at the corpse: that is on top of the hill', 'How many yards it fell: only how long'
    Judge = {
        $jump = Step 'jump'; $walk = Step 'walk'
        if (!$jump -or !$jump.Met) { return }
        # The longest time in the air. In a second and a half one falls more than twenty yards.
        $air = 0.0; $start = $null
        foreach ($line in Lines 'falling' | Where-Object { $_.At -ge $jump.From - 0.1 }) {
            if ($line.F.on) { $start = $line.At } elseif ($null -ne $start) { $air = [math]::Max($air, $line.At - $start); $start = $null }
        }
        $fell = $air -ge 1.5
        Check 'The ghost falls and lands' $(if ($fell) { $true }) ('{0:0.0} s in the air' -f $air)
        $hurt = @(Lines 'env' 'type=FALLING' | Where-Object { $_.At -ge $jump.From })
        Check 'No damage from the fall' $(if ($hurt.Count) { $false } elseif ($fell) { $true }) (($hurt | ForEach-Object { $_.F.amount }) -join ', ')
        $lives = @(Held 'life' $jump.From) + @(Lines 'life' | Where-Object { $_.At -ge $jump.From })
        Check 'It keeps 1 health' $(if ($fell) { !@($lives | Where-Object { $_.F.health -ne 1 -or $_.F.state -ne 'ghost' }).Count }) (($lives | ForEach-Object { "$($_.F.state) $($_.F.health)" } | Select-Object -Unique) -join ', ')
        if ($walk -and $walk.Met) {
            $from = Held 'position' $walk.From; $to = Held 'position' $walk.To
            Check 'and can walk on' $(if ($fell) { [math]::Abs($from.F.x - $to.F.x) + [math]::Abs($from.F.y - $to.F.y) -ge 1000 }) "$($from.Text) to $($to.Text)"
        }
    }
}
