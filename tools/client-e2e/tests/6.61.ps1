# 6.61 A new night elf hunter has 200 Rough Arrows in the ammo slot, and Auto Shot works on the first login.
@{
    Account = 'tester8'; Character = 'Firstbow'; NeedsCommit = 'aec49411'
    Seconds = 160
    Patience = 5 # the enemy may live: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ ammo = $true; log = $true; cast = $true; starts = 'Young' }
    Steps = @(
        # Nightsabers and Thistle Boars; which one stands where changes with every start of the world.
        @{ Keys = @('F9', 'A:150', 'W:250'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; starts = 'Young'; full = 90; range = 3; seconds = 60; clear = 'F9'; setup = 'no enemy at the range of the bow' } }
        # A second press switches it off, so not before the first arrow must have landed.
        @{ Keys = @('3'); Every = 6000; Observe = @{ name = 'shot'; cond = 'log'; kind = 'RANGE_'; spell = 'spell=Auto Shot'; by = 'by=Firstbow'; seconds = 25 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'A hunter made on the character screen itself: the lab makes this one with the same code of the server',
        'Bullets for the races that start with a gun; ObjectMgrStartItemsTest and TP-SL34-163 cover the amounts'
    Problem = {
        if ($timeouts -contains 'shot') {
            $why = First @(Lines 'error' | Where-Object { $_.Text -match 'in front|line of sight|too close|Out of range|too far' })
            if ($why -and !@(Lines 'error' | Where-Object { $_.Text -match 'mmo|paper doll' }).Count) { "the enemy could not be shot: $($why.Text)" }
        }
    }
    Judge = {
        $ammo = @(Lines 'ammo'); $first = First $ammo
        Check '200 Rough Arrows in the ammo slot' $(if ($first) { $first.F.item -eq 2512 -and $first.F.count -eq 200 }) $(if ($first) { $first.Text })
        $shot = First (Lines 'log' 'RANGE_', 'spell=Auto Shot', 'by=Firstbow')
        Check 'Auto Shot works without another key' $(if ($shot) { $true } elseif ($timeouts -contains 'shot') { $false }) $(if ($shot) { $shot.Text } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        $less = First @($ammo | Where-Object { $first -and $_.F.item -eq $first.F.item -and $_.F.count -lt $first.F.count })
        Check 'A shot takes an arrow' $(if ($shot) { [bool] $less }) $(if ($less) { "$($first.F.count) -> $($less.F.count)" } else { 'none is gone' })
    }
}
