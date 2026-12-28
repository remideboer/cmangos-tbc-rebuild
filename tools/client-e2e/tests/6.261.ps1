# 6.261 A small pet follows, and goes when it is called again.
@{
    Account = 'tester15'; Character = 'Igniter'; NeedsCommit = '32fbba51'
    Seconds = 100
    Patience = 30
    Casts = $false # an item: CMSG_USE_ITEM
    Helpers = @{ F5 = '/use item:8485'; F6 = '/click StaticPopup1Button1'; F9 = "/target Bombay" }
    Watch = @{ bag = @(8485); cast = $true; who = $true; near = $true; position = $true }
    Steps = @(
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'load'; cond = 'wait'; wait = 17; seconds = 21 } }
        # It binds when used: the client asks first, and only then tells the server.
        @{ Keys = @('F5', 'F6'); Every = 2000; Observe = @{ name = 'call'; cond = 'cast'; spell = 'Summon Bombay'; seconds = 15; setup = 'the carrier did not work' } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'cat'; cond = 'unit'; who = 'target'; unit = 'Bombay'; seconds = 10 } }
        # 21 yards, twice as far as the client calls near.
        @{ Keys = @('W:3000'); Every = 600000; Observe = @{ name = 'walk'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F5'); Every = 600000; Observe = @{ name = 'away'; cond = 'gone'; seconds = 8 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'none'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The look and the walk of the cat; see the pictures'
    Judge = {
        $load = Step 'load'; $cat = Step 'cat'; $walk = Step 'walk'; $away = Step 'away'; $none = Step 'none'
        if (!$cat) { return }
        if (@(Lines 'who' 'name=Bombay' | Where-Object { $_.At -le $load.To }).Count) { Check 'No cat before' $null 'there was one already'; return }
        Check 'The cat is there' $cat.Met "$((Held 'who' $cat.To).F.name)"
        if (!$cat.Met -or !$walk) { return }
        $from = Held 'position' $walk.From; $to = Held 'position' $walk.To
        # Millionths of the map of the zone: Dustwallow Marsh is 5250 yards wide and 3500 high.
        $yards = [math]::Sqrt([math]::Pow(($from.F.x - $to.F.x) * 0.00525, 2) + [math]::Pow(($from.F.y - $to.F.y) * 0.0035, 2))
        Check 'It follows' $(if ($yards -ge 14) { (Held 'near' $walk.To).F.ten -eq 1 }) ('{0:0} yards on: {1}' -f $yards, (Held 'near' $walk.To).Text)
        if (!$away) { return }
        $left = !$none -or "$((Held 'who' $none.To).F.name)" -eq 'none'
        Check 'It goes when I call it again' ($away.Met -and $left) $(if ($away.Met -and $left) { 'nobody to select' } else { 'still there' })
    }
}
