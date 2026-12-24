# 6.62 Frost Nova and Arcane Explosion reach all six dummies and not the mage; Cone of Cold only what stands in front.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester7'; Character = 'Frostring'; NeedsCommit = 'aec49411'
    Place = & (Join-Path $PSScriptRoot '..\dummies.ps1')
    Seconds = 150
    Patience = 5 # the dummies stay in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy' }
    Watch = @{ log = $true; units = $true; cast = $true; own = $true; marks = $true; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('1'); Every = 1700; Observe = @{ name = 'nova'; cond = 'cast'; spell = 'Frost Nova'; seconds = 20; setup = 'Frost Nova was not cast' } }
        # The mage must be able to walk, here 2 yards.
        @{ Keys = @('W:300'); Every = 60000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        @{ Keys = @('2'); Every = 1700; Observe = @{ name = 'arcane'; cond = 'cast'; spell = 'Arcane Explosion'; seconds = 15; setup = 'Arcane Explosion was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'counted'; cond = 'wait'; wait = 1.5; seconds = 4 } }
        @{ Keys = @('3'); Every = 1700; Observe = @{ name = 'cone'; cond = 'cast'; spell = 'Cone of Cold'; seconds = 15; setup = 'Cone of Cold was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'counted too'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'That all six are frozen: the client only tells the debuffs of the selected one; see the picture', 'That an enemy behind a wall is spared', 'Chests and portals, which are no enemies either'
    Judge = {
        $reached = { param($spell) @(Lines 'log' "spell=$spell;by=Frostring" | Where-Object { $_.Text -match '^SPELL_(DAMAGE|MISSED)' -and $_.F.to -eq 'Theramore Combat Dummy' } | ForEach-Object { $_.F.unit } | Select-Object -Unique).Count }
        foreach ($spell in 'Frost Nova', 'Arcane Explosion') {
            $cast = First (Lines 'cast' "succeeded;spell=$spell"); if (!$cast) { continue }
            $n = & $reached $spell
            Check "$spell reaches all six dummies" ($n -eq 6) "$n"
        }
        $cone = First (Lines 'cast' 'succeeded;spell=Cone of Cold')
        $n = & $reached 'Cone of Cold'
        Check 'Cone of Cold reaches only those in front' $(if ($cone) { $n -ge 1 -and $n -le 4 }) "$n"
        $self = @(Lines 'log' 'by=Frostring', 'to=Frostring')
        $own = @(Lines 'own'); $drop = $false
        for ($i = 1; $i -lt $own.Count; $i++) { if ($own[$i].F.health -lt $own[$i - 1].F.health) { $drop = $true } }
        Check 'None of them touches the mage' $(if ($cone -or $self.Count -or $drop) { !$self.Count -and !$drop }) $(if ($self.Count) { $self[0].Text } elseif ($drop) { 'health lost' } else { 'no damage' })
        $nova = First (Lines 'cast' 'succeeded;spell=Frost Nova')
        $ice = Carried 'marks' 'Frost Nova'
        Check 'The selected dummy is frozen' $(if ($nova) { [bool] $ice }) $(if ($ice) { '{0:0.0} s after it' -f ($ice.From - $nova.At) } else { 'no debuff' })
        $walk = First (Lines 'step' 'walk')
        if ($walk) {
            $path = @(Lines 'position'); $from = Last @($path | Where-Object At -le $walk.At); $to = Last $path
            $moved = if ($from -and $to) { [math]::Sqrt([math]::Pow(($to.F.x - $from.F.x) * 5250 / 1e6, 2) + [math]::Pow(($to.F.y - $from.F.y) * 3500 / 1e6, 2)) } else { 0 }
            Check 'The mage can walk' $(if ($path.Count) { $moved -ge 0.8 }) ('{0:0.0} yards' -f $moved)
        }
    }
}
