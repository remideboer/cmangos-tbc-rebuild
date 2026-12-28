# 6.251 Spirit of Redemption: the deadly blow makes the priest a spirit for 15 seconds, and then dead.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester33'; Character = 'Lastbreath'; NeedsCommit = '8900e962'
    Seconds = 210
    Patience = 5 # the lion stays near: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ life = $true; log = $true; cast = $true; auras = $true; control = $true; position = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('W:500'); Every = 1300; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = $enemy; seconds = 40; setup = 'the lion did not attack' } }
        @{ Keys = @(); Observe = @{ name = 'spirit'; cond = 'buff'; who = 'player'; spell = 'Spirit of Redemption'; seconds = 90 } }
        @{ Keys = @(); Observe = @{ name = 'look'; cond = 'wait'; wait = 1; seconds = 3 } }
        # A heal for the group: nobody can select a spirit, so the client refuses Flash Heal on it.
        @{ Keys = @('2'); Every = 600000; Observe = @{ name = 'heal'; cond = 'cast'; spell = 'Prayer of Healing'; seconds = 8 } }
        @{ Keys = @('W:1000'); Every = 600000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 2; seconds = 4 } }
        @{ Keys = @(); Observe = @{ name = 'dead'; cond = 'dead'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'The look of the angel; see the pictures'
    Problem = { OtherAttacker $definition.Watch.enemy }
    Judge = {
        $enemy = $definition.Watch.enemy
        $spirit = Step 'spirit'; $look = Step 'look'; $heal = Step 'heal'; $walk = Step 'walk'; $dead = Step 'dead'; $end = Step 'end'
        if (!$spirit) { return }
        $died = First (Lines 'life' 'state=dead')
        Check 'The deadly blow makes a spirit' $(if ($spirit.Met) { $true } elseif ($died) { $false }) $(if ($spirit.Met) { 'Spirit of Redemption' } elseif ($died) { 'dead at once' } else { 'still alive' })
        if (!$spirit.Met -or !$look) { return }
        $whole = First (Lines 'life' 'state=alive'); $now = Held 'life' $look.To
        Check 'with full health and mana' ([int] $now.F.health -ge [int] $whole.F.health -and [int] $now.F.mana -ge [int] $whole.F.mana) "$($now.F.health) of $($whole.F.health) health, $($now.F.mana) of $($whole.F.mana) mana"
        $until = $(if ($dead) { $dead.To } else { $look.To })
        $after = @(Lines 'log' "by=$enemy", 'to=Lastbreath' | Where-Object { $_.At -gt $spirit.To + 0.5 -and $_.At -le $until -and $_.Text -match '^SWING_' })
        Check 'The lion leaves it alone' $(if ($after.Count) { $false } elseif ($dead) { $true }) "$($after.Count) blows after it"
        if ($heal) {
            $mana = Held 'life' ($heal.To + 0.6)
            Check 'Prayer of Healing costs no mana' $(if ($heal.Met) { [int] $mana.F.mana -ge [int] $whole.F.mana } else { $false }) $(if ($heal.Met) { "$($mana.F.mana) mana after it" } else { (Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ' })
        }
        if ($walk) {
            $from = Held 'position' $walk.From; $to = Held 'position' $walk.To
            Check 'It cannot walk' $(if ($from -and $to) { [math]::Abs($from.F.x - $to.F.x) + [math]::Abs($from.F.y - $to.F.y) -le 300 }) "$($from.Text) to $($to.Text)"
        }
        if ($dead) { Check 'and is dead after 15 seconds' ($dead.Met -and [math]::Abs($dead.To - $spirit.To - 15) -le 1.5) $(if ($dead.Met) { '{0:0.0} s' -f ($dead.To - $spirit.To) } else { 'not dead' }) }
        if ($dead.Met -and $end) { $button = "$((Held 'popup' $end.To).F.one)"; Check 'The spirit can be released' ($button -match 'Release') $button }
    }
}
