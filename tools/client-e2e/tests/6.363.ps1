# 6.363 With free equipment a companion follows the same rules: of two equal mages the one in plate does three quarters of the damage.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester17'; Character = 'Ironhelper'; NeedsCommit = 'b028676b'; Setting = 'FreeEquipment.Enable'
    Seconds = 240
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Platemage'; F3 = '/say .companion summon Clothmage'; F8 = "/targetenemy [noexists]`n/startattack"; F9 = '/targetenemy' }
    Watch = @{ log = $true; chat = $true; ally = @('Platemage', 'Clothmage'); enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'plate'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'the mage in plate was not summoned' } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'cloth'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the mage in cloth was not summoned' } }
        @{ Keys = @('F9', 'F8'); Every = 1500; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Ironhelper'; seconds = 40; setup = 'no blow on a dummy' } }
        @{ Keys = @('F8'); Every = 5000; Observe = @{ name = 'burn'; cond = 'wait'; wait = 110; seconds = 112 } }
    )
    NotProven = 'The chance to hit and on a critical spell of a companion', 'A companion that changes its armor during the game'
    Problem = {
        $burn = Step 'burn'
        foreach ($mage in 'Platemage', 'Clothmage') { if ($burn -and !@(Lines 'ally' 'SPELL_', "by=$mage").Count) { "$mage cast nothing"; break } }
    }
    Judge = {
        if (!(Step 'burn')) { return }
        # Without the critical ones, and each spell only against the same spell.
        $by = @{}
        foreach ($mage in 'Platemage', 'Clothmage') { $by[$mage] = @(Lines 'ally' 'SPELL_DAMAGE', "by=$mage" | Where-Object { !$_.F.crit }) }
        $parts = 0.0; $weight = 0; $told = @()
        foreach ($spell in $by.Clothmage | ForEach-Object { $_.F.spell } | Select-Object -Unique) {
            $a = @($by.Clothmage | Where-Object { $_.F.spell -eq $spell } | ForEach-Object { $_.F.amount + $_.F.resisted })
            $b = @($by.Platemage | Where-Object { $_.F.spell -eq $spell } | ForEach-Object { $_.F.amount + $_.F.resisted })
            $n = [math]::Min($a.Count, $b.Count)
            $told += "${spell}: $($b -join ' ') against $($a -join ' ')"
            if ($n -ge 3) { $parts += $n * ($b | Measure-Object -Average).Average / ($a | Measure-Object -Average).Average; $weight += $n }
        }
        Check 'In plate the spells of a companion do three quarters' $(if ($weight -ge 5) { [math]::Abs($parts / $weight - 0.75) -le 0.07 }) "$(if ($weight) { '{0:0.00}' -f ($parts / $weight) }) $($told -join '; ')"
    }
}
