# 6.226 The shaman puts a spell on the hammer: Windfury strikes twice more, Flametongue burns with every blow, Rockbiter makes it heavier.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Totemic'; NeedsCommit = '6f19d4cb'
    Seconds = 300
    Patience = 5 # the tiger can still live: no logout, the client is closed
    Casts = $false # the weapon spells come from helpers, before the record of the packets
    Helpers = @{ F9 = "/target $enemy"; F8 = '/startattack'; F5 = '/cast Windfury Weapon'; F6 = '/cast Flametongue Weapon'; F4 = '/cast Rockbiter Weapon' }
    Watch = @{ log = $true; cast = $true; own = $true; sheet = $true; deaths = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('F6'); Every = 1700; Observe = @{ name = 'fire'; cond = 'cast'; spell = 'Flametongue Weapon'; seconds = 30; clear = 'F6'; setup = 'no Flametongue Weapon' } }
    ) + @(& (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Ahead) + @(
        @{ Keys = @('W:200', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = 'by=Totemic'; seconds = 40; setup = 'no blow on the tiger' } }
        # Flametongue first: it burns with the first blow, and the tiger can be dead before Windfury has luck.
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'burn'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Flametongue Attack'; by = 'by=Totemic'; seconds = 20 } }
        @{ Keys = @('F5'); Every = 1700; Observe = @{ name = 'wind'; cond = 'cast'; spell = 'Windfury Weapon'; seconds = 15; clear = 'F5'; setup = 'no Windfury Weapon' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'twice'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Windfury Attack'; by = 'by=Totemic'; seconds = 60; setup = 'no Windfury Attack in this fight' } }
        @{ Keys = @('F4'); Every = 1700; Observe = @{ name = 'rock'; cond = 'cast'; spell = 'Rockbiter Weapon'; seconds = 15; clear = 'F4'; setup = 'no Rockbiter Weapon' } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The glow on the hammer'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $twice = Step 'twice'; $fire = Step 'fire'; $burn = Step 'burn'; $rock = Step 'rock'; $end = Step 'end'
        $extra = @(Lines 'log' 'spell=Windfury Attack', 'by=Totemic')
        if ($twice -and $twice.Met -and $extra.Count) {
            $start = $extra[0].At
            $pair = @($extra | Where-Object { $_.At - $start -le 0.6 }).Count
            $blow = @(Lines 'log' 'SWING_', 'by=Totemic' | Where-Object { [math]::Abs($_.At - $start) -le 0.6 }).Count
            $dead = @(Lines 'death' $enemy | Where-Object { [math]::Abs($_.At - $start) -le 0.6 }).Count
            Check 'Windfury strikes twice more, right after a blow' $(if ($pair -ge 2 -and $blow) { $true } elseif (!$dead) { $false }) "$pair extra, $blow blows in the same moment"
        }
        if ($burn) {
            $landed = @(Lines 'log' 'SWING_DAMAGE', 'by=Totemic' | Where-Object { $_.At -gt $fire.To + 0.5 -and $_.At -le $burn.To + 0.6 }).Count
            $heat = First @(Lines 'log' 'spell=Flametongue Attack', 'by=Totemic')
            Check 'With Flametongue a blow burns too' $(if ($heat) { $true } elseif ($landed -ge 2) { $false }) $(if ($heat) { $heat.Text } else { "$landed blows without fire" })
        }
        if ($rock -and $end) {
            # It adds to the damage of the hammer and not to the attack power. Unleashed Rage, which comes and goes, is good for about 4.
            $had = Held 'sheet' $rock.From; $has = Held 'sheet' $end.To
            Check 'Rockbiter raises the damage on the character sheet' ($has.F.low -ge $had.F.low + 20) "from $($had.F.low), then $($has.F.low)"
        }
    }
}
