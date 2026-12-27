# 6.406 A fight does not end a ride, but a blow in the back can: it dazes, and Dazed throws the rider off.
# The rider does not strike back: with its own attack the player is off the donkey at once (run 20261227-205426).
$enemy = 'Starving Mountain Lion'
@{
    Account = 'tester24'; Character = 'Bolter'; NeedsCommit = '868bfe70'
    Seconds = 270
    Patience = 5 # the lion stays in the fight: no logout, the client is closed
    Helpers = @{ F9 = "/target $enemy" }
    Watch = @{ auras = $true; debuffs = $true; combat = $true; cast = $true; log = $true; own = $true; deaths = $true; enemy = $enemy; plates = $true }
    Steps = @(
        @{ Keys = @('1'); Every = 8000; Observe = @{ name = 'mount'; cond = 'buff'; who = 'player'; spell = 'Travel Donkey'; seconds = 40; setup = 'did not get on the donkey' } }
        # The lion is straight ahead at 18 yards.
        @{ Keys = @('F9'); Every = 600; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 50; clear = 'F9'; setup = "no $enemy" } }
        # A short step, and time for the lion to come by itself. Riding on until it strikes ends past it, and then every blow is one in the back (run 20261227-185548).
        @{ Keys = @('W:300'); Every = 2500; Observe = @{ name = 'near'; cond = 'near'; seconds = 40; setup = 'the lion did not come' } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = $enemy; seconds = 15; setup = 'the lion did not attack' } }
        @{ Keys = @('A:70'); Every = 700; Observe = @{ name = 'turn'; cond = 'ahead'; seconds = 25; setup = 'could not turn to the lion' } }
        # Face to face. At 15 percent a blow, 22 blows without a daze are luck once in 35 times.
        @{ Keys = @(); Observe = @{ name = 'front'; cond = 'blows'; by = $enemy; count = 22; seconds = 60; setup = 'fewer than 22 blows from the front' } }
        # Past the lion, which comes after and strikes in the back. A turn with one long key ended half way (run 20261227-205426).
        @{ Keys = @('W:1200'); Every = 600000; Observe = @{ name = 'back'; cond = 'debuff'; who = 'player'; spell = 'Dazed'; seconds = 34 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'How often a blow in the back dazes', 'The half speed for four seconds'
    Problem = {
        $front = Step 'front'
        # While it turns to the lion a blow may already land in the back.
        if ($front -and @(Lines 'log' 'SPELL_AURA_APPLIED;spell=Dazed' | Where-Object { $_.At -lt $front.From }).Count) { return 'dazed before it stood face to face' }
        $back = Step 'back'
        # Nobody parries or blocks a blow in the back.
        if ($back -and @(Lines 'log' "by=$($definition.Watch.enemy)" | Where-Object { $_.At -gt $back.From + 2 -and $_.At -le $back.To -and ($_.F.how -in 'PARRY', 'BLOCK' -or $_.F.blocked) }).Count) { return 'the lion was not behind the rider' }
        OtherAttacker $definition.Watch.enemy
    }
    Judge = {
        $enemy = $definition.Watch.enemy
        $front = Step 'front'; $back = Step 'back'; $end = Step 'end'
        if (!$front) { return }
        $donkey = { param($at) "$((Held 'buffs' $at).F.names)" -match 'Travel Donkey' }
        $landed = { param($from, $to) @(Lines 'log' 'SWING_DAMAGE', "by=$enemy" | Where-Object { $_.At -ge $from -and $_.At -le $to }).Count }
        $blows = & $landed $front.From $front.To
        $dazed = @(Lines 'log' 'SPELL_AURA_APPLIED;spell=Dazed' | Where-Object { $_.At -ge $front.From -and $_.At -le $front.To }).Count
        Check 'No blow from the front dazes' $(if ($dazed) { $false } elseif ($blows -ge 20) { $true }) "$blows blows, $dazed times dazed"
        Check 'The ride goes on in the fight' $(if ($blows -ge 20) { & $donkey ($front.To - 0.1) }) "$((Held 'buffs' ($front.To - 0.1)).F.names)"
        if (!$back) { return }
        $blows = & $landed ($back.From + 1) $back.To
        # At 15 percent a blow for this level, 15 without a daze happen once in eleven times: do it again before you believe it.
        Check 'A blow in the back dazes' $(if ($back.Met) { $true } elseif ($blows -ge 15) { $false }) "$blows blows in the back"
        if ($back.Met -and $end) { Check 'and the donkey is gone' (!(& $donkey $end.To)) "$((Held 'buffs' $end.To).F.names)" }
    }
}
