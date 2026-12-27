# 6.254 With a Soulstone the player gets up by itself, on the same place.
$enemy = 'Magma Elemental'
@{
    Account = 'tester19'; Character = 'Stonekeeper'; NeedsCommit = '8900e962'
    Seconds = 260
    Patience = 5 # the elemental stays near: no logout, the client is closed
    Helpers = @{ F5 = '/cast Create Soulstone (Minor)()'; F6 = '/use [target=player] Minor Soulstone'; F8 = '/click StaticPopup1Button2' }
    Watch = @{ life = $true; log = $true; cast = $true; auras = $true; position = $true; bag = @(5232) }
    Steps = @(
        @{ Keys = @('F5'); Every = 5000; Observe = @{ name = 'stone'; cond = 'made'; item = 5232; seconds = 20; setup = 'no Soulstone' } }
        @{ Keys = @('F6'); Every = 5000; Observe = @{ name = 'stored'; cond = 'buff'; who = 'player'; spell = 'Soulstone Resurrection'; seconds = 20; setup = 'the Soulstone gives no buff' } }
        @{ Keys = @('W:1000'); Every = 1400; Observe = @{ name = 'fight'; cond = 'log'; by = "by=$enemy"; seconds = 30; setup = 'no fight with the elemental' } }
        @{ Keys = @(); Observe = @{ name = 'dead'; cond = 'dead'; seconds = 90; setup = 'the warlock did not die' } }
        @{ Keys = @(); Observe = @{ name = 'window'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F8'); Every = 4000; Observe = @{ name = 'up'; cond = 'alive'; seconds = 15 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'A Soulstone on somebody else'
    Judge = {
        $window = Step 'window'; $up = Step 'up'
        if (!$window -or !$window.Met) { return }
        $two = "$((Held 'popup' $window.To).F.two)"
        Check 'The window offers the Soulstone' ($two -match 'Soulstone') $two
        if (!$up) { return }
        Check 'The player gets up' $(if ($two -match 'Soulstone') { $up.Met }) $(if ($up.Met) { '{0:0.0} s' -f ($up.To - $up.From) })
        $life = First @(Lines 'life' 'state=alive' | Where-Object { $_.At -ge $up.From })
        if (!$life) { return }
        # The smallest stone: 400 health and 700 mana. The elemental can already have struck.
        Check 'with 400 health and 700 mana' ($life.F.health -gt 0 -and $life.F.health -le 420 -and [math]::Abs($life.F.mana - 700) -le 40) "$($life.F.health) health, $($life.F.mana) mana"
        $from = Held 'position' $window.From; $to = Held 'position' ($life.At + 0.3)
        # Millionths of the map of the zone: about four yards.
        Check 'on the same place' $(if ($from -and $to) { [math]::Abs($from.F.x - $to.F.x) + [math]::Abs($from.F.y - $to.F.y) -le 2000 }) "$($from.Text) to $($to.Text)"
    }
}
