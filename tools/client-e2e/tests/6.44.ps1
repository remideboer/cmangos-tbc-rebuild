# 6.44 and 6.45 Shadow Word: Death turns on the priest a second later, because the target lives; Power Word: Shield takes that.
# At a practice dummy, which does no harm: only the spell can change the health of the priest.
$enemy = 'Theramore Combat Dummy'
$death = @{ cond = 'log'; kind = 'SPELL_DAMAGE'; spell = 'spell=Shadow Word: Death'; by = 'by=Backlash'; seconds = 30; setup = 'Shadow Word: Death did not land' }
@{
    Account = 'tester6'; Character = 'Backlash'; NeedsCommit = '00b70bb3'
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 6; fix = 'The start place in content/testers must be between the practice dummies.' }
    Seconds = 150
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = '/targetenemy'; F5 = '/cast [target=player] Power Word: Shield' }
    Watch = @{ own = $true; auras = $true; log = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no dummy in range' } }
        @{ Keys = @('1'); Every = 1700; Observe = $death + @{ name = 'death' } }
        @{ Keys = @(); Observe = @{ name = 'paid'; cond = 'wait'; wait = 2.5; seconds = 5 } }
        # Shadow Word: Pain keeps the dummy in the fight during the 12 seconds that Shadow Word: Death waits.
        @{ Keys = @('3', 'F5'); Every = 1700; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Power Word: Shield'; seconds = 15; setup = 'no shield' } }
        @{ Keys = @('1'); Every = 1700; Observe = $death + @{ name = 'death again' } }
        @{ Keys = @(); Observe = @{ name = 'spared'; cond = 'wait'; wait = 2.5; seconds = 5 } }
    )
    NotProven = 'That nothing happens when the target dies', 'Shields against the damage over time of an enemy'
    Problem = {
        $hits = @(Lines 'log' 'SPELL_DAMAGE;spell=Shadow Word: Death', 'by=Backlash')
        $shield = Carried 'buffs' 'Power Word: Shield'
        if ($hits.Count -and $shield -and $shield.From -lt $hits[0].At + 2.5) { 'the shield was there too early' }
        elseif ($hits.Count -ge 2 -and (!$shield -or $shield.From -gt $hits[1].At -or ($shield.To -and $shield.To -lt $hits[1].At))) { 'no shield at the second Shadow Word: Death' }
    }
    Judge = {
        $own = @(Lines 'own')
        $paid = foreach ($hit in @(Lines 'log' 'SPELL_DAMAGE;spell=Shadow Word: Death', 'by=Backlash')) {
            $before = Last @($own | Where-Object At -le ($hit.At + 0.1))
            $lower = @($own | Where-Object { $before -and $_.At -gt $before.At -and $_.At -le $hit.At + 2.5 -and $_.F.health -lt $before.F.health })
            [pscustomobject]@{ Damage = $hit.F.amount; Known = [bool] $before; Later = $(if ($lower) { $lower[0].At - $hit.At })
                Lost = $(if ($lower) { $before.F.health - ($lower | ForEach-Object { $_.F.health } | Measure-Object -Minimum).Minimum } else { 0 }) }
        }
        $one = First @($paid); $two = if (@($paid).Count -ge 2) { @($paid)[1] }
        Check 'The priest loses as much as the target' $(if ($one.Known) { [math]::Abs($one.Lost - $one.Damage) -le 1 }) $(if ($one) { "$($one.Lost) health for $($one.Damage) damage" })
        Check 'A second later, not at once' $(if ($one.Later) { $one.Later -ge 0.5 -and $one.Later -le 1.7 }) $(if ($one.Later) { '{0:0.0} s' -f $one.Later } else { 'never' })
        Check 'Power Word: Shield takes it' $(if ($two.Known) { $two.Lost -eq 0 }) $(if ($two) { "$($two.Lost) health for $($two.Damage) damage" })
    }
}
